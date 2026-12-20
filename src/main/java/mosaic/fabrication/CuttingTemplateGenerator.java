package mosaic.fabrication;

import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.util.*;
import mosaic.material.MosaicMaterial;
import mosaic.fabrication.FabricationValidator.Constraints;
import mosaic.fabrication.FabricationValidator.Stock;

/** Produces actual-size SVG cutting outlines and conservative, deterministic material-grouped
 * shelf layouts. Historical GroupedCutSheets and CutTemplateExporter motivate the workflow;
 * no nesting optimization, kerf compensation or filesystem operations are performed.
 */
public final class CuttingTemplateGenerator {
    /** One bounding-rectangle placement in physical stock coordinates.
     * @param pieceId stable design identity
     * @param xMm left coordinate of placed bounds
     * @param yMm top coordinate of placed bounds
     * @param widthMm placed bounding width
     * @param heightMm placed bounding height
     * @param rotated true for a clockwise quarter-turn in image coordinates
     */
    public record Placement(int pieceId, double xMm, double yMm, double widthMm, double heightMm, boolean rotated) {
        /** Returns the conservative placed rectangle.
         * @return detached bounds in stock coordinates
         */
        public Rectangle2D bounds() { return new Rectangle2D.Double(xMm, yMm, widthMm, heightMm); }
    }
    /** One completed stock sheet and its physical accounting.
     * @param number one-based global sheet index
     * @param material exact namespaced material definition
     * @param stock stock dimensions and clearance policy
     * @param placements immutable placement list
     * @param netPieceAreaMm2 sum of actual cutting areas
     * @param occupiedRectangleAreaMm2 sum of placed bounding rectangles, excluding clearance
     * @param svg actual-size stock page including distinct guides and cutting paths
     */
    public record StockSheet(int number, MosaicMaterial material, Stock stock, List<Placement> placements,
                             double netPieceAreaMm2, double occupiedRectangleAreaMm2, String svg) {
        /** Copies placement list to prevent mutation of a completed layout. */
        public StockSheet { placements = List.copyOf(placements); }
        /** Returns the full stock area to purchase for this sheet in square millimeters.
         * @return full stock area to purchase for this sheet in square millimeters
         */
        public double purchasedAreaMm2() { return stock.widthMm() * stock.heightMm(); }
        /** Returns the stock area not covered by actual cut shapes, including clearance and offcuts.
         * @return stock area not covered by actual cut shapes, including clearance and offcuts
         */
        public double unusedStockAreaMm2() { return purchasedAreaMm2() - netPieceAreaMm2; }
        /** Returns the stock area outside the conservative bounding rectangles, including clearance.
         * @return stock area outside the conservative bounding rectangles, including clearance
         */
        public double unoccupiedRectangleAreaMm2() { return purchasedAreaMm2() - occupiedRectangleAreaMm2; }
    }
    /** Utility class. */
    private CuttingTemplateGenerator() {}

    /** Exports the physical full layout, rejecting any invalid cutting geometry or mandatory constraint.
     * @param geometry shared physical snapshot
     * @param constraints caller-defined physical limits
     * @param printingMarginMm paper margin outside the design extent
     * @return SVG with millimeter dimensions, cutting paths and separate annotations
     * @throws IllegalArgumentException if validation fails or printing dimensions are invalid
     */
    public static String generateLayout(FabricationGeometry geometry, Constraints constraints, double printingMarginMm) {
        FabricationSvg.validateMargin(printingMarginMm);
        requireValid(geometry, constraints, null);
        var labels = geometry.pieces().values().stream().map(piece -> FabricationSvg.planPieceLabel(piece, null)).toList();
        StringBuilder svg = FabricationSvg.openCutPage(geometry.widthMm(), geometry.heightMm(), printingMarginMm, labels);
        svg.append("<g id=\"cutting-paths\">\n");
        for (var piece : geometry.pieces().values()) FabricationSvg.appendCut(svg, piece, null);
        svg.append("</g>\n<g id=\"piece-labels\">\n");
        FabricationSvg.appendPieceLabels(svg, geometry.widthMm(), labels);
        return svg.append("</g>\n</svg>\n").toString();
    }

    /** Exports optional individual piece templates, all using the same physical snapshot.
     * @param geometry shared physical snapshot
     * @param constraints caller-defined physical limits
     * @param printingMarginMm paper margin outside each piece bounding rectangle
     * @return immutable piece-ID-indexed SVG documents
     * @see <a href="../../../../README.md#cuttingtemplategeneratorgenerateindividualtemplates">Developer tutorial: individual template translation</a>
     * @throws IllegalArgumentException if validation fails or printing dimensions are invalid
     */
    public static Map<Integer, String> generateIndividualTemplates(FabricationGeometry geometry, Constraints constraints,
                                                                   double printingMarginMm) {
        FabricationSvg.validateMargin(printingMarginMm);
        requireValid(geometry, constraints, null);
        Map<Integer, String> result = new TreeMap<>();
        for (var piece : geometry.pieces().values()) {
            var bounds = piece.bounds();
            var transform = AffineTransform.getTranslateInstance(-bounds.getX(), -bounds.getY());
            var labels = List.of(FabricationSvg.planPieceLabel(piece, transform));
            StringBuilder svg = FabricationSvg.openCutPage(bounds.getWidth(), bounds.getHeight(), printingMarginMm, labels);
            svg.append("<g id=\"cutting-paths\">\n");
            FabricationSvg.appendCut(svg, piece, transform);
            svg.append("</g>\n<g id=\"piece-labels\">\n");
            FabricationSvg.appendPieceLabels(svg, bounds.getWidth(), labels);
            result.put(piece.id(), svg.append("</g>\n</svg>\n").toString());
        }
        return Collections.unmodifiableMap(result);
    }

    /** Places each material independently using decreasing maximum bounding dimension, then ID;
     * shelves fill left-to-right, top-to-bottom. The shorter feasible height is selected at a
     * placement location, with unrotated orientation winning exact ties. No overlap or nesting is intended.
     * @param geometry shared physical snapshot
     * @param constraints caller-defined physical limits
     * @param stock common physical stock specification for all material groups
     * @param printingMarginMm paper margin outside each sheet, not stock clearance
     * @return immutable stock sheets with placement index, accounting and SVGs
     * @throws IllegalArgumentException if any included piece is invalid, unresolved or cannot fit
     * @see <a href="../../../../README.md#cuttingtemplategeneratorgeneratestocksheets">Developer tutorial: deterministic shelf layout</a>
     */
    public static List<StockSheet> generateStockSheets(FabricationGeometry geometry, Constraints constraints,
                                                       Stock stock, double printingMarginMm) {
        Objects.requireNonNull(stock);
        FabricationSvg.validateMargin(printingMarginMm);
        requireValid(geometry, constraints, stock);
        Map<MosaicMaterial, List<FabricationGeometry.CutPiece>> groups = new LinkedHashMap<>();
        for (var piece : geometry.pieces().values()) groups.computeIfAbsent(piece.material(), key -> new ArrayList<>()).add(piece);
        List<StockSheet> sheets = new ArrayList<>();
        double gap = stock.clearanceMm();
        for (var entry : groups.entrySet()) {
            entry.getValue().sort(Comparator.<FabricationGeometry.CutPiece>comparingDouble(p ->
                    Math.max(p.bounds().getWidth(), p.bounds().getHeight())).reversed().thenComparingInt(FabricationGeometry.CutPiece::id));
            List<Placement> placements = new ArrayList<>();
            double x = gap, y = gap, shelfHeight = 0;
            for (var piece : entry.getValue()) {
                Placement placement = choosePlacement(piece, stock, x, y);
                if (placement == null) {
                    x = gap;
                    y += shelfHeight + gap;
                    shelfHeight = 0;
                    placement = choosePlacement(piece, stock, x, y);
                }
                if (placement == null) {
                    sheets.add(createSheet(sheets.size() + 1, entry.getKey(), stock, placements, geometry, printingMarginMm));
                    placements = new ArrayList<>();
                    x = gap;
                    y = gap;
                    placement = choosePlacement(piece, stock, x, y);
                    if (placement == null) throw new IllegalStateException("Preflight and placement disagree for piece " + piece.id());
                }
                placements.add(placement);
                x = placement.xMm() + placement.widthMm() + gap;
                shelfHeight = Math.max(shelfHeight, placement.heightMm());
            }
            if (!placements.isEmpty()) sheets.add(createSheet(sheets.size() + 1, entry.getKey(), stock, placements, geometry, printingMarginMm));
        }
        return List.copyOf(sheets);
    }

    /** Chooses the lowest-height feasible orientation at the current shelf location.
     * @param piece cut shape
     * @param stock physical stock dimensions and clearance
     * @param x candidate left coordinate
     * @param y candidate top coordinate
     * @return placement or null when neither permitted orientation fits
     * @see <a href="../../../../README.md#cuttingtemplategeneratorchooseplacement">Developer tutorial: rotation selection</a>
     */
    private static Placement choosePlacement(FabricationGeometry.CutPiece piece, Stock stock, double x, double y) {
        var bounds = piece.bounds();
        double width = bounds.getWidth(), height = bounds.getHeight();
        double availableWidth = stock.widthMm() - stock.clearanceMm() - x;
        double availableHeight = stock.heightMm() - stock.clearanceMm() - y;
        boolean normal = width <= availableWidth && height <= availableHeight;
        boolean rotated = stock.allowRotation() && height <= availableWidth && width <= availableHeight;
        if (rotated && (!normal || width < height)) return new Placement(piece.id(), x, y, height, width, true);
        return normal ? new Placement(piece.id(), x, y, width, height, false) : null;
    }

    /** Builds a physical placement transform using exact quarter-turn matrix coefficients.
     * @param piece original cut shape
     * @param placement chosen stock rectangle
     * @return affine transform positioning the actual curve bounds in the selected rectangle
     * @see <a href="../../../../README.md#cuttingtemplategeneratorplacementtransform">Developer tutorial: stock placement transform</a>
     */
    static AffineTransform placementTransform(FabricationGeometry.CutPiece piece, Placement placement) {
        var bounds = piece.bounds();
        if (placement.rotated()) return new AffineTransform(0, 1, -1, 0,
                placement.xMm() + bounds.getMaxY(), placement.yMm() - bounds.getMinX());
        return AffineTransform.getTranslateInstance(placement.xMm() - bounds.getMinX(), placement.yMm() - bounds.getMinY());
    }

    /** Serializes a completed sheet and accounts for actual and reserved area separately.
     * @param number global sheet index
     * @param material exact material group
     * @param stock stock specification
     * @param placements completed placements
     * @param geometry physical snapshot
     * @param margin printing margin
     * @return stock sheet with SVG and accounting
     * @see <a href="../../../../README.md#cuttingtemplategeneratorcreatesheet">Developer tutorial: stock area accounting</a>
     */
    private static StockSheet createSheet(int number, MosaicMaterial material, Stock stock, List<Placement> placements,
                                          FabricationGeometry geometry, double margin) {
        var labels = placements.stream().map(placement -> {
            var piece = geometry.pieces().get(placement.pieceId());
            return FabricationSvg.planPieceLabel(piece, placementTransform(piece, placement));
        }).toList();
        StringBuilder svg = FabricationSvg.openCutPage(stock.widthMm(), stock.heightMm(), margin, labels);
        svg.append("<g id=\"stock-guide\">\n");
        FabricationSvg.appendRectangle(svg, new Rectangle2D.Double(0, 0, stock.widthMm(), stock.heightMm()), "none", "#1565c0");
        svg.append("</g>\n<g id=\"cutting-paths\">\n");
        double net = 0, occupied = 0;
        for (Placement placement : placements) {
            var piece = geometry.pieces().get(placement.pieceId());
            FabricationSvg.appendCut(svg, piece, placementTransform(piece, placement));
            net += piece.netCutAreaMm2();
            occupied += placement.widthMm() * placement.heightMm();
        }
        svg.append("</g>\n<g id=\"piece-labels\">\n");
        FabricationSvg.appendPieceLabels(svg, stock.widthMm(), labels);
        return new StockSheet(number, material, stock, placements, net, occupied, svg.append("</g>\n</svg>\n").toString());
    }

    /** Refuses to publish cutting output when any required check fails.
     * @param geometry physical snapshot
     * @param constraints caller constraints
     * @param stock optional stock constraints
     * @throws IllegalArgumentException with piece-specific issues if the plan is invalid
     */
    private static void requireValid(FabricationGeometry geometry, Constraints constraints, Stock stock) {
        var issues = FabricationValidator.validate(geometry, constraints, stock);
        if (!issues.isEmpty()) throw new IllegalArgumentException("Fabrication validation failed: " + issues);
    }
}
