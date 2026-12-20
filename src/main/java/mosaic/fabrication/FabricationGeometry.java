package mosaic.fabrication;

import java.awt.geom.*;
import java.util.*;
import mosaic.geometry.AreaMath;
import mosaic.geometry.PiecePathBuilder;
import mosaic.material.MosaicMaterial;
import mosaic.model.*;

/** A detached physical snapshot derived from a validated design. All lengths are millimeters;
 * no source image, filesystem, kerf compensation or changes to the editable design are involved.
 * Nominal filled shapes are supported for all designs; positive grout is restricted to
 * implicit rectangular grids. See FABRICATION_CONTRACTS.md.
 * @see <a href="https://docs.oracle.com/en/java/javase/21/docs/api/java.desktop/java/awt/geom/Area.html">Java SE 21 native area operations</a>
 */
public final class FabricationGeometry {
    /** Nominal finished dimensions and requested interior gap, in millimeters. */
    private final double widthMm, heightMm, groutMm;
    /** Included physical shapes indexed by stable piece ID. */
    private final Map<Integer, CutPiece> pieces;
    /** Explicit caller omissions, independent of sampled or displayed opacity. */
    private final Set<Integer> omittedPieceIds;
    /** Shared immutable nominal design topology for assembly. */
    private final MosaicGeometry nominalGeometry;

    /** Holds a detached derived shape and its assignment snapshot; mutable Java areas never escape.
     * @param id stable source piece identity
     * @param material assigned material or null for unresolved physical material
     * @param nominalAreaMm2 area before grout
     * @param cuttingArea derived native filled cut shape, copied on construction and access
     * @param components number of connected filled components, zero for a vanished piece
     */
    public record CutPiece(int id, MosaicMaterial material, double nominalAreaMm2, Area cuttingArea, int components) {
        /** Defensively copies the shape; rejects invalid identity, area or component count. */
        public CutPiece {
            if (id <= 0 || !Double.isFinite(nominalAreaMm2) || nominalAreaMm2 <= 0 || components < 0) {
                throw new IllegalArgumentException("Invalid physical piece metadata");
            }
            cuttingArea = new Area(Objects.requireNonNull(cuttingArea));
        }
        /** Returns a detached shape in physical coordinates.
         * @return copy of the native cut area
         */
        @Override public Area cuttingArea() { return new Area(cuttingArea); }
        /** Measures net filled cutting area, subtracting holes.
         * @return square millimeters
         * @see <a href="../../../../README.md#fabricationgeometrycutpiecenetcutareamm2">Developer tutorial: FabricationGeometry.CutPiece.netCutAreaMm2</a>
         */
        public double netCutAreaMm2() { return AreaMath.calculateArea(cuttingArea); }
        /** Returns conservative native curve bounds in millimeters.
         * @return detached bounding rectangle
         */
        public Rectangle2D bounds() { return cuttingArea.getBounds2D(); }
    }

    /** Publishes a detached immutable collection after preparation.
     * @param width finished width in mm
     * @param height finished height in mm
     * @param grout centered interior gap in mm
     * @param pieces nonomitted pieces including invalid cut results
     * @param omitted explicit omissions
     * @param nominalGeometry immutable authoritative geometry used for assembly numbering
     */
    private FabricationGeometry(double width, double height, double grout, Map<Integer, CutPiece> pieces,
                                Set<Integer> omitted, MosaicGeometry nominalGeometry) {
        widthMm = width;
        heightMm = height;
        groutMm = grout;
        this.pieces = Collections.unmodifiableMap(new TreeMap<>(pieces));
        omittedPieceIds = Collections.unmodifiableSet(new TreeSet<>(omitted));
        this.nominalGeometry = nominalGeometry;
    }

    /** Prepares nominal cutting geometry without a grout allowance.
     * @param design validated source design and current assignments, not mutated
     * @param widthMm positive finished width; height follows aspect ratio
     * @param omittedPieceIds explicit known piece IDs to omit
     * @return detached physical snapshot
     * @throws IllegalArgumentException for invalid scale or unknown omission
     */
    public static FabricationGeometry prepare(MosaicDesign design, double widthMm, Set<Integer> omittedPieceIds) {
        return prepare(design, widthMm, 0, omittedPieceIds);
    }

    /** Derives all physical pieces exactly once. Positive grout is supported only for implicit
     * tiles. Their interior sides receive half the gap, even beside an omitted tile. Exterior
     * edges are not inset. A single tile has no interior sides.
     * @param design validated source design and current assignments, not mutated
     * @param widthMm positive finished width; height follows aspect ratio
     * @param groutMm nonnegative interior gap; must be zero for explicit piece geometry
     * @param omittedPieceIds explicit known piece IDs to omit, regardless of digital alpha
     * @return physical snapshot, including vanished/disconnected pieces for diagnosis
     * @throws IllegalArgumentException for invalid or unrepresentable scale or inset, unsupported grout, or unknown omission
     * @see <a href="../../../../README.md#fabricationgeometryprepare">Developer tutorial: physical geometry</a>
     */
    public static FabricationGeometry prepare(MosaicDesign design, double widthMm, double groutMm,
                                              Set<Integer> omittedPieceIds) {
        Objects.requireNonNull(design);
        Set<Integer> omitted = Set.copyOf(omittedPieceIds);
        MosaicGeometry geometry = design.geometry();
        DesignDomain domain = geometry.domain();
        double mmPerPixel = widthMm / domain.width();
        double height = mmPerPixel * domain.height();
        double scale = mmPerPixel * domain.coordinateScale();
        if (!Double.isFinite(widthMm) || widthMm <= 0 || !Double.isFinite(height) || height <= 0
                || !Double.isFinite(scale) || scale <= 0 || !Double.isFinite(widthMm * height)
                || widthMm * height == 0 || !Double.isFinite(groutMm) || groutMm < 0) {
            throw new IllegalArgumentException("Physical dimensions or grout outside representable range");
        }
        if (groutMm > 0 && !(geometry instanceof TileGrid)) {
            throw new IllegalArgumentException("Positive grout is supported only for implicit TileGrid geometry; use zero for explicit pieces");
        }
        Map<Integer, PieceAssignment> assignments = design.getAssignments();
        if (!assignments.keySet().containsAll(omitted)) throw new IllegalArgumentException("Unknown omitted piece ID");
        Map<Integer, CutPiece> result = new TreeMap<>();
        if (geometry instanceof TileGrid grid) {
            for (int row = 0; row < grid.rows(); row++) for (int column = 0; column < grid.columns(); column++) {
                int id = grid.pieceId(row, column);
                if (omitted.contains(id)) continue;
                var bounds = grid.tileBounds(row, column);
                // Both owners use the same reference-pixel edge, not separately rounded widths.
                double left = bounds.x * mmPerPixel, top = bounds.y * mmPerPixel;
                double right = column == grid.columns() - 1 ? widthMm : (bounds.x + bounds.width) * mmPerPixel;
                double bottom = row == grid.rows() - 1 ? height : (bounds.y + bounds.height) * mmPerPixel;
                double nominalArea = (right - left) * (bottom - top);
                double half = groutMm / 2;
                double cutLeft = column == 0 ? left : left + half;
                double cutTop = row == 0 ? top : top + half;
                double cutRight = column == grid.columns() - 1 ? right : right - half;
                double cutBottom = row == grid.rows() - 1 ? bottom : bottom - half;
                if (groutMm > 0 && ((column > 0 && !(cutLeft > left)) || (row > 0 && !(cutTop > top))
                        || (column < grid.columns() - 1 && !(cutRight < right))
                        || (row < grid.rows() - 1 && !(cutBottom < bottom)))) {
                    throw new IllegalArgumentException("Positive grout inset is not representable for tile " + id);
                }
                if (!Double.isFinite(cutLeft) || !Double.isFinite(cutTop) || !Double.isFinite(cutRight)
                        || !Double.isFinite(cutBottom) || !(right > left) || !(bottom > top)) {
                    throw new IllegalArgumentException("Physical tile coordinates outside representable range: " + id);
                }
                Area cut = new Area();
                if (cutRight > cutLeft && cutBottom > cutTop) {
                    double area = (cutRight - cutLeft) * (cutBottom - cutTop);
                    if (!Double.isFinite(area) || area == 0) {
                        throw new IllegalArgumentException("Physical tile area outside representable range: " + id);
                    }
                    // Explicit endpoints retain the common edge coordinates without x + width rounding.
                    var rectangle = new Path2D.Double();
                    rectangle.moveTo(cutLeft, cutTop);
                    rectangle.lineTo(cutRight, cutTop);
                    rectangle.lineTo(cutRight, cutBottom);
                    rectangle.lineTo(cutLeft, cutBottom);
                    rectangle.closePath();
                    cut = new Area(rectangle);
                }
                result.put(id, new CutPiece(id, assignments.get(id).material(), nominalArea, cut, cut.isEmpty() ? 0 : 1));
            }
        } else {
            var explicit = (PieceGeometry) geometry;
            var transform = AffineTransform.getScaleInstance(scale, scale);
            for (Piece piece : explicit.pieces().values()) {
                if (omitted.contains(piece.id())) continue;
                var path = PiecePathBuilder.createPiecePath(explicit, piece);
                path.transform(transform);
                Area cut = new Area(path);
                double nominalArea = AreaMath.calculateArea(cut);
                result.put(piece.id(), new CutPiece(piece.id(), assignments.get(piece.id()).material(),
                        nominalArea, cut, countComponents(cut)));
            }
        }
        return new FabricationGeometry(widthMm, height, groutMm, result, omitted, geometry);
    }

    /** Counts filled components by nesting the native closed rings; odd nesting depth is a hole,
     * not a detached piece. No arbitrary minimum fragment area is imposed.
     * @param area native filled shape, not mutated
     * @return number of even-depth nonempty contours
     * @see <a href="../../../../README.md#fabricationgeometrycountcomponents">Developer tutorial: components versus holes</a>
     */
    static int countComponents(Area area) {
        List<Area> rings = new ArrayList<>();
        Path2D.Double ring = null;
        double[] p = new double[6]; // PathIterator maximum: two controls and one endpoint.
        for (PathIterator it = area.getPathIterator(null); !it.isDone(); it.next()) {
            switch (it.currentSegment(p)) {
                case PathIterator.SEG_MOVETO -> { ring = new Path2D.Double(); ring.moveTo(p[0], p[1]); }
                case PathIterator.SEG_LINETO -> ring.lineTo(p[0], p[1]);
                case PathIterator.SEG_QUADTO -> ring.quadTo(p[0], p[1], p[2], p[3]);
                case PathIterator.SEG_CUBICTO -> ring.curveTo(p[0], p[1], p[2], p[3], p[4], p[5]);
                case PathIterator.SEG_CLOSE -> {
                    ring.closePath();
                    Area filled = new Area(ring);
                    if (!filled.isEmpty()) rings.add(filled);
                }
                default -> throw new IllegalStateException("Unexpected path primitive");
            }
        }
        int components = 0;
        for (Area candidate : rings) {
            int depth = 0;
            for (Area other : rings) {
                if (candidate != other && other.getBounds2D().contains(candidate.getBounds2D())
                        && AreaMath.containsArea(other, candidate)) depth++;
            }
            if (depth % 2 == 0) components++;
        }
        return components;
    }

    /** Returns the nominal finished width in mm.
     * @return nominal finished width in mm
     */
    public double widthMm() { return widthMm; }
    /** Returns the nominal finished height in mm.
     * @return nominal finished height in mm
     */
    public double heightMm() { return heightMm; }
    /** Returns the requested interior gap in mm.
     * @return requested interior gap in mm
     */
    public double groutMm() { return groutMm; }
    /** Returns the included physical pieces, including invalid results.
     * @return immutable ID-ordered physical pieces, including invalid results
     */
    public Map<Integer, CutPiece> pieces() { return pieces; }
    /** Returns the immutable explicitly omitted IDs.
     * @return immutable explicitly omitted IDs
     */
    public Set<Integer> omittedPieceIds() { return omittedPieceIds; }
    /** Returns the authoritative immutable nominal geometry.
     * @return authoritative immutable nominal geometry, shared rather than duplicated
     */
    public MosaicGeometry nominalGeometry() { return nominalGeometry; }
}
