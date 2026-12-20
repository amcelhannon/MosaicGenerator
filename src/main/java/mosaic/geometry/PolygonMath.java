package mosaic.geometry;

import java.util.List;
import mosaic.model.Point;

/** Measurements of ordered straight-edged rings with implicit closure; callers provide valid finite geometry.
 * These floating-point formulas do not independently validate ring simplicity. */
public final class PolygonMath {
    /** Utility class. */
    private PolygonMath() {}

    /** Calculates signed area using oriented triangles anchored at the first vertex (translated shoelace identity). Fewer than three vertices yield zero.
     * @param ring ordered vertices of a closed ring, with implicit closing edge
     * @return signed area in squared input units, with sign determined by winding
     */
    public static double calculateSignedArea(List<Point> ring) {
        if (ring.size() < 3) return 0;
        Point origin = ring.getFirst();
        double twiceArea = 0;
        // Translation preserves signed area while avoiding large absolute-coordinate products.
        for (int index = 1; index < ring.size() - 1; index++) {
            twiceArea += PointMath.calculateCrossProduct(origin, ring.get(index), ring.get(index + 1));
        }
        return twiceArea / 2;
    }

    /** Calculates the perimeter including the closing edge; an empty ring yields zero.
     * @param ring ordered vertices of a closed ring, with implicit closing edge
     * @return sum of edge lengths including the closing edge
     */
    public static double calculatePerimeter(List<Point> ring) {
        double perimeter = 0;
        for (int index = 0; index < ring.size(); index++) {
            perimeter += PointMath.calculateDistance(ring.get(index), ring.get((index + 1) % ring.size()));
        }
        return perimeter;
    }

    /** Calculates the area-weighted centroid of a nondegenerate simple ring, regardless of winding.
     * Uses translated oriented triangles to avoid absolute-coordinate cancellation.
     * @param ring ordered vertices of a closed ring, with implicit closing edge
     * @return area-weighted centroid of the nondegenerate ring
     * @throws IllegalArgumentException if the computed signed area is zero or the centroid is non-finite
     * @see <a href="../../../../README.md#polygonmathcalculatecentroid">Developer tutorial: calculateCentroid</a>
     */
    public static Point calculateCentroid(List<Point> ring) {
        if (ring.size() < 3) throw new IllegalArgumentException("Degenerate polygon has no area centroid");
        Point origin = ring.getFirst();
        double crossSum = 0, xSum = 0, ySum = 0;
        for (int index = 1; index < ring.size() - 1; index++) {
            Point a = ring.get(index), b = ring.get(index + 1);
            double cross = PointMath.calculateCrossProduct(origin, a, b);
            crossSum += cross;
            xSum += ((a.x() - origin.x()) + (b.x() - origin.x())) * cross;
            ySum += ((a.y() - origin.y()) + (b.y() - origin.y())) * cross;
        }
        if (crossSum == 0) throw new IllegalArgumentException("Degenerate polygon has no area centroid");
        // Each oriented triangle has local centroid (a + b)/3; translate back after weighting.
        return new Point(origin.x() + xSum / (3 * crossSum), origin.y() + ySum / (3 * crossSum));
    }
}
