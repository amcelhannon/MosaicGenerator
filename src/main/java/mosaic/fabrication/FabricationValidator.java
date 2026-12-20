package mosaic.fabrication;

import java.awt.BasicStroke;
import java.awt.geom.Area;
import java.util.*;

/** Reports mandatory physical constraints separately from approximate clearance diagnostics. */
public final class FabricationValidator {
    /** Caller-defined minimum net area and width; zero disables the corresponding constraint.
     * @param minimumAreaMm2 nonnegative area threshold
     * @param minimumWidthMm nonnegative width threshold
     */
    public record Constraints(double minimumAreaMm2, double minimumWidthMm) {
        /** Rejects nonfinite or negative mandatory thresholds. */
        public Constraints {
            if (!Double.isFinite(minimumAreaMm2) || minimumAreaMm2 < 0 || !Double.isFinite(minimumWidthMm)
                    || minimumWidthMm < 0) throw new IllegalArgumentException("Invalid physical constraints");
        }
    }
    /** Stock dimensions, physical clearance and rotation policy, independent of printing margins.
     * @param widthMm positive sheet width
     * @param heightMm positive sheet height
     * @param clearanceMm nonnegative clearance between bounding rectangles and from stock edges
     * @param allowRotation true to permit quarter-turn rotation
     */
    public record Stock(double widthMm, double heightMm, double clearanceMm, boolean allowRotation) {
        /** Rejects invalid stock and clearance consuming the whole sheet. */
        public Stock {
            if (!Double.isFinite(widthMm) || !Double.isFinite(heightMm) || !Double.isFinite(clearanceMm)
                    || widthMm <= 0 || heightMm <= 0 || !Double.isFinite(widthMm * heightMm) || widthMm * heightMm == 0
                    || clearanceMm < 0 || clearanceMm >= Math.min(widthMm, heightMm) / 2) {
                throw new IllegalArgumentException("Invalid stock dimensions or clearance");
            }
        }
    }
    /** Identifies the exact piece and reason a requested workflow is blocked.
     * @param pieceId stable identity
     * @param reason understandable failure or unverified mandatory requirement
     */
    public record Issue(int pieceId, String reason) {}
    /** Utility class. */
    private FabricationValidator() {}

    /** Checks cut components, mandatory dimensions and optional stock fit. A nonrectangular shape
     * cannot be certified for a mandatory minimum width by this implementation; erosion is only a diagnostic.
     * @param geometry prepared physical snapshot
     * @param constraints caller-defined thresholds
     * @param stock optional stock; when supplied unresolved materials also block stock layout
     * @return immutable ordered list of blocking issues (empty means checks passed, not manufacturing certification)
     * @see <a href="../../../../README.md#fabricationvalidatorvalidate">Developer tutorial: constraints and clearance</a>
     */
    public static List<Issue> validate(FabricationGeometry geometry, Constraints constraints, Stock stock) {
        Objects.requireNonNull(constraints);
        List<Issue> issues = new ArrayList<>();
        for (var piece : geometry.pieces().values()) {
            int id = piece.id();
            if (piece.components() == 0) issues.add(new Issue(id, "Cut has no filled component"));
            else if (piece.components() != 1) issues.add(new Issue(id, "Cut disconnected in native representation"));
            if (piece.components() == 0) continue;
            double area = piece.netCutAreaMm2();
            if (!Double.isFinite(area) || area <= 0) issues.add(new Issue(id, "Cut has no finite positive net area"));
            else if (area < constraints.minimumAreaMm2()) issues.add(new Issue(id, "Net area below minimum"));
            var bounds = piece.bounds();
            double width = bounds.getWidth(), height = bounds.getHeight();
            double minimum = constraints.minimumWidthMm();
            if (minimum > 0) {
                if (Math.min(width, height) < minimum) issues.add(new Issue(id, "Bounding dimension below minimum width"));
                else if (!piece.cuttingArea().isRectangular()) {
                    issues.add(new Issue(id, "Mandatory minimum width not certified for nonrectangular cut"));
                }
            }
            if (stock != null) {
                if (piece.material() == null) issues.add(new Issue(id, "Physical material unresolved"));
                if (!fits(width, height, stock) && !(stock.allowRotation() && fits(height, width, stock))) {
                    issues.add(new Issue(id, "Cut bounding rectangle cannot fit stock with clearance"));
                }
            }
        }
        return List.copyOf(issues);
    }

    /** Erodes the native shape by half the diagnostic width. This can expose necks but cannot prove
     * minimum local width: a thin protrusion can disappear while a large body survives.
     * @param piece physical cut shape
     * @param widthMm positive diagnostic width
     * @return human-readable approximate diagnostic
     * @throws IllegalArgumentException for invalid or unrepresentable width
     * @see <a href="../../../../README.md#fabricationvalidatordiagnoseclearance">Developer tutorial: erosion diagnostic</a>
     */
    public static String diagnoseClearance(FabricationGeometry.CutPiece piece, double widthMm) {
        if (widthMm <= 0 || !Float.isFinite((float) widthMm) || (float) widthMm == 0) {
            throw new IllegalArgumentException("Invalid clearance diagnostic width");
        }
        Area eroded = piece.cuttingArea();
        var stroke = new BasicStroke((float) widthMm, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        eroded.subtract(new Area(stroke.createStrokedShape(eroded)));
        int components = FabricationGeometry.countComponents(eroded);
        return components == 0 ? "erosion vanished" : components > 1 ? "erosion disconnected" : "erosion retained a connected core";
    }

    /** Checks one conservative orientation against stock-edge clearance.
     * @param width rectangle width in mm
     * @param height rectangle height in mm
     * @param stock stock constraints
     * @return whether both dimensions fit
     */
    static boolean fits(double width, double height, Stock stock) {
        return width <= stock.widthMm() - stock.clearanceMm() - stock.clearanceMm()
                && height <= stock.heightMm() - stock.clearanceMm() - stock.clearanceMm();
    }
}
