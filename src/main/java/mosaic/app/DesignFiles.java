package mosaic.app;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import mosaic.color.ARGB;
import mosaic.fabrication.*;
import mosaic.material.*;
import mosaic.model.MosaicDesign;
import mosaic.render.*;
import mosaic.serialization.*;

/** Explicit-path still-image and design file operations. Computational work remains in the core.
 * Bundles are staged in a private sibling directory; an existing destination is never replaced.
 */
public final class DesignFiles {
    /** Utility class. */
    private DesignFiles() {}

    /** Reads a single image after checking its declared raster dimensions.
     * @param path local image file
     * @param maxPixels positive raster allocation limit
     * @return decoded source image
     * @throws IOException for an unreadable, unsupported or excessive raster
     * @see <a href="../../../../README.md#designfilesreadimage">Developer tutorial: DesignFiles.readImage</a>
     */
    public static BufferedImage readImage(Path path, long maxPixels) throws IOException {
        if (maxPixels < 1) throw new IllegalArgumentException("Positive raster budget required");
        if (!Files.isRegularFile(path)) throw new IOException("Not a regular image file: " + path);
        try (var input = ImageIO.createImageInputStream(path.toFile())) {
            if (input == null) throw new IOException("Cannot open image: " + path);
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Unsupported image: " + path);
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > maxPixels) {
                    throw new IOException("Image exceeds raster pixel budget: " + maxPixels);
                }
                return reader.read(0);
            } finally { reader.dispose(); }
        }
    }

    /** Loads native editable design data through the validated codec.
     * @param path JSON file
     * @return restored editable design
     * @throws IOException if reading fails
     */
    public static MosaicDesign readDesign(Path path) throws IOException {
        return MosaicJsonCodec.decodeDesign(Files.readString(path));
    }

    /** Reads a canonical or historical catalog using an explicit namespace.
     * @param path CSV source file
     * @param namespace stable material namespace
     * @param historical use the legacy semicolon schema
     * @return validated immutable catalog
     * @throws IOException if reading fails
     */
    public static MaterialCatalog readCatalog(Path path, String namespace, boolean historical) throws IOException {
        String text = Files.readString(path);
        return historical ? MaterialCsvCodec.decodeHistorical(namespace, text) : MaterialCsvCodec.decode(namespace, text);
    }

    /** Imports an edited SVG against its original authoritative design.
     * @param path edited SVG file
     * @param original original native design
     * @return validated editable result
     * @throws IOException if reading fails
     */
    public static MosaicDesign readEditedSvg(Path path, MosaicDesign original) throws IOException {
        return MosaicSvgCodec.decodeDesign(Files.readString(path), original);
    }

    /** Writes native JSON, editable SVG and a PNG preview into a new directory as one staged bundle.
     * @param destination new directory with an existing parent
     * @param design validated design
     * @param rendering preview options
     * @throws IOException if preparation or publication fails
     * @see <a href="../../../../README.md#designfilespublishbundle">Developer tutorial: staged bundles</a>
     */
    public static void exportDesign(Path destination, MosaicDesign design, RenderingOptions rendering) throws IOException {
        publishBundle(destination, stage -> writeDesign(stage, design, rendering));
    }

    /** Writes a labeled source/design comparison and a native editable bundle for each design.
     * Map iteration order determines panel and bundle order. Labels are restricted to portable
     * ASCII directory names; the application never resolves a caller label as an arbitrary path.
     * @param destination new directory with existing parent
     * @param source caller-owned original raster
     * @param designs ordered map of display labels to validated designs; letters, digits, underscores,
     *                hyphens, spaces and plus signs are supported (normalized directory names must be unique)
     * @param columns requested grid columns
     * @param panelWidth maximum thumbnail width
     * @param panelHeight maximum thumbnail height
     * @param maxPixels comparison raster budget
     * @throws IOException if rendering, writing or publication fails
     * @throws IllegalArgumentException for invalid or conflicting labels or dimensions
     * @see <a href="../../../../README.md#designfilesexportcomparison">Developer tutorial: comparison bundles</a>
     */
    public static void exportComparison(Path destination, BufferedImage source, Map<String, MosaicDesign> designs,
            int columns, int panelWidth, int panelHeight, long maxPixels) throws IOException {
        if (designs.isEmpty() || panelWidth < 1 || panelHeight < 1 || columns < 1 || maxPixels < 1) {
            throw new IllegalArgumentException("Invalid comparison settings");
        }
        var names = new HashMap<String, String>();
        var directories = new HashSet<String>();
        for (String label : designs.keySet()) {
            // Display labels may contain spaces and '+'. Directories use only safe ASCII components.
            if (!label.matches("[A-Za-z0-9][A-Za-z0-9_+ -]*")) {
                throw new IllegalArgumentException("Invalid comparison label: " + label);
            }
            String directory = "design-" + label.toLowerCase(Locale.ROOT).replace("+", "plus").replace(' ', '-');
            if (!directories.add(directory)) {
                throw new IllegalArgumentException("Conflicting comparison label: " + label);
            }
            names.put(label, directory);
        }
        publishBundle(destination, stage -> {
            var panels = new ArrayList<ComparisonGrid.Panel>();
            panels.add(new ComparisonGrid.Panel("Original", source));
            for (var entry : designs.entrySet()) {
                MosaicDesign design = entry.getValue();
                var domain = design.geometry().domain();
                int width = Math.min(panelWidth, Math.max(1, (int) Math.floor((double) panelHeight * domain.width() / domain.height())));
                long height = Math.max(1, Math.round((double) width * domain.height() / domain.width()));
                if (height > maxPixels / width) throw new IllegalArgumentException("Comparison preview exceeds raster budget");
                // Prefix prevents reserved device names on Windows and separates labels from control files.
                Path folder = Files.createDirectory(stage.resolve(names.get(entry.getKey())));
                BufferedImage preview = writeDesign(folder, design, new RenderingOptions(width));
                panels.add(new ComparisonGrid.Panel(entry.getKey() + " (" + design.geometry().pieceCount() + ")", preview));
            }
            writePng(stage.resolve("comparison.png"), ComparisonGrid.compose(panels, columns, panelWidth, panelHeight, maxPixels));
        });
    }

    /** Writes the three standard design outputs once and returns the preview for composition.
     * @param stage owned directory
     * @param design validated design
     * @param rendering preview settings
     * @return rendered preview
     * @throws IOException for writing failure
     * @see <a href="../../../../README.md#designfileswritedesign">Developer tutorial: DesignFiles.writeDesign</a>
     */
    private static BufferedImage writeDesign(Path stage, MosaicDesign design, RenderingOptions rendering) throws IOException {
        Files.writeString(stage.resolve("design.json"), MosaicJsonCodec.encodeDesign(design));
        Files.writeString(stage.resolve("editable.svg"), MosaicSvgCodec.encodeDesign(design));
        BufferedImage preview = MosaicRenderer.render(design, rendering);
        writePng(stage.resolve("preview.png"), preview);
        return preview;
    }

    /** Writes a new PNG file without replacing an existing file.
     * @param path selected new PNG path with existing parent
     * @param image source raster
     * @throws IOException if encoding or writing fails
     */
    public static void writePng(Path path, BufferedImage image) throws IOException {
        Path target = OutputWorkspace.resolveDestination(path);
        Path stage = Files.createTempFile(target.getParent(), ".mosaic-png-", ".tmp");
        try {
            if (!ImageIO.write(image, "png", stage.toFile())) throw new IOException("PNG encoder unavailable");
            Files.move(stage, target);
        } catch (IOException | RuntimeException | Error failure) {
            try { Files.deleteIfExists(stage); }
            catch (IOException | RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    /** Exports the actual material usage of one physical snapshot to a new palette directory.
     * Unassigned pieces form a separate diagnostic row with blank material identity and color.
     * Rows include product identity, RGB and exact ARGB hex, count, total nominal and net cutting
     * areas in square millimeters and piece IDs. Omitted pieces and unused catalog colors never
     * enter the report. This is a usage CSV, not a catalog import or manufacturing certificate.
     * @param destination new directory with an existing parent
     * @param geometry prepared physical snapshot, including actual assigned materials
     * @throws IOException if writing or publication fails
     * @see <a href="../../../../README.md#designfilesexportpalette">Developer guide: used-material palette</a>
     */
    public static void exportPalette(Path destination, FabricationGeometry geometry) throws IOException {
        publishBundle(destination, stage -> {
            StringBuilder csv = new StringBuilder(
                    "catalog,material,display_name,product_code,rgb_hex,argb_hex,count,nominal_mm2,net_cut_mm2,piece_ids\n");
            for (var entry : MaterialInventoryGenerator.generateInventory(geometry)) {
                MosaicMaterial material = entry.material();
                appendRow(csv, material == null ? "" : material.catalogId(), material == null ? "" : material.id(),
                        material == null ? "Unassigned" : material.displayName(),
                        material == null || material.productCode() == null ? "" : material.productCode(),
                        material == null ? "" : String.format(Locale.ROOT, "#%06X", ARGB.rgb(material.argb())),
                        material == null ? "" : String.format(Locale.ROOT, "#%08X", material.argb()),
                        entry.pieceCount(), entry.nominalAreaMm2(), entry.netCutAreaMm2(), entry.pieceIds());
            }
            Files.writeString(stage.resolve("palette.csv"), csv);
        });
    }

    /** Writes a complete physical bundle from one validated shared snapshot. No cutting output is
     * published when mandatory validation fails. Stock and tile blocks may be omitted independently.
     * @param destination new directory with an existing parent
     * @param geometry physical snapshot
     * @param constraints caller-selected mandatory constraints
     * @param stock optional stock specification, null for no stock arrangement
     * @param marginMm printing margin, not grout or kerf
     * @param individual whether to include individual cutting templates
     * @param blockRows positive tile block height or zero to omit assembly
     * @param blockColumns positive tile block width or zero to omit assembly
     * @throws IOException if writing or publication fails
     * @throws IllegalArgumentException if validation or blueprint settings fail
     * @see <a href="../../../../README.md#designfilesexportfabrication">Developer tutorial: consistent physical export</a>
     */
    public static void exportFabrication(Path destination, FabricationGeometry geometry,
            FabricationValidator.Constraints constraints, FabricationValidator.Stock stock,
            double marginMm, boolean individual, int blockRows, int blockColumns) throws IOException {
        var issues = FabricationValidator.validate(geometry, constraints, stock);
        if (!issues.isEmpty()) throw new IllegalArgumentException("Fabrication blocked: " + issues);
        if (blockRows < 0 || blockColumns < 0 || (blockRows == 0) != (blockColumns == 0)) {
            throw new IllegalArgumentException("Both block dimensions must be positive or both zero");
        }
        publishBundle(destination, stage -> {
            Files.writeString(stage.resolve("layout.svg"), CuttingTemplateGenerator.generateLayout(geometry, constraints, marginMm));
            StringBuilder inventory = new StringBuilder("block,catalog,material,display_name,count,nominal_mm2,net_cut_mm2,piece_ids\n");
            appendInventory(inventory, "TOTAL", MaterialInventoryGenerator.generateInventory(geometry));
            if (individual) {
                Path folder = Files.createDirectory(stage.resolve("individual"));
                for (var entry : CuttingTemplateGenerator.generateIndividualTemplates(geometry, constraints, marginMm).entrySet()) {
                    Files.writeString(folder.resolve("piece-" + entry.getKey() + ".svg"), entry.getValue());
                }
            }
            if (stock != null) writeStock(stage, CuttingTemplateGenerator.generateStockSheets(geometry, constraints, stock, marginMm));
            if (blockRows != 0) {
                var blueprint = TileBlueprintGenerator.generateBlueprint(geometry, blockRows, blockColumns, marginMm);
                Path folder = Files.createDirectory(stage.resolve("assembly"));
                Files.writeString(folder.resolve("placement-map.svg"), blueprint.placementMapSvg());
                StringBuilder legend = new StringBuilder("number,catalog,material,display_name\n");
                blueprint.legend().forEach((number, material) -> appendRow(legend, number, material.catalogId(), material.id(), material.displayName()));
                Files.writeString(folder.resolve("legend.csv"), legend);
                for (var block : blueprint.blocks()) {
                    Files.writeString(folder.resolve("block-" + block.number() + ".svg"), block.svg());
                    appendInventory(inventory, Integer.toString(block.number()), block.inventory());
                }
            }
            Files.writeString(stage.resolve("inventory.csv"), inventory);
            Files.writeString(stage.resolve("omitted-piece-ids.txt"), new TreeSet<>(geometry.omittedPieceIds()).toString());
        });
    }

    /** Writes stock sheets and accounting from the actual arranged rectangles.
     * @param stage owned bundle directory
     * @param sheets validated layouts
     * @throws IOException for file failures
     */
    private static void writeStock(Path stage, List<CuttingTemplateGenerator.StockSheet> sheets) throws IOException {
        Path folder = Files.createDirectory(stage.resolve("stock"));
        StringBuilder totals = new StringBuilder("sheet,catalog,material,count,net_mm2,reserved_rectangle_mm2,purchased_mm2,unused_mm2\n");
        StringBuilder placements = new StringBuilder("sheet,piece,x_mm,y_mm,width_mm,height_mm,rotated\n");
        for (var sheet : sheets) {
            Files.writeString(folder.resolve("sheet-" + sheet.number() + ".svg"), sheet.svg());
            appendRow(totals, sheet.number(), sheet.material().catalogId(), sheet.material().id(), sheet.placements().size(),
                    sheet.netPieceAreaMm2(), sheet.occupiedRectangleAreaMm2(), sheet.purchasedAreaMm2(), sheet.unusedStockAreaMm2());
            for (var p : sheet.placements()) appendRow(placements, sheet.number(), p.pieceId(), p.xMm(), p.yMm(), p.widthMm(), p.heightMm(), p.rotated());
        }
        Files.writeString(folder.resolve("stock-inventory.csv"), totals);
        Files.writeString(folder.resolve("placement-index.csv"), placements);
    }

    /** Appends inventory data without conflating unresolved assignments with a material ID.
     * @param text CSV output
     * @param block block identity or total
     * @param entries physical inventory
     */
    private static void appendInventory(StringBuilder text, String block, List<MaterialInventoryGenerator.Entry> entries) {
        for (var entry : entries) {
            var material = entry.material();
            appendRow(text, block, material == null ? "" : material.catalogId(), material == null ? "" : material.id(),
                    material == null ? "" : material.displayName(), entry.pieceCount(), entry.nominalAreaMm2(), entry.netCutAreaMm2(), entry.pieceIds());
        }
    }

    /** Escapes CSV fields with doubled quotes (RFC 4180 section 2, field quoting); LF is the
     * chosen record delimiter, as in the existing MaterialCsvCodec.
     * @param text destination
     * @param values non-null field values
     */
    private static void appendRow(StringBuilder text, Object... values) {
        StringJoiner row = new StringJoiner(",");
        for (Object value : values) row.add('"' + value.toString().replace("\"", "\"\"") + '"');
        text.append(row).append('\n');
    }

    /** A private bundle-writing callback; the directory is owned by this invocation. */
    @FunctionalInterface
    private interface BundleWriter {
        /** Writes to the owned staging folder.
         * @param stage private directory
         * @throws IOException for write failures
         */
        void write(Path stage) throws IOException;
    }

    /** Stages outputs beside their destination, then publishes without replacement. No caller
     * directory is deleted; cleanup only traverses the privately created staging directory.
     * @param destination new directory path
     * @param writer operation producing the bundle
     * @throws IOException if writing or publication fails
     * @see <a href="../../../../README.md#designfilespublishbundle">Developer tutorial: DesignFiles.publishBundle</a>
     */
    private static void publishBundle(Path destination, BundleWriter writer) throws IOException {
        Path target = OutputWorkspace.resolveDestination(destination);
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Bundle destination already exists: " + target);
        Path stage = Files.createTempDirectory(target.getParent(), ".mosaic-bundle-");
        try {
            writer.write(stage);
            Files.move(stage, target);
        } catch (IOException | RuntimeException | Error failure) {
            try {
                if (Files.exists(stage, LinkOption.NOFOLLOW_LINKS)) OutputWorkspace.deleteOwnedTree(stage);
            } catch (IOException | RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }
}
