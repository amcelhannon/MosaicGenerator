package mosaic.fabrication;

import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.List;
import mosaic.geometry.AreaMath;

/** Shared SVG writing primitives for fabrication outputs, not an editing codec.
 * W3C SVG 2 chapters 8–10: physical viewport units, viewBox, path and text elements.
 * @see <a href="https://www.w3.org/TR/SVG2/coords.html">SVG viewport and coordinate system</a>
 * @see <a href="https://www.w3.org/TR/SVG2/paths.html">SVG path syntax</a>
 */
final class FabricationSvg {
    /** Physical reference length for checking print scaling; not a cutting dimension. */
    private static final double CALIBRATION_LENGTH_MM = 10;
    /** Presentation choice for an easily distinguished outline, independent of kerf. */
    private static final double OUTLINE_STROKE_MM = 0.15;
    /** Presentation cap for piece-identification text, not a fabrication constraint. */
    private static final double MAXIMUM_LABEL_SIZE_MM = 3;
    /** Minimum margin in which the calibration line and annotation fit. */
    private static final double CALIBRATION_MARGIN_MM = 4;
    /** Presentation fraction limiting a label relative to its available short dimension. */
    private static final double LABEL_SIZE_FRACTION = 1.0 / 3;
    /** Calibration line sits one quarter of the margin above the physical content. */
    private static final double CALIBRATION_LINE_FRACTION = 0.25;
    /** Calibration annotation sits three quarters of the margin above the physical content. */
    private static final double CALIBRATION_TEXT_FRACTION = 0.75;
    /** Interior label search uses sixteen equal intervals per bounding dimension. This is a
     * presentation sampling choice, not a clearance measurement or cutting tolerance. */
    private static final int LABEL_GRID_INTERVALS = 16;
    /** Double coordinates have a 53-bit significand; limit the fallback bisections to twice
     * that many to allow subdivision along both axes without an unbounded annotation search. */
    private static final int LABEL_BISECTION_LIMIT = 2 * Double.PRECISION;

    /** Annotations are separate from the cutting path; the anchor is verified inside the cut.
     * @param pieceId stable piece identity
     * @param x anchor x in physical page coordinates
     * @param y anchor y in physical page coordinates
     * @param external true when no sampled interior text box fits
     */
    record PieceLabel(int pieceId, double x, double y, boolean external) {}

    /** Utility class. */
    private FabricationSvg() {}

    /** Opens a physical SVG page, adding paper margin outside the nominal extent.
     * @param width physical content width in mm
     * @param height physical content height in mm
     * @param margin printing margin in mm on each side
     * @return SVG builder with physical units and matching coordinate scale
     * @throws IllegalArgumentException if page dimensions or margins are invalid
     * @see <a href="../../../../README.md#fabricationsvgopenpage">Developer tutorial: physical SVG viewport</a>
     */
    static StringBuilder openPage(double width, double height, double margin) {
        validateMargin(margin);
        double pageWidth = width + 2 * margin, pageHeight = height + 2 * margin;
        if (!Double.isFinite(pageWidth) || !Double.isFinite(pageHeight) || width <= 0 || height <= 0) throw new IllegalArgumentException("Invalid print dimensions");
        var svg = new StringBuilder("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"")
                .append(pageWidth).append("mm\" height=\"").append(pageHeight).append("mm\" viewBox=\"")
                .append(-margin).append(' ').append(-margin).append(' ').append(pageWidth).append(' ').append(pageHeight)
                .append("\">\n");
        if (margin >= CALIBRATION_MARGIN_MM && width >= CALIBRATION_LENGTH_MM) {
            svg.append("<g id=\"calibration\" fill=\"none\" stroke=\"#1565c0\" stroke-width=\"")
                    .append(OUTLINE_STROKE_MM).append("\"><path d=\"M 0 ").append(-margin * CALIBRATION_LINE_FRACTION)
                    .append(" H ").append(CALIBRATION_LENGTH_MM).append("\"/></g>\n");
            appendText(svg, "10 mm calibration", CALIBRATION_LENGTH_MM / 2, -margin * CALIBRATION_TEXT_FRACTION,
                    Math.min(MAXIMUM_LABEL_SIZE_MM, margin * LABEL_SIZE_FRACTION), null);
        }
        return svg;
    }

    /** Checks a paper margin independently of stock dimensions, including empty-output requests.
     * @param margin printing margin in mm
     * @throws IllegalArgumentException for a nonfinite or negative margin
     */
    static void validateMargin(double margin) {
        if (!Double.isFinite(margin) || margin < 0) throw new IllegalArgumentException("Invalid printing margin");
    }

    /** Writes native line and Bézier primitives from a physical cut shape, including all holes.
     * @param svg output builder
     * @param piece physical piece with stable identity
     * @param transform optional placement transform; null keeps original coordinates
     * @see <a href="../../../../README.md#fabricationsvgappendcut">Developer tutorial: native cutting paths</a>
     */
    static void appendCut(StringBuilder svg, FabricationGeometry.CutPiece piece, AffineTransform transform) {
        Area area = piece.cuttingArea();
        svg.append("<path data-piece-id=\"").append(piece.id()).append('"');
        if (piece.material() != null) svg.append(" data-catalog-id=\"").append(escape(piece.material().catalogId()))
                .append("\" data-material-id=\"").append(escape(piece.material().id())).append('"');
        else svg.append(" data-material-status=\"unresolved\"");
        svg.append(" fill=\"none\" stroke=\"black\" stroke-width=\"").append(OUTLINE_STROKE_MM)
                .append("\" d=\"");
        double[] p = new double[6]; // PathIterator requires space for the three points of a cubic.
        for (PathIterator it = area.getPathIterator(transform); !it.isDone(); it.next()) {
            int count;
            switch (it.currentSegment(p)) {
                case PathIterator.SEG_MOVETO -> { svg.append("M"); count = 2; }
                case PathIterator.SEG_LINETO -> { svg.append("L"); count = 2; }
                case PathIterator.SEG_QUADTO -> { svg.append("Q"); count = 4; }
                case PathIterator.SEG_CUBICTO -> { svg.append("C"); count = 6; }
                case PathIterator.SEG_CLOSE -> { svg.append("Z"); count = 0; }
                default -> throw new IllegalStateException("Unexpected native contour");
            }
            for (int i = 0; i < count; i++) svg.append(' ').append(p[i]);
            svg.append(' ');
        }
        svg.append("\"/>\n");
    }

    /** Draws a rectangle for stock or nominal assembly guides, not a cut.
     * @param svg output builder
     * @param bounds physical rectangle
     * @param fill trusted color literal or none
     * @param stroke trusted color literal or none
     */
    static void appendRectangle(StringBuilder svg, Rectangle2D bounds, String fill, String stroke) {
        svg.append("<rect x=\"").append(bounds.getX()).append("\" y=\"").append(bounds.getY())
                .append("\" width=\"").append(bounds.getWidth()).append("\" height=\"").append(bounds.getHeight())
                .append("\" fill=\"").append(fill).append("\" stroke=\"").append(stroke).append("\" stroke-width=\"")
                .append(OUTLINE_STROKE_MM).append("\"/>\n");
    }

    /** Plans a readable label using the actual transformed cut, not its bounding box alone.
     * Tests a conservative text rectangle in the native filled area, including holes. If no
     * sampled rectangle fits, a verified interior point anchors an external callout instead.
     * @param piece physical cut piece
     * @param transform same optional placement transform used for the cutting path
     * @return label with a verified interior anchor
     * @throws IllegalArgumentException if no representable interior anchor is found
     * @see <a href="../../../../README.md#fabricationsvgplanpiecelabel">Developer tutorial: cut labels and holes</a>
     */
    static PieceLabel planPieceLabel(FabricationGeometry.CutPiece piece, AffineTransform transform) {
        Area area = piece.cuttingArea();
        if (transform != null) area.transform(transform);
        Rectangle2D bounds = area.getBounds2D();
        double halfWidth = labelWidth(piece.id()) / 2 + OUTLINE_STROKE_MM;
        // Reserve a full font size above and below the central text baseline.
        double halfHeight = MAXIMUM_LABEL_SIZE_MM + OUTLINE_STROKE_MM;
        double cx = bounds.getCenterX(), cy = bounds.getCenterY();
        if (area.contains(cx - halfWidth, cy - halfHeight, 2 * halfWidth, 2 * halfHeight)) {
            return new PieceLabel(piece.id(), cx, cy, false);
        }
        PieceLabel anchor = area.contains(cx, cy) ? new PieceLabel(piece.id(), cx, cy, true) : null;
        for (int row = 0; row < LABEL_GRID_INTERVALS; row++) {
            double y = bounds.getMinY() + (row + 0.5) * bounds.getHeight() / LABEL_GRID_INTERVALS;
            for (int column = 0; column < LABEL_GRID_INTERVALS; column++) {
                double x = bounds.getMinX() + (column + 0.5) * bounds.getWidth() / LABEL_GRID_INTERVALS;
                if (area.contains(x - halfWidth, y - halfHeight, 2 * halfWidth, 2 * halfHeight)) {
                    return new PieceLabel(piece.id(), x, y, false);
                }
                if (anchor == null && area.contains(x, y)) anchor = new PieceLabel(piece.id(), x, y, true);
            }
        }
        return anchor != null ? anchor : findInteriorAnchor(piece.id(), area);
    }

    /** Locates an interior anchor for a thin or unusual shape missed by the label grid.
     * Bisects a positive filled region along its longer dimension and retains the larger
     * nonempty intersection. Only the original cut's containment test authorizes an anchor.
     * The subdivisions are temporary annotation calculations; they never change cutting geometry.
     * @param id stable piece identity
     * @param area original placed cut area
     * @return external label with a verified interior point
     * @throws IllegalArgumentException if the bounded search cannot find a representable interior point
     * @see <a href="../../../../README.md#fabricationsvgfindinterioranchor">Developer tutorial: interior anchor fallback</a>
     */
    private static PieceLabel findInteriorAnchor(int id, Area area) {
        Area region = new Area(area);
        for (int iteration = 0; iteration < LABEL_BISECTION_LIMIT; iteration++) {
            Rectangle2D b = region.getBounds2D();
            double x = b.getCenterX(), y = b.getCenterY();
            if (area.contains(x, y)) return new PieceLabel(id, x, y, true);
            boolean horizontal = b.getWidth() >= b.getHeight();
            var first = new Rectangle2D.Double(b.getX(), b.getY(),
                    horizontal ? b.getWidth() / 2 : b.getWidth(),
                    horizontal ? b.getHeight() : b.getHeight() / 2);
            var second = new Rectangle2D.Double(horizontal ? x : b.getX(), horizontal ? b.getY() : y,
                    first.getWidth(), first.getHeight());
            Area a = new Area(region), c = new Area(region);
            a.intersect(new Area(first));
            c.intersect(new Area(second));
            region = AreaMath.calculateArea(a) >= AreaMath.calculateArea(c) ? a : c;
            if (region.isEmpty() || region.getBounds2D().equals(b)) break;
        }
        throw new IllegalArgumentException("Cannot locate an interior annotation anchor for piece " + id);
    }

    /** Reserves a separate annotation strip only when external labels are necessary.
     * The physical content and stock guide retain their original millimeter coordinates.
     * @param width original cut or stock width
     * @param height original cut or stock height
     * @param margin paper margin
     * @param labels planned annotations
     * @return SVG page builder sized to contain the physical content and optional callouts
     * @see <a href="../../../../README.md#fabricationsvgopencutpage">Developer tutorial: annotation page dimensions</a>
     */
    static StringBuilder openCutPage(double width, double height, double margin, List<PieceLabel> labels) {
        double externalWidth = 0;
        int externalCount = 0;
        for (var label : labels) if (label.external()) {
            externalWidth = Math.max(externalWidth, labelWidth(label.pieceId()));
            externalCount++;
        }
        return externalCount == 0 ? openPage(width, height, margin)
                : openPage(width + externalWidth + 2 * MAXIMUM_LABEL_SIZE_MM,
                        Math.max(height, externalCount * 2 * MAXIMUM_LABEL_SIZE_MM), margin);
    }

    /** Writes separate numbered annotations. Exterior callouts use a leader ending at a verified
     * interior point; machine users must select only the cutting-path group.
     * @param svg output builder
     * @param width original physical content width, before the optional callout strip
     * @param labels ordered annotation plans
     * @see <a href="../../../../README.md#fabricationsvgappendpiecelabels">Developer tutorial: external callouts</a>
     */
    static void appendPieceLabels(StringBuilder svg, double width, List<PieceLabel> labels) {
        int row = 0;
        for (var label : labels) {
            double textWidth = labelWidth(label.pieceId());
            double x = label.x(), y = label.y();
            svg.append("<g data-label-piece-id=\"").append(label.pieceId()).append("\">\n");
            if (label.external()) {
                y = (++row * 2 - 1) * MAXIMUM_LABEL_SIZE_MM;
                double endX = width + MAXIMUM_LABEL_SIZE_MM;
                svg.append("<line x1=\"").append(x).append("\" y1=\"").append(label.y())
                        .append("\" x2=\"").append(endX).append("\" y2=\"").append(y)
                        .append("\" stroke=\"#1565c0\" stroke-width=\"").append(OUTLINE_STROKE_MM).append("\"/>\n")
                        .append("<circle cx=\"").append(x).append("\" cy=\"").append(label.y())
                        .append("\" r=\"").append(OUTLINE_STROKE_MM).append("\" fill=\"#1565c0\"/>\n");
                x = endX + textWidth / 2;
            }
            appendText(svg, Integer.toString(label.pieceId()), x, y, MAXIMUM_LABEL_SIZE_MM, textWidth);
            svg.append("</g>\n");
        }
    }

    /** Reserves one em per digit, and sets that width explicitly in the SVG text element.
     * @param id positive piece identity
     * @return presentation text width in mm, not a cut dimension
     * @see <a href="../../../../README.md#fabricationsvglabelwidth">Developer tutorial: text width</a>
     */
    private static double labelWidth(int id) {
        return Integer.toString(id).length() * MAXIMUM_LABEL_SIZE_MM;
    }

    /** Adds an annotation at the bounding center; it is not an assertion of interior label fit.
     * @param svg output builder
     * @param text visible identifier
     * @param bounds annotation reference rectangle in mm
     */
    static void appendLabel(StringBuilder svg, String text, Rectangle2D bounds) {
        appendText(svg, text, bounds.getCenterX(), bounds.getCenterY(),
                Math.min(MAXIMUM_LABEL_SIZE_MM, Math.min(bounds.getWidth(), bounds.getHeight()) * LABEL_SIZE_FRACTION), null);
    }

    /** Writes a visibly separate, non-cutting text annotation.
     * @param svg output builder
     * @param text human-readable label
     * @param x horizontal position in mm
     * @param y vertical position in mm
     * @param size font size in mm
     * @param textWidth explicit SVG text length in mm, or null for natural font width
     */
    private static void appendText(StringBuilder svg, String text, double x, double y, double size, Double textWidth) {
        svg.append("<text fill=\"#1565c0\" stroke=\"white\" paint-order=\"stroke fill\" stroke-width=\"")
                .append(OUTLINE_STROKE_MM).append("\" text-anchor=\"middle\" dominant-baseline=\"central\" x=\"")
                .append(x).append("\" y=\"").append(y).append("\" font-size=\"").append(size).append('"');
        if (textWidth != null) svg.append(" textLength=\"").append(textWidth).append("\" lengthAdjust=\"spacingAndGlyphs\"");
        svg.append('>').append(escape(text)).append("</text>\n");
    }

    /** Escapes XML attribute/text metacharacters; rejects characters forbidden by XML 1.0.
     * @param text caller-supplied identity or label
     * @return escaped XML text
     * @throws IllegalArgumentException if the string contains invalid XML characters
     * @see <a href="../../../../README.md#fabricationsvgescape">Developer tutorial: XML identity escaping</a>
     */
    private static String escape(String text) {
        if (text.codePoints().anyMatch(c -> c != 9 && c != 10 && c != 13
                && (c < 32 || c >= 0xD800 && c <= 0xDFFF || c == 0xFFFE || c == 0xFFFF))) {
            throw new IllegalArgumentException("Invalid XML character in fabrication label");
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;")
                .replace("\t", "&#9;").replace("\n", "&#10;").replace("\r", "&#13;");
    }
}
