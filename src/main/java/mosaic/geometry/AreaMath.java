package mosaic.geometry;

import java.awt.geom.Area;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import mosaic.model.Point;

/** Set operations and contour-area measurement on native Java areas; never mutates the input areas. */
public final class AreaMath {
    /** Utility class. */
    private AreaMath() {}

    /** Returns the portion of the subject not contained in the container.
     * @param subject area tested for containment; not mutated
     * @param container area expected to contain the subject; not mutated
     * @return new area equal to the subject minus the container
     */
    public static Area subtractArea(Area subject, Area container) {
        Area remainder = new Area(subject);
        remainder.subtract(container);
        return remainder;
    }

    /** Tests containment of filled area using Java's native Area representation. Boundary contact is permitted; this is not an exact mathematical closed-set containment proof.
     * @param container area expected to contain the subject; not mutated
     * @param subject area tested for containment; not mutated
     * @return true when the native set difference is empty, including boundary contact
     */
    public static boolean containsArea(Area container, Area subject) {
        return subtractArea(subject, container).isEmpty();
    }

    /** Quadratic correction to chord twice-area, derived by polynomial integration. */
    private static final double QUADRATIC_WEIGHT = 2.0 / 3;
    /** Cubic correction coefficient, derived by polynomial integration. */
    private static final double CUBIC_WEIGHT = 3.0 / 10;

    /** Integrates oriented native contours using Green's theorem without flattening.
     * Each segment contributes a chord cross product and a translation-invariant curve correction.
     * See the root README.md (mathematical provenance) for the derivation. Native clipping and roundoff still apply.
     * @param area native filled area, not mutated
     * @return absolute net signed area in squared input coordinate units
     * @see <a href="../../../../README.md#areamathcalculatearea">Developer tutorial: calculateArea</a>
     */
    public static double calculateArea(Area area) {
        double twiceArea = 0;
        double[] coordinates = new double[6];
        Point origin = new Point(0, 0), start = origin;
        for (PathIterator it = area.getPathIterator(null); !it.isDone(); it.next()) {
            switch (it.currentSegment(coordinates)) {
                case PathIterator.SEG_MOVETO -> { origin = readPoint(coordinates, 0); start = origin; }
                case PathIterator.SEG_CLOSE -> start = origin; // Closing chord through the local origin contributes zero.
                case PathIterator.SEG_LINETO -> {
                    Point end = readPoint(coordinates, 0);
                    twiceArea += PointMath.calculateCrossProduct(origin, start, end);
                    start = end;
                }
                case PathIterator.SEG_QUADTO -> {
                    Point control = readPoint(coordinates, 0), end = readPoint(coordinates, 2);
                    twiceArea += PointMath.calculateCrossProduct(origin, start, end)
                            + QUADRATIC_WEIGHT * PointMath.calculateCrossProduct(start, control, end);
                    start = end;
                }
                case PathIterator.SEG_CUBICTO -> {
                    Point first = readPoint(coordinates, 0), second = readPoint(coordinates, 2), end = readPoint(coordinates, 4);
                    twiceArea += PointMath.calculateCrossProduct(origin, start, end)
                            + CUBIC_WEIGHT * (PointMath.calculateCrossProduct(start, first, second)
                            + PointMath.calculateCrossProduct(start, first, end)
                            + 2 * PointMath.calculateCrossProduct(start, second, end));
                    start = end;
                }
                default -> throw new IllegalStateException("Unexpected contour segment");
            }
        }
        return Math.abs(twiceArea) / 2;
    }

    /** Measures the intersection of a pixel square with a filled area, including holes.
     * @param region native filled region, not mutated
     * @param x pixel column
     * @param y pixel row
     * @return covered fraction, subject to native clipping and numerical error
     * @see <a href="../../../../README.md#areamathcalculatepixelcoverage">Developer tutorial: calculatePixelCoverage</a>
     */
    public static double calculatePixelCoverage(Area region, int x, int y) {
        if (region.contains(x, y, 1, 1)) return 1;
        if (!region.intersects(x, y, 1, 1)) return 0;
        if (region.isRectangular()) return calculateRectangleCoverage(region.getBounds2D(), x, y);
        Area overlap = new Area(new Rectangle2D.Double(x, y, 1, 1));
        overlap.intersect(region);
        return calculateArea(overlap);
    }

    /** Computes analytic rectangular overlap with a unit pixel.
     * @param bounds rectangle in pixel coordinates
     * @param x pixel column
     * @param y pixel row
     * @return product of the two nonnegative axis overlaps
     * @see <a href="../../../../README.md#areamathcalculaterectanglecoverage">Developer tutorial: calculateRectangleCoverage</a>
     */
    public static double calculateRectangleCoverage(Rectangle2D bounds, int x, int y) {
        return Math.max(0, Math.min(bounds.getMaxX(), x+1.0) - Math.max(bounds.getMinX(), x))
                * Math.max(0, Math.min(bounds.getMaxY(), y+1.0) - Math.max(bounds.getMinY(), y));
    }

    /** Reads one point from native path coordinates.
     * @param coordinates coordinate buffer
     * @param offset index of x coordinate
     * @return represented finite point
     */
    private static Point readPoint(double[] coordinates, int offset) {
        return new Point(coordinates[offset], coordinates[offset + 1]);
    }
}
