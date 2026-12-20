package mosaic.app;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;
import mosaic.fabrication.*;
import mosaic.generation.*;
import mosaic.geometry.*;
import mosaic.image.*;
import mosaic.material.*;
import mosaic.model.*;
import mosaic.render.*;
import mosaic.video.*;

/** Guided application entry point. All generation, editing, matching, rendering and fabrication
 * operations are calls to the same public APIs available to noninteractive consumers.
 * Menu and prompt organization follow Glitch Lab Main/ConsoleInput, not its recipe model.
 */
public final class Main {
    /** Simple-workflow requested piece count, a presentation default rather than an algorithm constant. */
    private static final int DEFAULT_PIECES = 150;
    /** Simple tile workflow row count. */
    private static final int DEFAULT_ROWS = 12;
    /** Guided finished width in millimeters for palette and fabrication reports. */
    private static final double DEFAULT_FINISHED_WIDTH_MM = 300;
    /** Default raster preview width. */
    private static final int DEFAULT_PREVIEW_WIDTH = 1200;
    /** Guided output frame rate, an editable presentation default. */
    private static final int DEFAULT_VIDEO_RATE = 30;
    /** Guided export work cap: five minutes at the default rate, not an algorithm setting. */
    private static final int DEFAULT_VIDEO_FRAME_LIMIT = 5 * 60 * DEFAULT_VIDEO_RATE;
    /** Guided staged encoded-file budget, in GiB. */
    private static final int DEFAULT_ENCODED_BUDGET_GIB = 8;
    /** Guided captured diagnostics budget, in MiB. */
    private static final int DEFAULT_DIAGNOSTICS_MIB = 16;
    /** Guided deadline in seconds; the caller may extend it for expensive work. */
    private static final int DEFAULT_PIPELINE_DEADLINE_SECONDS = 3600;
    /** Default CLI raster cap: a 4K UHD raster, not a core API limit. */
    private static final long DEFAULT_RASTER_PIXELS = 3840L * 2160;
    /** Memory conversion used for displayed resource units. */
    private static final long MIB = 1L << 20, GIB = 1L << 30;
    /** Thumbnail settings chosen for legible labeled comparisons. */
    private static final int COMPARISON_WIDTH = 480, COMPARISON_HEIGHT = 320, COMPARISON_COLUMNS = 3;
    /** Explains the tile fabrication consequence before offering ordinary refinement. */
    private static final String TILE_REFINEMENT_NOTICE = "Ordinary refinement turns this grid into individually editable pieces. "
            + "Keep the original grid design for positive grout and tile assembly blueprints.";
    /** Local file discovery suffixes for the JDK still-image readers and approved native containers. */
    private static final Set<String> IMAGES = Set.of("png", "jpg", "jpeg", "bmp", "gif", "tif", "tiff");
    /** File suffixes for the approved native video demuxer families. */
    private static final Set<String> VIDEOS = Set.of("mp4", "mkv", "mov", "avi", "webm", "ts", "m4v");
    /** Menu labels are a presentation convention; indices select the existing public operations. */
    private static final List<String> GENERATORS = List.of("Irregular", "Tiles", "Rectangles", "Triangles");
    /** CLI root, containing input/ and the dedicated output/ directory. */
    private final Path root;
    /** Caller-owned console interface. */
    private final ConsoleInput console;
    /** Console diagnostics. */
    private final PrintStream out;

    /** Creates a testable CLI session.
     * @param root working project directory
     * @param input caller-owned scanner
     * @param output caller-owned console
     * @throws IOException if the working directory cannot be resolved
     */
    Main(Path root, Scanner input, PrintStream output) throws IOException {
        this.root = root.toRealPath();
        this.console = new ConsoleInput(input, output);
        this.out = output;
    }

    /** Starts the CLI directly from IntelliJ or the executable distribution.
     * @param args no command-line options required
     */
    public static void main(String[] args) {
        if (args.length != 0) { System.err.println("Run Main without arguments; use input/ in the working directory."); return; }
        try { new Main(Path.of(""), new Scanner(System.in), System.out).run(); }
        catch (IOException failure) { System.err.println("Cannot open the working directory; run Main from the project folder."); }
    }

    /** Guides independent jobs, staging before publication and reporting publication or recovery status.
     * @see <a href="../../../../README.md#mainrun">Developer tutorial: Main.run</a>
     */
    void run() {
        out.println("MOSAICGENERATOR — image mosaics, fabrication and video\nPress Enter to accept defaults in brackets.");
        try {
            OutputWorkspace.resolveInputDirectory(root, true);
            while (true) {
                out.println("\n1. Generate mosaic\n2. Open or edit saved design\n3. Compare all generators\n4. Fabrication and blueprints\n5. Process video\n0. Exit");
                int operation = console.readInteger("Mode", 1, 0, 5);
                if (operation == 0) return;
                try {
                    boolean replace = !Files.exists(root.resolve("output"), LinkOption.NOFOLLOW_LINKS)
                            || console.readYesNo("Replace previous MosaicGenerator output on success?", true);
                    if (!replace) { out.println("Previous output retained. Move it elsewhere to run another job."); continue; }
                    try (var workspace = new OutputWorkspace(root, replace)) {
                        switch (operation) {
                            case 1 -> generateDesign(workspace.stage());
                            case 2 -> editDesign(workspace.stage());
                            case 3 -> compareGenerators(workspace.stage());
                            case 4 -> generateFabricationOutputs(workspace.stage());
                            case 5 -> processVideo(workspace.stage());
                            default -> throw new AssertionError(operation);
                        }
                        workspace.publish();
                        out.println("Saved to output/");
                    }
                } catch (IOException | IllegalArgumentException | IllegalStateException | ArithmeticException failure) {
                    out.println("Error: " + formatRelativeDiagnostic(failure.getMessage()));
                }
            }
        } catch (NoSuchElementException closed) { out.println("Input closed. Unpublished output was not retained."); }
        catch (IOException failure) { out.println("Cannot initialize input directory: " + formatRelativeDiagnostic(failure.getMessage())); }
    }

    /** Displays diagnostic paths within the actual CLI root relative to that root.
     * Native diagnostics may use forward slashes even on Windows; retain other diagnostic text.
     * @param message exception detail, possibly null
     * @return user-facing diagnostic with project paths made relative
     */
    private String formatRelativeDiagnostic(String message) {
        if (message == null) return "No additional detail.";
        String prefix = root.toString() + root.getFileSystem().getSeparator();
        return message.replace(prefix, "").replace(prefix.replace('\\', '/'), "");
    }

    /** Discovers supported regular files directly in input/, rejecting links and escaping paths.
     * @param suffixes allowed lowercase suffixes
     * @param label prompt label
     * @return selected real path
     * @throws IOException if discovery or resolution fails
     * @see <a href="../../../../README.md#mainselectfile">Developer tutorial: Main.selectFile</a>
     */
    private Path selectFile(Set<String> suffixes, String label) throws IOException {
        Path input = OutputWorkspace.resolveInputDirectory(root, false);
        List<Path> files;
        try (var entries = Files.list(input)) {
            files = entries.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)
                    && suffixes.contains(extractFileSuffix(p))).sorted().toList();
        }
        if (files.isEmpty()) throw new IOException("No " + label + " files in input/; supported: " + suffixes);
        Path selected = files.get(console.chooseOption(label, files.stream().map(
                p -> p.getFileName().toString()).toList()));
        // Check again after the prompt rather than following a substituted directory or file link.
        OutputWorkspace.resolveInputDirectory(root, false);
        if (!Files.isRegularFile(selected, LinkOption.NOFOLLOW_LINKS)
                || !selected.toRealPath().equals(selected)) throw new IOException("Selected file is not a local regular file in input/");
        return selected;
    }

    /** Extracts a lowercase filename suffix.
     * @param path filename
     * @return suffix without dot, or empty
     * @see <a href="../../../../README.md#mainextractfilesuffix">Developer tutorial: Main.extractFileSuffix</a>
     */
    private static String extractFileSuffix(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** Loads a source through the noninteractive raster preflight.
     * @return original image
     * @throws IOException for missing or invalid input
     * @see <a href="../../../../README.md#mainreadsourceimage">Developer tutorial: Main.readSourceImage</a>
     */
    private BufferedImage readSourceImage() throws IOException {
        return DesignFiles.readImage(selectFile(IMAGES, "Source image"), DEFAULT_RASTER_PIXELS);
    }

    /** Prompts for a generator and returns a callback composed only from public still generators.
     * @param advanced expose analysis and tile/rectangle controls
     * @param explicitOnly require shared-boundary geometry for adaptive video
     * @return chosen generator callback
     * @see <a href="../../../../README.md#mainchoosegenerator">Developer tutorial: Main.chooseGenerator</a>
     */
    private Function<BufferedImage, MosaicDesign> chooseGenerator(boolean advanced, boolean explicitOnly) {
        List<String> choices = explicitOnly ? List.of(GENERATORS.get(0), GENERATORS.get(2), GENERATORS.get(3)) : GENERATORS;
        int mode = GENERATORS.indexOf(choices.get(console.chooseOption("Generator", choices)));
        int count = console.readInteger(mode == 1 ? "Requested tile rows" : "Requested pieces",
                mode == 1 ? DEFAULT_ROWS : DEFAULT_PIECES, mode == 3 ? 2 : 1, Integer.MAX_VALUE);
        if (mode == 1) {
            var policies = TileParameters.EdgePolicy.values();
            var policy = advanced ? policies[console.chooseOption("Tile edges", Arrays.stream(policies).map(
                    Enum::name).toList())] : TileParameters.EdgePolicy.PARTIAL;
            return image -> TileGenerator.generate(image, new TileParameters(count, policy));
        }
        AnalysisOptions analysis = advanced ? new AnalysisOptions(console.readInteger(
                "Analysis maximum side (0 = no cap)", 0, 0, Integer.MAX_VALUE),
                console.readInteger("Statistics payload budget (MiB)",
                        Math.toIntExact(RectangularRegionStatistics.DEFAULT_TABLE_BUDGET_BYTES / MIB), 1, Integer.MAX_VALUE) * MIB)
                        : AnalysisOptions.fullResolution();
        return switch (mode) {
            case 0 -> image -> IrregularGenerator.generate(image, new IrregularParameters(count), analysis);
            case 2 -> {
                int minimum = advanced ? console.readInteger("Minimum rectangle side (source pixels)", 1, 1,
                        Integer.MAX_VALUE) : 1;
                yield image -> RectangleGenerator.generate(image, new RectangleParameters(count, minimum), analysis);
            }
            case 3 -> image -> TriangulationGenerator.generate(image, new TriangulationParameters(count), analysis);
            default -> throw new AssertionError(mode);
        };
    }

    /** Exports a design and verifies the CLI preview raster cap before allocation.
     * @param stage owned job directory
     * @param design result
     * @param advanced allow preview width selection
     * @throws IOException if writing fails
     * @see <a href="../../../../README.md#mainsavedesign">Developer tutorial: Main.saveDesign</a>
     */
    private void saveDesign(Path stage, MosaicDesign design, boolean advanced) throws IOException {
        int width = advanced ? console.readInteger("Preview width (pixels)", DEFAULT_PREVIEW_WIDTH, 1,
                Integer.MAX_VALUE) : DEFAULT_PREVIEW_WIDTH;
        var domain = design.geometry().domain();
        long height = Math.max(1, Math.round((double) width * domain.height() / domain.width()));
        if (height > DEFAULT_RASTER_PIXELS / width) throw new IllegalArgumentException("Preview exceeds CLI raster budget; select a smaller width");
        DesignFiles.exportDesign(stage.resolve("design"), design, new RenderingOptions(width));
        out.println("Actual pieces: " + design.geometry().pieceCount());
    }

    /** Generates a new design with optional refinement, material assignment and physical reports.
     * @param stage private job directory
     * @throws IOException if input or output fails
     * @see <a href="../../../../README.md#maingeneratedesign">Developer tutorial: Main.generateDesign</a>
     */
    private void generateDesign(Path stage) throws IOException {
        BufferedImage source = readSourceImage();
        boolean advanced = console.readYesNo("Advanced controls?", false);
        MosaicDesign design = chooseGenerator(advanced, false).apply(source);
        if (advanced && design.geometry() instanceof TileGrid) out.println(TILE_REFINEMENT_NOTICE);
        if (advanced && console.readYesNo("Refine geometry?", false)) design = refine(source, design);
        if (console.readYesNo("Assign materials or generate palette?", false)) assignMaterials(design);
        boolean palette = console.readYesNo("Export used-material palette (CSV)?", false);
        boolean fabrication = console.readYesNo("Export fabrication plans and templates?", false);
        FabricationGeometry physical = fabrication ? exportFabrication(stage, design) : null;
        if (palette) {
            if (physical == null) {
                // Palette-only reports describe all nominal pieces at an explicitly selected physical scale.
                physical = FabricationGeometry.prepare(design, readFinishedWidth(), Set.of());
            }
            exportPalette(stage, physical);
        }
        saveDesign(stage, design, advanced);
    }

    /** Opens a native design, optionally importing an own-format edited SVG.
     * @param stage job output directory
     * @throws IOException if input or output fails
     * @see <a href="../../../../README.md#maineditdesign">Developer tutorial: Main.editDesign</a>
     */
    private void editDesign(Path stage) throws IOException {
        MosaicDesign design = DesignFiles.readDesign(selectFile(Set.of("json"), "Original native design"));
        if (console.readYesNo("Import edited SVG against this design?", false)) {
            design = DesignFiles.readEditedSvg(selectFile(Set.of("svg"), "Edited SVG"), design);
        }
        if (design.geometry() instanceof TileGrid) out.println(TILE_REFINEMENT_NOTICE);
        while (true) {
            int action = console.chooseOption("Edit operation", List.of("Save and render",
                    "Resample original source", "Refine geometry",
                    "Assign palette", "Merge same-material pieces", "Set or clear manual color"));
            if (action == 0) break;
            switch (action) {
                case 1 -> {
                    design = ImageSampling.resampleDesign(readSourceImage(), design);
                }
                case 2 -> design = refine(readSourceImage(), design);
                case 3 -> assignMaterials(design);
                case 4 -> design = SameMaterialMerger.merge(readSourceImage(), design, console.readInteger(
                        "Minimum retained pieces", 1, 1, design.geometry().pieceCount()));
                case 5 -> {
                    int id = console.readInteger("Stable piece ID", 1, 1, Integer.MAX_VALUE);
                    var previous = design.getAssignment(id);
                    if (console.readYesNo("Clear override?", false)) design.setAssignment(id,
                            previous.withoutOverride());
                    else design.setAssignment(id, previous.withManualColor(readArgb("Manual ARGB", "#FFFFFFFF")));
                }
                default -> throw new AssertionError(action);
            }
        }
        saveDesign(stage, design, true);
    }

    /** Prompts for a shared still-refinement operation, including explicit palette rematching.
     * @param source original source
     * @param design input design
     * @return new refined design
     * @throws IOException if catalog reading fails
     */
    private MosaicDesign refine(BufferedImage source, MosaicDesign design) throws IOException {
        var styles = RefinementOptions.Style.values();
        var style = styles[console.chooseOption("Boundary style", Arrays.stream(styles).map(Enum::name).toList())];
        boolean countChanges = console.readYesNo("Allow piece-count changes?", false);
        var options = new RefinementOptions(style, countChanges, countChanges ? console.readInteger("Target pieces",
                design.geometry().pieceCount(), 1, Integer.MAX_VALUE) : 0);
        String rematchingPrompt = design.geometry() instanceof TileGrid
                ? "Authorize fixed-catalog rematching during refinement (retains the tile grid)?"
                : "Authorize fixed-catalog rematching during refinement?";
        if (console.readYesNo(rematchingPrompt, false)) return GeometryRefiner.refine(source, design, options, readMaterialCatalog());
        return GeometryRefiner.refine(source, design, options);
    }

    /** Reads a catalog, requiring an explicit stable namespace rather than guessing identity from color.
     * @return chosen catalog
     * @throws IOException if catalog reading fails
     * @see <a href="../../../../README.md#mainreadmaterialcatalog">Developer tutorial: Main.readMaterialCatalog</a>
     */
    private MaterialCatalog readMaterialCatalog() throws IOException {
        Path path = selectFile(Set.of("csv"), "Material catalog");
        String namespace = console.readText("Catalog namespace (identify exact data version)",
                path.getFileName().toString());
        return DesignFiles.readCatalog(path, namespace, console.readYesNo("Historical semicolon catalog?", false));
    }

    /** Applies generated or restricted material assignment explicitly, leaving manual overrides intact.
     * @param design design to assign
     * @throws IOException if catalog reading fails
     * @see <a href="../../../../README.md#mainassignmaterials">Developer tutorial: Main.assignMaterials</a>
     */
    private void assignMaterials(MosaicDesign design) throws IOException {
        boolean generated = console.readYesNo("Generate a virtual palette instead of reading a catalog?", true);
        MaterialCatalog palette;
        if (generated) {
            String namespace = console.readText("Virtual palette namespace (unique to this palette)",
                    "virtual-palette-v1");
            palette = PaletteGenerator.generatePalette(design, namespace, console.readInteger(
                    "Maximum palette colors", 12, 1, Integer.MAX_VALUE));
        } else {
            palette = readMaterialCatalog();
            if (console.readYesNo("Limit catalog palette size?", false)) palette = PaletteGenerator.selectPalette(
                    design, palette,
                    console.readInteger("Maximum palette colors", Math.min(12, Math.max(1,
                            palette.materials().size())), 1, Integer.MAX_VALUE));
        }
        out.println("Assignment: " + MaterialToPieceAssigner.assignMaterials(design, palette));
    }

    /** Compares the four generators and distinct consolidated refinement variants at a shared target.
     * Each refinement starts from its own unrefined base design at a fixed piece count.
     * @param stage private job directory
     * @throws IOException if input or output fails
     * @see <a href="../../../../README.md#maincomparegenerators">Developer tutorial: Main.compareGenerators</a>
     */
    private void compareGenerators(Path stage) throws IOException {
        BufferedImage source = readSourceImage();
        int count = console.readInteger("Requested pieces (approximate for tiles)", DEFAULT_PIECES, 2,
                Integer.MAX_VALUE);
        int cap = console.readInteger("Analysis maximum side (0 = no cap)", 0, 0, Integer.MAX_VALUE);
        var analysis = new AnalysisOptions(cap, AnalysisOptions.fullResolution().tableBudgetBytes());
        // For square tiles, K ≈ rows² × aspect ratio. Report actual counts after integer edge handling.
        int rows = Math.max(1, (int) Math.round(Math.sqrt((double) count * source.getHeight() / source.getWidth())));
        var designs = new LinkedHashMap<String, MosaicDesign>();
        designs.put("Tile Generator", TileGenerator.generate(source, new TileParameters(rows, TileParameters.EdgePolicy.PARTIAL)));
        designs.put("Rectangle Generator", RectangleGenerator.generate(source, new RectangleParameters(count, 1), analysis));
        MosaicDesign triangles = TriangulationGenerator.generate(source, new TriangulationParameters(count), analysis);
        designs.put("Triangulation Generator", triangles);
        designs.put("Triangulation Generator + Curved refinement",
                GeometryRefiner.refine(source, triangles, new RefinementOptions(RefinementOptions.Style.CURVED)));
        MosaicDesign irregular = IrregularGenerator.generate(source, new IrregularParameters(count), analysis);
        designs.put("Irregular Generator", irregular);
        // Each style starts from the same base, rather than inheriting edits from the preceding style.
        for (var style : RefinementOptions.Style.values()) {
            String name = style.name().toLowerCase(Locale.ROOT);
            String label = "Irregular Generator + " + Character.toUpperCase(name.charAt(0)) + name.substring(1) + " refinement";
            out.println("Comparing " + label);
            designs.put(label, GeometryRefiner.refine(source, irregular, new RefinementOptions(style)));
        }
        DesignFiles.exportComparison(stage.resolve("comparison"), source, designs, COMPARISON_COLUMNS,
                COMPARISON_WIDTH, COMPARISON_HEIGHT, DEFAULT_RASTER_PIXELS);
    }

    /** Creates actual-size fabrication and optional stock/assembly outputs from a saved design.
     * @param stage private job directory
     * @throws IOException if input or output fails
     * @see <a href="../../../../README.md#maingeneratefabricationoutputs">Developer tutorial: Main.generateFabricationOutputs</a>
     */
    private void generateFabricationOutputs(Path stage) throws IOException {
        MosaicDesign design = DesignFiles.readDesign(selectFile(Set.of("json"), "Native design"));
        if (console.readYesNo("Assign materials first?", false)) assignMaterials(design);
        FabricationGeometry physical = exportFabrication(stage, design);
        if (console.readYesNo("Export used-material palette (CSV)?", false)) exportPalette(stage, physical);
        saveDesign(stage, design, false);
    }

    /** Reads an explicit physical width shared by palette and fabrication workflows.
     * @return positive finished width in millimeters
     */
    private double readFinishedWidth() {
        return console.readDecimal("Finished width (mm)", DEFAULT_FINISHED_WIDTH_MM,
                Double.MIN_NORMAL, Double.MAX_VALUE);
    }

    /** Exports the assigned-material usage of a prepared physical snapshot.
     * @param stage owned job directory
     * @param physical included physical pieces at the selected scale
     * @throws IOException if writing or staging fails
     */
    private void exportPalette(Path stage, FabricationGeometry physical) throws IOException {
        if (physical.pieces().values().stream().anyMatch(piece -> piece.material() == null)) {
            out.println("Unassigned pieces are listed separately with blank material IDs and colors.");
        }
        DesignFiles.exportPalette(stage.resolve("palette"), physical);
    }

    /** Collects physical controls and exports fabrication through the shared application API.
     * @param stage owned job directory
     * @param design current native design with its final assignments
     * @return same prepared physical snapshot for optional palette export
     * @throws IOException if writing or staging fails
     */
    private FabricationGeometry exportFabrication(Path stage, MosaicDesign design) throws IOException {
        double width = readFinishedWidth();
        double grout = 0;
        if (design.geometry() instanceof TileGrid) {
            grout = console.readDecimal("Interior grout gap (mm)", 0, 0, Double.MAX_VALUE);
        } else {
            out.println("Explicit pieces support nominal cutting only (zero grout).");
        }
        Set<Integer> omitted = new TreeSet<>();
        String ids = console.readText("Omitted piece IDs (comma separated, blank = none)", "");
        if (!ids.isEmpty()) for (String id : ids.split(",")) omitted.add(Integer.parseInt(id.strip()));
        var physical = FabricationGeometry.prepare(design, width, grout, omitted);
        var constraints = new FabricationValidator.Constraints(console.readDecimal(
                "Mandatory minimum area (mm², 0 = disabled)", 0, 0, Double.MAX_VALUE),
                console.readDecimal("Mandatory minimum width (mm, rectangles only, 0 = disabled)", 0, 0,
                        Double.MAX_VALUE));
        FabricationValidator.Stock stock = null;
        if (console.readYesNo("Arrange material stock sheets?", false)) stock = new FabricationValidator.Stock(
                console.readDecimal("Stock width (mm)", 300, Double.MIN_NORMAL, Double.MAX_VALUE),
                console.readDecimal("Stock height (mm)", 200, Double.MIN_NORMAL, Double.MAX_VALUE),
                console.readDecimal("Stock clearance (mm)", 0, 0, Double.MAX_VALUE), console.readYesNo(
                        "Allow 90 degree rotation?", true));
        double margin = console.readDecimal("Printing margin (mm)", 6, 0, Double.MAX_VALUE);
        boolean individual = console.readYesNo("Individual cutting templates?", true);
        int rows = 0, columns = 0;
        if (design.geometry() instanceof TileGrid && console.readYesNo("Tile assembly blueprints?", true)) {
            rows = console.readInteger("Block rows", 4, 1, Integer.MAX_VALUE);
            columns = console.readInteger("Block columns", 4, 1, Integer.MAX_VALUE);
        }
        DesignFiles.exportFabrication(stage.resolve("fabrication"), physical, constraints, stock, margin, individual, rows, columns);
        return physical;
    }

    /** Reads a full eight-digit ARGB value; no implicit change of alpha.
     * @param prompt label
     * @param fallback default hexadecimal value
     * @return packed ARGB
     */
    private int readArgb(String prompt, String fallback) {
        while (true) {
            String value = console.readText(prompt, fallback);
            if (value.matches("#[0-9a-fA-F]{8}")) return (int) Long.parseLong(value.substring(1), 16);
            out.println("Enter #AARRGGBB");
        }
    }

    /** Guides the same file-oriented native video API used by programmatic callers.
     * @param stage private job directory
     * @throws IOException if media or export fails
     * @see <a href="../../../../README.md#mainprocessvideo">Developer tutorial: Main.processVideo</a>
     */
    private void processVideo(Path stage) throws IOException {
        Path source = selectFile(VIDEOS, "Source video");
        boolean advanced = console.readYesNo("Advanced controls?", false);
        var modes = List.of(VideoOptions.Mode.RETAINED, VideoOptions.Mode.ADAPTIVE, VideoOptions.Mode.INDEPENDENT);
        var mode = modes.get(console.chooseOption("Geometry mode", modes.stream().map(Enum::name).toList()));
        var generator = chooseGenerator(advanced, mode == VideoOptions.Mode.ADAPTIVE);
        int width = console.readInteger("Output width (pixels)", DEFAULT_PREVIEW_WIDTH, 1, Integer.MAX_VALUE);
        int attempts = mode == VideoOptions.Mode.ADAPTIVE
                ? console.readInteger("Maximum local seam attempts per source frame", 1, 1, Integer.MAX_VALUE) : 0;
        double gain = attempts == 0 ? 0 : console.readDecimal("Minimum relative gain (0 = any strict improvement)",
                0, 0, 1);
        double smoothing = mode == VideoOptions.Mode.INDEPENDENT || !advanced ? 0
                : console.readDecimal("Color time constant (seconds, 0 = off)", 0, 0, Double.MAX_VALUE);
        double regeneration = mode == VideoOptions.Mode.INDEPENDENT || !advanced ? 0
                : console.readDecimal("Full regeneration interval (seconds, 0 = off)", 0, 0, Double.MAX_VALUE);
        MaterialCatalog palette = advanced && console.readYesNo("Use an explicit fixed material catalog?", false)
                ? readMaterialCatalog() : null;
        double hysteresis = palette == null || mode == VideoOptions.Mode.INDEPENDENT ? 0
                : console.readDecimal("Material-switch squared Oklab margin (0 = off)", 0, 0, Double.MAX_VALUE);
        long pixels = advanced ? console.readInteger("Maximum frame pixels (millions)", 9, 1,
                Integer.MAX_VALUE) * 1_000_000L : DEFAULT_RASTER_PIXELS;
        boolean exchange = advanced && mode == VideoOptions.Mode.ADAPTIVE && console.readYesNo(
                "Allow beneficial fixed-count split/merge exchanges?", false);
        double persistence = advanced && mode == VideoOptions.Mode.ADAPTIVE
                ? console.readDecimal("Geometry evidence duration (seconds, 0 = off)", 0, 0, Double.MAX_VALUE) : 0;
        double cooldown = advanced && mode == VideoOptions.Mode.ADAPTIVE
                ? console.readDecimal("Geometry edit cooldown (seconds, 0 = off)", 0, 0, Double.MAX_VALUE) : 0;
        var options = new VideoOptions(mode, new RenderingOptions(width), attempts, gain, smoothing, palette, hysteresis,
                regeneration, pixels, exchange, persistence, cooldown);
        SceneRegeneration scenes = advanced && mode != VideoOptions.Mode.INDEPENDENT ? chooseScenePolicy()
                : SceneRegeneration.continuous();
        var formats = VideoEncodingOptions.Format.values();
        var format = formats[console.chooseOption("Output format", List.of("Lossless MKV (alpha/PCM)",
                "MP4 (H.264/AAC)"))];
        int numerator = console.readInteger("Output frame rate numerator", DEFAULT_VIDEO_RATE, 1, Integer.MAX_VALUE);
        int denominator = advanced ? console.readInteger("Output frame rate denominator", 1, 1, Integer.MAX_VALUE)
                : 1;
        boolean audio = console.readYesNo("Preserve source audio?", true);
        Integer background = format == VideoEncodingOptions.Format.MP4 ? readArgb("Opaque background ARGB", "#FF000000") : null;
        int frames = console.readInteger("Maximum source/output frames", DEFAULT_VIDEO_FRAME_LIMIT, 1,
                Integer.MAX_VALUE - 1);
        long bytes = console.readInteger("Staged encoded output budget (GiB)", DEFAULT_ENCODED_BUDGET_GIB, 1,
                Integer.MAX_VALUE) * GIB;
        // Work cap covers at most three complete capped raster visits per permitted frame count.
        long work = Math.multiplyExact(Math.multiplyExact(pixels, frames), 3);
        int diagnostics = advanced ? console.readInteger("Maximum captured diagnostics (MiB)",
                DEFAULT_DIAGNOSTICS_MIB, 1, 2047) * (int) MIB : DEFAULT_DIAGNOSTICS_MIB * (int) MIB;
        long timeout = console.readInteger("Pipeline deadline (seconds, increase for long/high-resolution exports)",
                DEFAULT_PIPELINE_DEADLINE_SECONDS, 1, FFmpegProcess.MAX_COMMAND_TIMEOUT_SECONDS);
        var encoding = new VideoEncodingOptions(format, numerator, denominator, audio, background, false,
                frames, work, bytes, diagnostics, timeout);
        var estimate = MosaicApplication.estimateVideo(source, width, pixels, encoding);
        out.printf(Locale.ROOT, "Source %d frames; output %d frames; estimated source and render frame-buffer payload %.2f GiB assuming full source aspect ratio (not peak heap/RSS or disk storage; excludes additional Java/native buffers and encoded file).%n",
                estimate.sourceFrames(), estimate.outputFrames(), (double) estimate.combinedFrameBufferBytes() / GIB);
        if (!console.readYesNo("Proceed with export?", true)) throw new IllegalStateException(
                "Video export canceled");
        Path target = stage.resolve(format == VideoEncodingOptions.Format.MKV ? "mosaic.mkv" : "mosaic.mp4");
        var result = MosaicApplication.processVideo(source, target, new VideoMosaicProcessor(generator, options), encoding, scenes);
        out.println(result);
        Files.writeString(stage.resolve("video-report.txt"), result.toString());
    }
    /** Selects an explicit scene policy. No automatic sensitivity is silently chosen.
     * @return caller-selected policy
     * @see <a href="../../../../README.md#mainchoosescenepolicy">Developer tutorial: Main.chooseScenePolicy</a>
     */
    private SceneRegeneration chooseScenePolicy() {
        int choice = console.chooseOption("Scene regeneration", List.of("Continuous (no scene resets)",
                "Explicit source frame indices", "FFmpeg automatic"));
        if (choice == 0) return SceneRegeneration.continuous();
        if (choice == 1) {
            String indices = console.readText("Increasing zero-based source frame indices, comma separated", "");
            List<Integer> frames = indices.isBlank() ? List.of() : Arrays.stream(indices.split(","))
                    .map(String::strip).map(Integer::parseInt).toList();
            return new SceneRegeneration(SceneRegeneration.Mode.EXPLICIT, frames, null);
        }
        out.println("Automatic detection may flag flashes or abrupt lighting changes.");
        String threshold = console.readText("FFmpeg scdet threshold (required, greater than 0 and at most 100 percent)", "");
        return new SceneRegeneration(SceneRegeneration.Mode.AUTOMATIC, List.of(), Double.parseDouble(threshold));
    }

}
