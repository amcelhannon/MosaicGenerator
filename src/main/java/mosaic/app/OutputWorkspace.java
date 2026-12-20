package mosaic.app;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Comparator;
import java.util.List;

/** Owns a CLI staging directory and optionally replaces only the designated, marked output tree.
 * Adapted in principle from the owner's Glitch Lab OutputWorkspace: validate overlap, do not follow
 * symbolic links, and protect nested projects. Unlike that implementation, prior output is retained
 * until the new job succeeds. Explicit-path design and video exports do not replace directories.
 */
final class OutputWorkspace implements AutoCloseable {
    /** Identifies a previous CLI-created output directory, not a security credential. */
    private static final String MARKER = ".mosaic-output";
    /** Identifies the current output directory contract. */
    private static final String MARKER_CONTENT = "MosaicGenerator CLI output v1\n";
    /** Exact designated destination and privately owned sibling staging directory. */
    private final Path target, stage;
    /** Whether replacement was explicitly authorized. */
    private final boolean replace;
    /** Whether stage has been published. */
    private boolean published;

    /** Validates output and creates a private staging tree alongside it.
     * @param project CLI working directory
     * @param replace permission to replace an existing marked directory
     * @throws IOException if inputs and outputs overlap or destination is unsafe
     */
    OutputWorkspace(Path project, boolean replace) throws IOException {
        Path root = project.toRealPath();
        target = root.resolve("output");
        resolveInputDirectory(root, false);
        this.replace = replace;
        validateTarget();
        stage = Files.createTempDirectory(root, ".mosaic-output-");
    }

    /** Resolves only the direct input directory, creating it if requested and absent.
     * A canonical path differing from the expected child also catches directory junctions.
     * @param root actual working directory
     * @param create whether to create the missing input directory
     * @return verified local directory
     * @throws IOException if the directory is missing, linked, or not an ordinary directory
     */
    static Path resolveInputDirectory(Path root, boolean create) throws IOException {
        Path input = root.resolve("input");
        if (create && Files.notExists(input, LinkOption.NOFOLLOW_LINKS)) Files.createDirectory(input);
        requireLocalDirectory(input, "input/");
        return input;
    }

    /** Rejects a linked directory or a directory resolving to any other location.
     * @param directory expected directory under a canonical parent
     * @param label accessible path label for diagnostics
     * @throws IOException if the directory is absent, linked or resolves elsewhere
     */
    private static void requireLocalDirectory(Path directory, String label) throws IOException {
        if (Files.isSymbolicLink(directory) || !Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
                || !directory.toRealPath().equals(directory)) {
            throw new IOException("Refusing linked or nonlocal directory: " + label);
        }
    }

    /** Returns the privately owned output directory for the current job.
     * @return owned staging path
     */
    Path stage() { return stage; }

    /** Checks replacement permission and ownership without following symbolic links.
     * @throws IOException if the designated directory is unsafe or not owned by this CLI
     */
    private void validateTarget() throws IOException {
        if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) return;
        if (!replace) throw new IOException("Output exists; replacement not authorized");
        requireLocalDirectory(target, "output/");
        Path marker = target.resolve(MARKER);
        try (var files = Files.list(target)) {
            if (files.findAny().isEmpty()) return;
        }
        if (!Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS) || !marker.toRealPath().equals(marker)
                || !Files.readString(marker).equals(MARKER_CONTENT)) {
            throw new IOException("Refusing to replace unmarked output directory; move its contents yourself: " + target);
        }
        // Check directories before descending: Windows junctions need not report as symbolic links.
        Files.walkFileTree(target, new SimpleFileVisitor<>() {
            /** Rejects redirects and nested projects before visiting any children. */
            @Override public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) throws IOException {
                validateOutputEntry(directory);
                requireLocalDirectory(directory, "output/");
                return FileVisitResult.CONTINUE;
            }

            /** Rejects links and nested-project markers without following file links. */
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                validateOutputEntry(file);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Rejects links, other reparse redirects, and nested project markers in the old output.
     * @param path entry reached without following symbolic links
     * @throws IOException if replacement would be unsafe
     */
    private static void validateOutputEntry(Path path) throws IOException {
        if (Files.isSymbolicLink(path) || List.of(".git", "pom.xml").contains(path.getFileName().toString())
                || !path.toRealPath().equals(path)) {
            throw new IOException("Output contains links or a nested project; replacement refused");
        }
    }

    /** Resolves the caller's actual existing parent without lexically eliminating traversal.
     * Keep the final component unchanged and do not follow a final symbolic link.
     * @param destination caller-selected file or directory path
     * @return real parent with the original final component attached
     * @throws IOException if the path has no ordinary final component or existing directory parent
     * @see <a href="../../../../README.md#designfilespublishbundle">Developer tutorial: explicit-path publication</a>
     */
    static Path resolveDestination(Path destination) throws IOException {
        Path leaf = destination.getFileName();
        if (leaf == null || leaf.toString().isEmpty() || leaf.toString().equals(".") || leaf.toString().equals("..")) {
            throw new IOException("Output must have an ordinary final path component: " + destination);
        }
        Path parent = destination.toAbsolutePath().getParent();
        if (parent == null) throw new IOException("Output parent must exist: " + destination);
        Path realParent = parent.toRealPath();
        if (!Files.isDirectory(realParent)) throw new IOException("Output parent must be a directory: " + parent);
        return realParent.resolve(leaf);
    }

    /** Publishes completed outputs. If moving the new directory fails, restore the old directory;
     * if restoration itself fails, retain its backup and surface the error instead of deleting it.
     * @return published output path
     * @throws IOException if publication fails (including recovery status if a backup was made),
     *         or if publication succeeds but previous-output cleanup fails (with remaining backup location)
     * @see <a href="../../../../README.md#outputworkspacepublish">Developer tutorial: CLI output publication</a>
     */
    Path publish() throws IOException {
        resolveInputDirectory(target.getParent(), false);
        validateTarget();
        Files.writeString(stage.resolve(MARKER), MARKER_CONTENT, StandardOpenOption.CREATE_NEW);
        Path backup = null;
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
            backup = Files.createTempDirectory(target.getParent(), ".mosaic-previous-");
            try { Files.move(target, backup.resolve("output")); }
            catch (IOException | RuntimeException failed) {
                try { Files.deleteIfExists(backup); }
                catch (IOException | RuntimeException cleanup) { failed.addSuppressed(cleanup); }
                throw failed;
            }
        }
        try { Files.move(stage, target); published = true; }
        catch (IOException | RuntimeException failed) {
            if (backup != null) throw restorePreviousOutput(backup, target, failed);
            throw failed;
        }
        if (backup != null) {
            try {
                deleteOwnedTree(backup);
            } catch (IOException | UncheckedIOException cleanupFailure) {
                // The new output is already published; close() must not roll it back.
                throw new IOException("Output successfully published at " + target
                        + "; previous-output cleanup failed; remaining backup at " + backup, cleanupFailure);
            }
        }
        return target;
    }

    /** Restores the old output after a failed publication and reports the distinct recovery states.
     * The backup is never recursively removed on this failure path.
     * @param backup owned backup directory containing the previous output
     * @param target original absolute output location
     * @param failed primary publication failure
     * @return failure with the publication cause and any secondary recovery or cleanup error
     * @see <a href="../../../../README.md#outputworkspacepublish">Developer tutorial: CLI output recovery</a>
     */
    static IOException restorePreviousOutput(Path backup, Path target, Throwable failed) {
        Path previous = backup.resolve("output");
        String prefix = "Output publication failed (" + failed.getMessage() + "); ";
        try {
            Files.move(previous, target);
        } catch (IOException | RuntimeException restore) {
            var failure = new IOException(prefix + "previous output retained at " + previous
                    + "; restoration failed: " + restore.getMessage(), failed);
            failure.addSuppressed(restore);
            return failure;
        }
        String restored = prefix + "previous output restored at " + target;
        try {
            Files.delete(backup);
        } catch (IOException | RuntimeException cleanup) {
            var failure = new IOException(restored + "; backup directory cleanup failed at " + backup, failed);
            failure.addSuppressed(cleanup);
            return failure;
        }
        return new IOException(restored, failed);
    }

    /** Removes an invocation-owned staging tree after an unsuccessful job.
     * @throws IOException if cleanup fails
     */
    @Override public void close() throws IOException {
        if (!published && Files.exists(stage, LinkOption.NOFOLLOW_LINKS)) deleteOwnedTree(stage);
    }

    /** Deletes a private staging tree or explicitly authorized previous output moved into one.
     * Does not follow symbolic links. Never call with a caller-selected arbitrary directory.
     * @param root owned directory
     * @throws IOException if deleting an entry fails
     */
    static void deleteOwnedTree(Path root) throws IOException {
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }
}
