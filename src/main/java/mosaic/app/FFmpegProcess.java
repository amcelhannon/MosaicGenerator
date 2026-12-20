package mosaic.app;

import java.io.IOException;
import java.io.InputStream;
import java.io.FilterInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.ArrayList;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Executes bounded local FFmpeg or FFprobe commands without a shell.
 * Adapted from the project owner's Glitch Lab final distribution, FFmpegProcess.java:
 * virtual-thread pipe draining, deadline and interruption-preserving termination. Text commands and sequential binary media pipes share bounded process ownership.
 */
final class FFmpegProcess {
    /** Maximum command deadline in seconds; seven days keeps monotonic deadline arithmetic bounded. */
    static final int MAX_COMMAND_TIMEOUT_SECONDS = Math.toIntExact(TimeUnit.DAYS.toSeconds(7));
    /** Maximum time allowed for a forcibly terminated process to exit during cleanup. */
    private static final long TERMINATION_WAIT_SECONDS = 5;
    /** Brief failure-only grace for an exiting child, not a second command deadline. */
    private static final long FAILURE_GRACE_MILLIS = 200;
    /** Initial/chunk capacity for bounded diagnostic buffers; grows only as needed. */
    private static final int DIAGNOSTIC_CHUNK_BYTES = 4096;
    /** Stateless subprocess utility. */
    private FFmpegProcess() { }

    /** Resolves the caller-configurable encoder/decoder executable.
     * @return executable path or PATH-resolved command name
     */
    static String getFFmpegExecutable() { return System.getProperty("mosaic.ffmpeg", "ffmpeg"); }

    /** Resolves the caller-configurable media inspection executable.
     * @return executable path or PATH-resolved command name
     */
    static String getFFprobeExecutable() { return System.getProperty("mosaic.ffprobe", "ffprobe"); }

    /**
     * Runs a command with closed stdin and bounded combined output. A separate reader
     * drains the pipe while the calling thread waits interruptibly, so a silent or
     * blocked child cannot indefinitely hide interruption or the configured deadline.
     * @param command executable and individual arguments, never a shell string
     * @param outputLimit maximum bytes retained from standard output and diagnostics
     * @param timeoutSeconds caller-selected whole-command deadline
     * @return UTF-8 command output after a successful exit
     * @throws IOException if the command cannot start, fails, times out or is interrupted
     */
    static String runCommand(List<String> command, int outputLimit, long timeoutSeconds) throws IOException {
        if (timeoutSeconds < 1 || timeoutSeconds > MAX_COMMAND_TIMEOUT_SECONDS || outputLimit < 0 || outputLimit == Integer.MAX_VALUE) throw new IllegalArgumentException("Invalid media output limit");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds);
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        var reader = new FutureTask<>(() -> {
            try (var stream = process.getInputStream()) {
                return stream.readNBytes(outputLimit + 1);
            }
        });
        try {
            process.getOutputStream().close();
            Thread.startVirtualThread(reader);
            byte[] bytes = reader.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
            if (bytes.length > outputLimit) throw new IOException("Media command exceeded its output limit");
            if (!process.waitFor(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS)) {
                throw new IOException("Media command timed out");
            }
            String output = new String(bytes, StandardCharsets.UTF_8);
            int exitCode = process.exitValue();
            if (exitCode != 0) throw new IOException("Media command failed (" + exitCode + "): " + output.strip());
            return output;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("Media command interrupted", interrupted);
        } catch (TimeoutException timeout) {
            throw new IOException("Media command timed out", timeout);
        } catch (ExecutionException failure) {
            throw new IOException("Cannot read media command output", failure.getCause());
        } finally {
            terminateProcess(process);
            reader.cancel(true);
        }
    }

    /** Runs a piped operation with a single deadline, including blocked native reads and writes.
     * The owner terminates every registered process on timeout or interruption; the worker never
     * publishes files. Caller callbacks must still cooperate with interruption if they perform work.
     * @param <T> result type
     * @param seconds whole operation deadline
     * @param operation worker operation using the owned processes
     * @return completed result
     * @throws IOException on timeout, interruption or worker failure
     * @see <a href="../../../../README.md#ffmpegprocessrunstreaming">Developer tutorial: pipe ownership and cancellation</a>
     */
    static <T> T runStreaming(long seconds, StreamingOperation<T> operation) throws IOException {
        var session = new Session(seconds);
        var task = new FutureTask<T>(() -> operation.run(session));
        // Try-with-resources retains a worker failure if native termination also fails.
        try (session) {
            Thread.startVirtualThread(task);
            try {
                return task.get(seconds, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IOException("Media pipeline interrupted; native status unavailable if still running", interrupted);
            } catch (TimeoutException timeout) {
                throw new IOException("Media pipeline exceeded its deadline; native status unavailable; cleanup requests termination", timeout);
            } catch (ExecutionException failure) {
                if (failure.getCause() instanceof IOException io) throw io;
                if (failure.getCause() instanceof RuntimeException runtime) throw runtime;
                throw new IOException("Media pipeline failed", failure.getCause());
            } finally {
                task.cancel(true);
            }
        }
    }

    /** Operation executed under an owned native-process session.
     * @param <T> result type
     */
    @FunctionalInterface
    interface StreamingOperation<T> {
        /** Executes work using only the supplied process owner.
         * @param session process owner
         * @return result
         * @throws IOException on native or I/O failure
         */
        T run(Session session) throws IOException;
    }

    /** Tracks only the few native processes of one sequential operation. */
    static final class Session implements AutoCloseable {
        /** Processes started during this operation. */
        private final List<Process> processes = new ArrayList<>();
        /** Prevents a canceled worker from starting further subprocesses. */
        private boolean closed;
        /** Absolute monotonic deadline for the worker's diagnostic collection. */
        private final long deadline;

        /** Creates an empty process owner with the existing operation deadline.
         * @param seconds operation deadline in seconds
         */
        Session(long seconds) { deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds); }

        /** Starts a process without merging its binary output and diagnostics.
         * @param command native arguments
         * @param diagnosticLimit captured stderr byte limit
         * @param metadataOnStderr true when the caller consumes structured frame metadata
         * @return owned process and diagnostic reader
         * @throws IOException if closed or unable to start
         * @see <a href="../../../../README.md#ffmpegprocesssessionstart">Developer tutorial: FFmpegProcess.Session.start</a>
         */
        synchronized Pipe start(List<String> command, int diagnosticLimit, boolean metadataOnStderr) throws IOException {
            if (closed) throw new IOException("Media session canceled");
            Process process = new ProcessBuilder(command).start();
            processes.add(process);
            var captured = new ByteArrayOutputStream();
            FutureTask<byte[]> diagnostics = metadataOnStderr ? null : new FutureTask<>(() -> {
                try (var stream = process.getErrorStream()) {
                    byte[] chunk = new byte[Math.min(diagnosticLimit + 1, DIAGNOSTIC_CHUNK_BYTES)];
                    int count;
                    while (captured.size() <= diagnosticLimit && (count = stream.read(chunk, 0,
                            Math.min(chunk.length, diagnosticLimit + 1 - captured.size()))) != -1) {
                        captured.write(chunk, 0, count);
                    }
                    if (captured.size() > diagnosticLimit) process.destroyForcibly();
                    return captured.toByteArray();
                }
            });
            if (diagnostics != null) Thread.startVirtualThread(diagnostics);
            return new Pipe(process, diagnostics, diagnosticLimit, List.copyOf(command), deadline, captured);
        }

        /** Terminates owned processes even when the worker is blocked in a native pipe. */
        @Override public synchronized void close() {
            closed = true;
            processes.forEach(FFmpegProcess::terminateProcess);
        }
    }

    /** Native process with independently bounded diagnostic output.
     * @param process owned subprocess
     * @param diagnostics asynchronous diagnostic drain, null for structured metadata
     * @param limit diagnostic byte limit
     * @param command exact native arguments
     * @param deadline operation deadline in monotonic nanoseconds
     * @param captured bounded stderr prefix, available even before drain completion
     */
    record Pipe(Process process, FutureTask<byte[]> diagnostics, int limit, List<String> command, long deadline, ByteArrayOutputStream captured) {
        /** Builds an exception with native status and available diagnostics, preserving the original cause.
         * Timed waits for exit and the diagnostic drain share the earlier of the session deadline
         * and the end of the failure grace period. Status can be unavailable and stderr partial.
         * Collection failures are suppressed on the cause. The session retains responsibility for cleanup.
         * @param stage failing operation
         * @param cause original failure
         * @param metadata sole decoder stderr reader, or null for independent diagnostic drain
         * @return contextual exception retaining the original cause
         * @see <a href="../../../../README.md#ffmpegprocesspipecreatediagnosticexception">Developer tutorial: FFmpegProcess.Pipe.createDiagnosticException</a>
         */
        IOException createDiagnosticException(String stage, IOException cause, MetadataTranscript metadata) {
            long until = Math.min(deadline, System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(FAILURE_GRACE_MILLIS));
            String status = "status unavailable (session cleanup will request termination if still running)";
            String diagnostic = "diagnostics unavailable";
            try {
                if (!process.isAlive() || process.waitFor(Math.max(0, until - System.nanoTime()), TimeUnit.NANOSECONDS)) {
                    status = "exit " + process.exitValue();
                }
                if (metadata != null) {
                    // Only the existing reader consumes stderr, including already buffered bytes.
                    metadata.captureAvailable();
                } else if (diagnostics != null) {
                    diagnostics.get(Math.max(0, until - System.nanoTime()), TimeUnit.NANOSECONDS);
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                cause.addSuppressed(interrupted);
            } catch (IOException | ExecutionException | TimeoutException unavailable) {
                cause.addSuppressed(unavailable);
            }
            if (metadata != null) diagnostic = metadata.transcript();
            else if (diagnostics != null) {
                byte[] bytes = captured.toByteArray();
                diagnostic = new String(bytes, 0, Math.min(bytes.length, limit), StandardCharsets.UTF_8);
                if (!diagnostics.isDone()) diagnostic += " [partial diagnostic capture]";
                if (bytes.length > limit) diagnostic += " [diagnostic limit exceeded; termination requested by drain]";
            }
            if (!process.isAlive()) status = "exit " + process.exitValue();
            return new IOException(stage + ": " + cause.getMessage() + "; native " + status
                    + "; command=" + command + "; stderr=" + diagnostic, cause);
        }
        /** Waits for successful native completion after its media pipes have been consumed.
         * @throws IOException if interrupted, failed or excessive diagnostics
         * @see <a href="../../../../README.md#ffmpegprocesspipeverifyexit">Developer tutorial: FFmpegProcess.Pipe.verifyExit</a>
         */
        void verifyExit() throws IOException {
            try {
                int exit = process.waitFor();
                byte[] bytes = diagnostics == null ? new byte[0] : diagnostics.get();
                if (exit != 0 || bytes.length > limit) throw new IOException("Media process failed (" + exit + "): "
                        + new String(bytes, 0, Math.min(bytes.length, limit), StandardCharsets.UTF_8)
                        + (bytes.length > limit ? " [diagnostic limit exceeded; termination requested by drain]" : ""));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IOException("Media process interrupted", interrupted);
            } catch (ExecutionException failure) {
                throw new IOException("Cannot read native diagnostics", failure.getCause());
            }
        }
    }

    /** Retains the most recent bounded bytes read by the sole structured stderr consumer. */
    static final class MetadataTranscript extends FilterInputStream {
        /** Circular byte buffer, independent of clip duration. */
        private byte[] tail;
        /** Maximum retained bytes. */
        private final int limit;
        /** Next write position. */
        private int next;
        /** Number of retained bytes. */
        private int size;

        /** Wraps the existing buffered decoder stderr stream.
         * @param stream sole metadata stream
         * @param limit maximum retained bytes
         */
        MetadataTranscript(InputStream stream, int limit) { super(stream); this.limit = limit; tail = new byte[Math.min(limit, DIAGNOSTIC_CHUNK_BYTES)]; }

        /** Reads and records one byte, as used by the line parser.
         * @return byte or EOF
         * @throws IOException if the pipe fails
         */
        @Override public int read() throws IOException {
            int value = super.read();
            if (value != -1) {
                if (size == tail.length && tail.length < limit) {
                    tail = Arrays.copyOf(tail, (int) Math.min(limit, 2L * tail.length));
                    next = size;
                }
                tail[next] = (byte) value;
                next = (next + 1) % tail.length;
                if (size < tail.length) size++;
            }
            return value;
        }

        /** Reads only currently available bytes, at most one transcript's capacity.
         * @throws IOException if the pipe fails
         */
        void captureAvailable() throws IOException {
            for (int i = 0; i < limit && available() > 0; i++) if (read() == -1) break;
        }

        /** Returns the retained chronological stderr tail.
         * @return bounded UTF-8 transcript
         */
        String transcript() {
            if (size < tail.length || next == 0) return new String(tail, 0, size, StandardCharsets.UTF_8);
            byte[] ordered = Arrays.copyOfRange(tail, next, tail.length);
            byte[] bytes = Arrays.copyOf(ordered, size);
            System.arraycopy(tail, 0, bytes, ordered.length, next);
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }

    /** Reads one bounded ASCII metadata line without buffering an entire stream.
     * @param stream buffered metadata pipe
     * @param limit maximum bytes before the line-feed delimiter, including discarded carriage returns
     * @return line or null at clean EOF
     * @throws IOException if line exceeds limit
     * @see <a href="../../../../README.md#ffmpegprocessreadmetadataline">Developer tutorial: FFmpegProcess.readMetadataLine</a>
     */
    static String readMetadataLine(InputStream stream, int limit) throws IOException {
        var line = new StringBuilder();
        int value, consumed = 0;
        while ((value = stream.read()) != -1 && value != '\n') {
            if (consumed >= limit) throw new IOException("Native metadata line exceeds limit");
            consumed++;
            if (value != '\r') line.append((char) value);
        }
        return value == -1 && consumed == 0 ? null : line.toString();
    }

    /** Requests forced termination and waits briefly for the root process to exit.
     * Preserve interruption across cleanup; child discovery is necessarily best-effort.
     * @param process subprocess owned by the command runner
     */
    private static void terminateProcess(Process process) {
        if (!process.isAlive()) return;
        boolean interrupted = Thread.interrupted();
        try {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TERMINATION_WAIT_SECONDS);
            while (process.isAlive() && deadline - System.nanoTime() > 0) {
                try {
                    process.waitFor(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
                } catch (InterruptedException cancellation) {
                    interrupted = true;
                }
            }
        } finally {
            if (interrupted) Thread.currentThread().interrupt();
        }
    }
}
