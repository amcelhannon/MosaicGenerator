package mosaic.app;

import java.awt.image.BufferedImage;
import java.io.*;
import java.math.BigInteger;
import java.nio.file.*;
import java.util.*;
import mosaic.color.ARGB;
import mosaic.color.ColorConversion;
import mosaic.video.VideoMosaicProcessor;

/** Noninteractive whole-file operations. No filesystem operation occurs in the video core.
 * Owned staging files and native subprocesses follow the safety principles in the project owner's
 * Glitch Lab OutputWorkspace, ExportLimits and NativeVideoEncoder; no recipe scheduling is reused.
 * Native command options follow https://ffmpeg.org/ffmpeg.html and https://ffmpeg.org/ffmpeg-filters.html.
 */
public final class MosaicApplication {
    /** BGRA contains four unsigned bytes per pixel. */
    private static final int PIXEL_BYTES = Integer.BYTES;
    /** Stateless application entry points. */
    private MosaicApplication() {}

    /** Completed file workflow measurements.
     * @param sourceFrames number of chronological core updates
     * @param outputFrames number of constant-rate presentation frames
     * @param width encoded width, including MP4 padding
     * @param height encoded height, including MP4 padding
     * @param sourceDurationSeconds half-open source interval length
     * @param outputDurationSeconds constant-rate output interval length
     * @param audioPreserved whether first audio stream was included
     * @param temporaryBytes size of the completed staged encoded file, excluding filesystem overhead
     */
    public record VideoResult(int sourceFrames, long outputFrames, int width, int height,
            double sourceDurationSeconds, double outputDurationSeconds, boolean audioPreserved, long temporaryBytes) {}

    /** Full-source-aspect planning estimate, not a guarantee for callbacks that crop or reshape the domain.
     * @param sourceFrames actual source frame count
     * @param outputFrames exact half-open output frame count
     * @param sourceBytes one decoded BGRA frame in memory
     * @param renderedBytes one rendered BGRA frame in memory, including MP4 padding
     */
    public record VideoEstimate(int sourceFrames, long outputFrames, long sourceBytes, long renderedBytes) {
        /** Adds the decoded source and rendered BGRA frame payloads.
         * This estimate excludes other buffers, peak heap usage and disk storage.
         * @return combined size in bytes for one source frame and one rendered frame
         * @throws ArithmeticException if the sum overflows a long
         * @see <a href="../../../../README.md#mosaicapplicationvideoestimatecombinedframebufferbytes">Developer tutorial: MosaicApplication.VideoEstimate.combinedFrameBufferBytes</a>
         */
        public long combinedFrameBufferBytes() { return Math.addExact(sourceBytes, renderedBytes); }
    }

    /** Inspects real presentation timing and estimates the raw frame-buffer payload assuming the full source aspect
     * ratio. No media is written. The actual callback output is checked again during export.
     * @param input local source video file
     * @param outputWidth requested render width before MP4 padding
     * @param maxFramePixels source/render raster cap
     * @param options explicit resource and encoding settings
     * @return exact source and schedule counts, and an aspect-based frame-buffer estimate
     * @throws IOException if metadata or arithmetic is invalid
     * @see <a href="../../../../README.md#mosaicapplicationestimatevideo">Developer tutorial: frame-buffer estimate</a>
     */
    public static VideoEstimate estimateVideo(Path input, int outputWidth, long maxFramePixels,
            VideoEncodingOptions options) throws IOException {
        if (outputWidth < 1 || maxFramePixels < 1) throw new IllegalArgumentException("Positive raster settings required");
        Path source = input.toRealPath();
        if (!Files.isRegularFile(source)) throw new IOException("Input must be a local regular file");
        var media = VideoSource.inspect(source, options, maxFramePixels, "input");
        try {
            long count = media.calculateOutputFrameIndex(media.durationTicks(), options);
            int height = Math.toIntExact(Math.max(1, Math.round((double) outputWidth * media.height() / media.width())));
            long sourceBytes = Math.multiplyExact((long) media.width() * media.height(), PIXEL_BYTES);
            long renderedBytes = Math.multiplyExact((long) calculateEncodedDimension(outputWidth, options)
                    * calculateEncodedDimension(height, options), PIXEL_BYTES);
            return new VideoEstimate(media.frameCount(), count, sourceBytes, renderedBytes);
        } catch (ArithmeticException excessive) { throw new IOException("Video estimate exceeds representable resource limits", excessive); }
    }

    /** Processes all source frames exactly once, even when the output rate drops them. Repeated output
     * frames reuse the previous rendered bytes. A fresh processor is required. Failures during processing
     * reset it and attempt owned staging cleanup. If cleanup fails after publication, the output and
     * completed processor session remain. Existing output is replaced only with explicit permission.
     * @param input local source video file
     * @param output selected output file, parent must already exist
     * @param processor fresh memory-only processor
     * @param options explicit encoding, audio, overwrite and resource policy
     * @return completed workflow measurements
     * @throws IOException for native, filesystem, timing or resource failures
     * @throws IllegalArgumentException if the processor already has history or configuration is invalid
     * @see <a href="../../../../README.md#mosaicapplicationprocessvideo">Developer tutorial: transactional file export</a>
     */
    public static VideoResult processVideo(Path input, Path output, VideoMosaicProcessor processor,
            VideoEncodingOptions options) throws IOException {
        return processVideo(input, output, processor, options, SceneRegeneration.continuous());
    }

    /** Exports one continuous sequential session with optional artistic scene events.
     * @param input local source file
     * @param output explicitly selected destination
     * @param processor fresh source-frame processor
     * @param options encoding and resource limits
     * @param scenes optional regeneration policy, independent of CFR sampling
     * @return verified completed export measurements
     * @throws IOException on processing, native or filesystem failure, including cleanup after publication
     * @throws IllegalArgumentException for unsupported regeneration or nonfresh processor
     */
    public static VideoResult processVideo(Path input, Path output, VideoMosaicProcessor processor,
            VideoEncodingOptions options, SceneRegeneration scenes) throws IOException {
        Objects.requireNonNull(processor, "processor");
        Objects.requireNonNull(scenes, "scenes");
        if (scenes.mode() != SceneRegeneration.Mode.CONTINUOUS && !processor.canRegenerate()) {
            throw new IllegalArgumentException("Scene regeneration requires a generator callback");
        }
        Objects.requireNonNull(options, "options");
        if (processor.getIdentityEpoch() != 0) throw new IllegalArgumentException("Reset processor before file export");
        Path source = input.toRealPath();
        if (!Files.isRegularFile(source)) throw new IOException("Input must be a local regular file");
        Path target = validateOutput(source, output, options);
        VideoSource media = VideoSource.inspect(source, options, processor.options().maxFramePixels(), "input");
        preflightEncoders(options, media.audioRate() > 0);
        Path workspace = null;
        boolean complete = false;
        Throwable primaryFailure = null;
        try {
            long count = media.calculateOutputFrameIndex(media.durationTicks(), options);
            if (count < 1 || count > options.maxFrames()) throw new IOException("Output frame limit exceeded");
            long sourcePixels = (long) media.width() * media.height();
            long sourceWork = Math.multiplyExact(sourcePixels, media.frameCount());
            if (sourceWork > options.maxPixelWork()) throw new IOException("Source exceeds pixel-work budget; shorten or reduce the source");
            if (!scenes.sourceFrames().isEmpty() && scenes.sourceFrames().getLast() >= media.frameCount()) {
                throw new IOException("Explicit scene frame is outside the source video");
            }
            if (Files.getFileStore(target.getParent()).getUsableSpace() == 0) throw new IOException("No space for staged encoded output");
            workspace = Files.createTempDirectory(target.getParent(), ".mosaic-video-");
            Path staged = workspace.resolve(options.format() == VideoEncodingOptions.Format.MKV ? "result.mkv" : "result.mp4");
            var dimensions = FFmpegProcess.runStreaming(options.commandTimeoutSeconds(), session ->
                    streamVideo(session, source, staged, media, processor, options, scenes, count, sourceWork));
            int width = dimensions[0], height = dimensions[1];
            long used = Files.size(staged);
            if (used > options.maxTemporaryBytes()) throw new IOException("Encoded output exceeds staging budget; raise budget or shorten clip");
            VideoSource result = VideoSource.inspect(staged, options, Integer.MAX_VALUE / PIXEL_BYTES, "staged-output");
            if (result.width() != width || result.height() != height || result.audioRate() != media.audioRate()
                    || result.audioChannels() != media.audioChannels()) throw new IOException("Encoded stream verification failed");
            result.verifySchedule(count, options);
            result.verifyAudio(staged, options, media.outputAudioSamples(count, options));
            // Recheck after the expensive work; no caller directory is ever removed.
            validateOutput(source, target, options);
            if (options.replaceExisting()) Files.move(staged, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            else Files.move(staged, target);
            complete = true;
            return new VideoResult(media.frameCount(), count, width, height, media.convertTicksToSeconds(
                    media.durationTicks()),
                    (double) count * options.rateDenominator() / options.rateNumerator(), media.audioRate() > 0, used);
        } catch (ArithmeticException excessive) {
            var failure = new IOException("Video resource arithmetic overflow", excessive);
            primaryFailure = failure;
            throw failure;
        } catch (IOException | RuntimeException | Error failure) {
            primaryFailure = failure;
            throw failure;
        } finally {
            try {
                if (!complete) processor.reset();
                if (workspace != null) {
                    try (var files = Files.list(workspace)) {
                        for (Path file : files.toList()) Files.deleteIfExists(file);
                    }
                    Files.deleteIfExists(workspace);
                }
            } catch (IOException | RuntimeException cleanup) {
                if (primaryFailure != null) primaryFailure.addSuppressed(cleanup);
                else if (complete) throw new IOException("Video successfully published at " + target
                        + "; staging cleanup failed at " + workspace, cleanup);
                else throw cleanup;
            }
        }
    }

    /** Resolves real parent and rejects unsafe replacement or wrong output suffix.
     * @param source real source file
     * @param output requested output file
     * @param options overwrite and container policy
     * @return resolved target path
     * @throws IOException for unsafe or incompatible targets
     */
    private static Path validateOutput(Path source, Path output, VideoEncodingOptions options) throws IOException {
        Path target = OutputWorkspace.resolveDestination(output);
        String suffix = options.format() == VideoEncodingOptions.Format.MKV ? ".mkv" : ".mp4";
        if (!target.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(suffix)
                || target.equals(source) || Files.isSymbolicLink(target)) throw new IOException("Unsafe output or incorrect extension");
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS) && (!options.replaceExisting()
                || !Files.isRegularFile(target) || Files.isSameFile(source, target))) throw new IOException("Output replacement not authorized or unsafe");
        return target;
    }

    /** Checks actual native encoder availability before creating scratch output.
     * @param options selected codecs and limits
     * @param includeAudio whether source audio is to be encoded
     * @throws IOException when the requested encoders are unavailable
     */
    private static void preflightEncoders(VideoEncodingOptions options, boolean includeAudio) throws IOException {
        String encoders = FFmpegProcess.runCommand(List.of(FFmpegProcess.getFFmpegExecutable(), "-hide_banner", "-encoders"),
                options.maxDiagnosticBytes(), options.commandTimeoutSeconds());
        String video = options.format() == VideoEncodingOptions.Format.MKV ? "ffv1" : "libx264";
        String audio = options.format() == VideoEncodingOptions.Format.MKV ? "pcm_s16le" : "aac";
        if (!hasEncoder(encoders, video) || includeAudio && !hasEncoder(encoders, audio)) throw new IOException("Required FFmpeg encoder unavailable");
    }

    /** Matches a complete encoder name in FFmpeg's tabular output.
     * @param listing FFmpeg encoder listing
     * @param name required codec implementation
     * @return whether the exact name appears
     */
    private static boolean hasEncoder(String listing, String name) {
        return listing.lines().map(String::strip).map(line -> line.split("\\s+"))
                .anyMatch(fields -> fields.length > 1 && fields[1].equals(name));
    }

    /** Runs the decoder and encoder together, keeping only a source frame, its display and
     * one-frame timestamp lookahead. FFmpeg metadata is emitted before each raw frame; integer
     * PTS and ordinal are authoritative, never the rounded pts_time or scdet diagnostic time.
     * @param session native-process owner and cancellation boundary
     * @param source local source
     * @param staged private encoded target
     * @param media preflighted frame clock and stream metadata
     * @param processor source-frame session
     * @param options resource and encoding controls
     * @param scenes scene policy
     * @param count exact output sample count
     * @param sourceWork total source pixel visits
     * @return actual encoded width and height
     * @throws IOException on incomplete/mismatched frame stream or native failure
     * @see <a href="../../../../README.md#mosaicapplicationstreamvideo">Developer tutorial: bounded frame transport</a>
     */
    private static int[] streamVideo(FFmpegProcess.Session session, Path source, Path staged, VideoSource media,
            VideoMosaicProcessor processor, VideoEncodingOptions options, SceneRegeneration scenes, long count,
            long sourceWork) throws IOException {
        // FFmpeg metadata filter's direct pipe output keeps ordinal and integer PTS associated with
        // the very same decoded frame. scdet emits lavfi.scd.time only on actual detector events.
        // https://ffmpeg.org/ffmpeg-filters.html#metadata and #scdet
        String metadataPipe = ":file='pipe\\:2':direct=1";
        String filter = "settb=expr=" + media.timeNumerator() + "/" + media.timeDenominator() + ",";
        if (scenes.mode() == SceneRegeneration.Mode.AUTOMATIC) {
            filter += "metadata=mode=delete:key=lavfi.scd.time,scdet=threshold=" + scenes.sensitivity() + ",metadata=mode=print:key=lavfi.scd.time" + metadataPipe + ",";
        }
        filter += "metadata=mode=add:key=mosaic.marker:value=1,metadata=mode=print:key=mosaic.marker" + metadataPipe;
        var decoder = session.start(List.of(FFmpegProcess.getFFmpegExecutable(), "-v", "error", "-nostdin", "-copyts",
                "-protocol_whitelist", "file,pipe", "-format_whitelist", VideoSource.CONTAINERS, "-noautorotate", "-i", source.toString(),
                "-map", "0:v:0", "-an", "-sn", "-dn", "-vf", filter, "-fps_mode", "passthrough", "-pix_fmt", "bgra", "-f", "rawvideo",
                "pipe:1"), options.maxDiagnosticBytes(), true);
        var metadata = new FFmpegProcess.MetadataTranscript(new BufferedInputStream(decoder.process().getErrorStream()), options.maxDiagnosticBytes());
        var raw = new BufferedInputStream(decoder.process().getInputStream());
        var digest = VideoSource.createTimingDigest();
        byte[] pixels = new byte[Math.toIntExact((long) media.width() * media.height() * PIXEL_BYTES)];
        FFmpegProcess.Pipe encoder = null;
        String stage = "input decoder";
        try {
            decoder.process().getOutputStream().close();
            FrameEvent event = readFrameEvent(metadata, 0, options.maxDiagnosticBytes());
            OutputStream encoded = null;
            int width = 0, height = 0, renderedWidth = 0, renderedHeight = 0;
            long written = 0;
            int explicitIndex = 0;
            for (int i = 0; i < media.frameCount(); i++) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("Video processing interrupted");
                if (event == null || (i == 0 && event.tick() != media.firstTick())) throw new IOException("Missing or shifted decoder metadata: expected first PTS " + media.firstTick() + ", ordinal " + i + ", actual " + event);
                VideoSource.updateTimingDigest(digest, event.tick());
                long tick = Math.subtractExact(event.tick(), media.firstTick());
                if (raw.readNBytes(pixels, 0, pixels.length) != pixels.length) throw new IOException("Truncated decoded frame");
                boolean explicit = explicitIndex < scenes.sourceFrames().size() && scenes.sourceFrames().get(explicitIndex) == i;
                if (explicit) explicitIndex++;
                BufferedImage frame = processor.processFrame(readFrame(pixels, media.width(), media.height()),
                        media.convertTicksToSeconds(tick), explicit || event.scene());
                if (i == 0) {
                    renderedWidth = frame.getWidth(); renderedHeight = frame.getHeight();
                    width = calculateEncodedDimension(renderedWidth, options);
                    height = calculateEncodedDimension(renderedHeight, options);
                    stage = "render resource validation";
                    long visits = Math.multiplyExact((long) width * height, Math.addExact(count, media.frameCount()));
                    if (Math.addExact(sourceWork, visits) > options.maxPixelWork()) {
                        throw new IOException("Combined source, render and output pixel work exceeds budget; reduce output size/rate or clip length");
                    }
                    stage = "encoder";
                    encoder = session.start(buildEncodingCommand(source, staged, media, width, height, count,
                            options), options.maxDiagnosticBytes(), false);
                    encoded = new BufferedOutputStream(encoder.process().getOutputStream());
                    stage = "input decoder";
                } else if (frame.getWidth() != renderedWidth || frame.getHeight() != renderedHeight) {
                    stage = "render dimension validation";
                    throw new IOException("Changing rendered dimensions unsupported");
                }
                FrameEvent next = i + 1 < media.frameCount() ? readFrameEvent(metadata, i + 1, options.maxDiagnosticBytes()) : null;
                if (i + 1 < media.frameCount() && (next == null || next.tick() <= event.tick())) throw new IOException("Missing or unordered decoder timestamp");
                long from = media.calculateOutputFrameIndex(tick, options);
                long until = media.calculateOutputFrameIndex(next == null ? media.durationTicks()
                        : Math.subtractExact(next.tick(), media.firstTick()), options);
                if (from != written || until < from || until > count) throw new IOException("Decoder clock disagrees with preflight schedule");
                if (until > from) {
                    byte[] display = convertFrameToBgra(frame, width, height, options.backgroundArgb());
                    stage = "encoder";
                    for (long sample = from; sample < until; sample++) encoded.write(display);
                    stage = "input decoder";
                    written = until;
                }
                event = next;
            }
            if (raw.read() != -1 || readFrameEvent(metadata, media.frameCount(), options.maxDiagnosticBytes()) != null
                    || !HexFormat.of().formatHex(digest.digest()).equals(media.timingDigest()) || written != count) {
                throw new IOException("Decoded timeline differs from preflight");
            }
            decoder.verifyExit();
            stage = "encoder";
            encoded.close();
            encoder.verifyExit();
            return new int[]{width, height};
        } catch (IOException failure) {
            if (stage.equals("encoder")) {
                if (encoder == null) throw new IOException("encoder startup: " + failure.getMessage(), failure);
                throw encoder.createDiagnosticException("encoder", failure, null);
            }
            if (stage.equals("input decoder")) throw decoder.createDiagnosticException(stage, failure, metadata);
            throw new IOException(stage + ": " + failure.getMessage(), failure);
        }
    }

    /** One decoded frame identity, with optional scene event.
     * @param tick absolute integer presentation tick
     * @param scene whether FFmpeg scdet marked this source frame
     */
    private record FrameEvent(long tick, boolean scene) {}

    /** Reads one mandatory marker and optional preceding scene event from the same filter graph.
     * Unexpected diagnostics fail closed rather than being misinterpreted as frame metadata.
     * @param stream native structured metadata stream
     * @param ordinal expected source-frame index
     * @param limit maximum line bytes
     * @return event or null at end of stream
     * @throws IOException for incomplete, unordered or invalid metadata
     * @see <a href="../../../../README.md#mosaicapplicationreadframeevent">Developer tutorial: MosaicApplication.readFrameEvent</a>
     */
    private static FrameEvent readFrameEvent(InputStream stream, int ordinal, int limit) throws IOException {
        String header = FFmpegProcess.readMetadataLine(stream, limit);
        if (header == null) return null;
        long tick = readFrameTick(header, ordinal);
        String marker = FFmpegProcess.readMetadataLine(stream, limit);
        boolean scene = marker != null && marker.startsWith("lavfi.scd.time=");
        if (scene) {
            if (readFrameTick(FFmpegProcess.readMetadataLine(stream, limit), ordinal) != tick) throw new IOException("Scene event identity mismatch");
            marker = FFmpegProcess.readMetadataLine(stream, limit);
        }
        if (!"mosaic.marker=1".equals(marker)) throw new IOException("Unexpected decoder metadata: " + marker);
        return new FrameEvent(tick, scene);
    }

    /** Reads integer frame identity and PTS; deliberately ignores the diagnostic decimal time.
     * @param header FFmpeg metadata header
     * @param ordinal expected source frame
     * @return absolute PTS in the preflighted time base
     * @throws IOException on invalid or out-of-order metadata
     * @see <a href="../../../../README.md#mosaicapplicationreadframetick">Developer tutorial: MosaicApplication.readFrameTick</a>
     */
    private static long readFrameTick(String header, int ordinal) throws IOException {
        if (header == null) throw new IOException("Missing decoder metadata header");
        String[] fields = header.strip().split("\\s+");
        if (fields.length != 3 || !fields[0].equals("frame:" + ordinal) || !fields[1].startsWith("pts:")) {
            throw new IOException("Unexpected decoder metadata: " + header);
        }
        try { return Long.parseLong(fields[1].substring("pts:".length())); }
        catch (NumberFormatException invalid) { throw new IOException("Invalid decoder timestamp", invalid); }
    }

    /** Decodes one BGRA frame to Java's straight ARGB representation.
     * @param bytes complete frame bytes
     * @param width source width
     * @param height source height
     * @return independent raster
     */
    private static BufferedImage readFrame(byte[] bytes, int width, int height) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] row = new int[width];
        int offset = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int blue = Byte.toUnsignedInt(bytes[offset++]), green = Byte.toUnsignedInt(bytes[offset++]);
                int red = Byte.toUnsignedInt(bytes[offset++]), alpha = Byte.toUnsignedInt(bytes[offset++]);
                row[x] = ARGB.pack(alpha, red, green, blue);
            }
            result.setRGB(0, y, width, 1, row, 0, width);
        }
        return result;
    }

    /** Rounds MP4 dimensions up to even values for 4:2:0 chroma planes; MKV is unchanged.
     * @param dimension original rendered dimension
     * @param options container policy
     * @return encoded dimension
     * @see <a href="../../../../README.md#mosaicapplicationcalculateencodeddimension">Developer tutorial: MosaicApplication.calculateEncodedDimension</a>
     */
    private static int calculateEncodedDimension(int dimension, VideoEncodingOptions options) {
        return options.format() == VideoEncodingOptions.Format.MP4 ? Math.addExact(dimension, dimension % 2) : dimension;
    }

    /** Converts a rendered raster to raw BGRA bytes. For MP4, composites in linear light
     * over the supplied opaque background before writing the channels.
     * @param frame rendered ARGB raster
     * @param width encoded width
     * @param height encoded height
     * @param backgroundArgb opaque background or null for lossless alpha
     * @return one complete BGRA frame, padded with background where necessary
     * @see <a href="../../../../README.md#mosaicapplicationconvertframetobgra">Developer tutorial: video alpha and padding</a>
     */
    private static byte[] convertFrameToBgra(BufferedImage frame, int width, int height, Integer backgroundArgb) {
        byte[] result = new byte[Math.toIntExact((long) width * height * PIXEL_BYTES)];
        int byteOffset = 0;
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int argb = x < frame.getWidth() && y < frame.getHeight() ? frame.getRGB(x, y)
                    : Objects.requireNonNull(backgroundArgb);
            if (backgroundArgb != null && ARGB.alpha(argb) != ARGB.MAX_CHANNEL) {
                double alpha = (double) ARGB.alpha(argb) / ARGB.MAX_CHANNEL;
                argb = ARGB.pack(ARGB.MAX_CHANNEL, compositeChannel(ARGB.red(argb), ARGB.red(backgroundArgb), alpha),
                        compositeChannel(ARGB.green(argb), ARGB.green(backgroundArgb), alpha), compositeChannel(
                                ARGB.blue(argb), ARGB.blue(backgroundArgb), alpha));
            }
            result[byteOffset++] = (byte) ARGB.blue(argb); result[byteOffset++] = (byte) ARGB.green(argb);
            result[byteOffset++] = (byte) ARGB.red(argb); result[byteOffset++] = (byte) ARGB.alpha(argb);
        }
        return result;
    }

    /** Composites one encoded channel over an opaque background with the existing sRGB transfer functions.
     * @param foregroundChannel encoded source channel
     * @param backgroundChannel encoded opaque channel
     * @param alpha normalized source opacity
     * @return encoded composite channel
     * @see <a href="../../../../README.md#mosaicapplicationcompositechannel">Developer tutorial: MosaicApplication.compositeChannel</a>
     */
    private static int compositeChannel(int foregroundChannel, int backgroundChannel, double alpha) {
        return ColorConversion.toSrgb(alpha * ColorConversion.toLinear(foregroundChannel)
                + (1 - alpha) * ColorConversion.toLinear(backgroundChannel));
    }

    /** Builds the encoder command with a finite audio sample interval relative to the first video PTS.
     * FFmpeg aresample first_pts inserts or removes leading samples; apad and atrim bound the tail.
     * @param source original file for audio
     * @param staged owned output path
     * @param media validated source timing and audio metadata
     * @param width encoded width
     * @param height encoded height
     * @param count exact output frame count
     * @param options encoding policy
     * @return native command reading sequential BGRA from stdin
     * @throws IOException if audio interval is invalid
     * @see <a href="../../../../README.md#mosaicapplicationbuildencodingcommand">Developer tutorial: audio alignment and native publication</a>
     */
    private static List<String> buildEncodingCommand(Path source, Path staged, VideoSource media, int width,
            int height,
            long count, VideoEncodingOptions options) throws IOException {
        boolean mkv = options.format() == VideoEncodingOptions.Format.MKV;
        var command = new ArrayList<>(List.of(FFmpegProcess.getFFmpegExecutable(), "-v", "error", "-nostdin", "-n", "-copyts",
                "-f", "rawvideo", "-pixel_format", "bgra", "-video_size", width + "x" + height,
                "-framerate", options.rateNumerator() + "/" + options.rateDenominator(), "-i", "pipe:0"));
        if (media.audioRate() > 0) command.addAll(List.of("-itsoffset", media.calculateAudioInputOffsetSeconds(),
                "-protocol_whitelist", "file,pipe",
                "-format_whitelist", VideoSource.CONTAINERS, "-i", source.toString()));
        command.addAll(List.of("-map", "0:v:0", "-c:v", mkv ? "ffv1" : "libx264", "-pix_fmt", mkv ? "bgra" : "yuv420p"));
        if (media.audioRate() > 0) {
            long samples = media.outputAudioSamples(count, options);
            if (samples <= 0) throw new IOException("Output audio interval is shorter than one sample");
            command.addAll(List.of("-map", "1:a:0", "-af", "aresample=async=1:first_pts=0,apad,atrim=end_sample=" + samples,
                    "-ar", Integer.toString(media.audioRate()), "-c:a", mkv ? "pcm_s16le" : "aac"));
        } else command.add("-an");
        // MOV/MP4's default 1000-tick movie time base rounds edit-list durations. Use a common
        // integer clock for the rational video intervals and PCM sample intervals instead.
        if (!mkv) command.addAll(List.of("-movie_timescale", Integer.toString(calculateMovieTimescale(media,
                options))));
        command.addAll(List.of("-fs", Long.toString(options.maxTemporaryBytes()), staged.toString()));
        return command;
    }
    /** Derives a movie-clock timescale divisible by the reduced video rate numerator and the
     * audio sample rate. This avoids millisecond edit-list rounding for fractional video rates.
     * FFmpeg MOV/MP4 muxer option: https://ffmpeg.org/ffmpeg-formats.html (movie_timescale).
     * @param media source audio sample rate, or no audio
     * @param options rational output frame rate
     * @return positive timescale in ticks per second
     * @throws ArithmeticException if the exact common integer clock exceeds FFmpeg's integer range
     * @see <a href="../../../../README.md#mosaicapplicationcalculatemovietimescale">Developer tutorial: exact MP4 movie clock</a>
     */
    private static int calculateMovieTimescale(VideoSource media, VideoEncodingOptions options) {
        BigInteger numerator = BigInteger.valueOf(options.rateNumerator());
        BigInteger denominator = BigInteger.valueOf(options.rateDenominator());
        BigInteger videoClock = numerator.divide(numerator.gcd(denominator));
        if (media.audioRate() == 0) return videoClock.intValueExact();
        BigInteger audioClock = BigInteger.valueOf(media.audioRate());
        return videoClock.divide(videoClock.gcd(audioClock)).multiply(audioClock).intValueExact();
    }

}
