package mosaic.geometry;

import mosaic.model.Point;
import java.math.BigDecimal;

/** Euclidean relationships between points in a uniformly scaled coordinate system. Intended for ordinary
 * finite design coordinates; extreme magnitudes may cause floating-point overflow or underflow. */
public final class PointMath {
    /** Conservative determinant filter multiplier, derived from elementary operation rounding. */
    private static final int ORIENTATION_ULPS = 8;
    /** Utility class. */
    private PointMath() {}

    /** Calculates the Euclidean distance.
     * @param a first point of the geometric operation
     * @param b second point of the geometric operation
     * @return Euclidean distance in input coordinate units
     */
    public static double calculateDistance(Point a, Point b) { return Math.hypot(b.x() - a.x(), b.y() - a.y()); }

    /** Returns the signed twice-area of triangle (a,b,c): positive for counterclockwise Cartesian winding,
     * or clockwise winding in the design's downward-positive image coordinate system.
     * @param a first point of the geometric operation
     * @param b second point of the geometric operation
     * @param c third point of the geometric operation
     * @return signed twice-area of the triangle defined by the three points
     */
    public static double calculateCrossProduct(Point a, Point b, Point c) {
        return (b.x() - a.x()) * (c.y() - a.y()) - (b.y() - a.y()) * (c.x() - a.x());
    }

    /** Returns the exact orientation sign of the represented binary-double points.
     * Axis-aligned cases are exact comparisons; other cases use a conservative floating filter
     * and exact decimal arithmetic on the binary-double values when uncertain. The filter is
     * informed by Shewchuk (1997), https://www.cs.cmu.edu/~quake/robust.html; no expansion code copied.
     * @param a first point
     * @param b second point
     * @param c third point
     * @return negative, zero or positive signed determinant sign
     * @see <a href="../../../../README.md#pointmathorientation">Developer tutorial: orientation</a>
     */
    public static int orientation(Point a, Point b, Point c) {
        if (a.x() == b.x()) return sign(b.y(), a.y()) * sign(a.x(), c.x());
        if (a.y() == b.y()) return sign(b.x(), a.x()) * sign(c.y(), a.y());
        if (a.equals(c) || b.equals(c)) return 0;
        double left = (b.x()-a.x()) * (c.y()-a.y());
        double right = (b.y()-a.y()) * (c.x()-a.x());
        double determinant = left-right;
        // Eight ulps of the sum of product magnitudes conservatively cover ordinary subtraction/product rounding.
        double magnitude = Math.abs(left)+Math.abs(right);
        if (Double.isFinite(magnitude) && magnitude >= Double.MIN_NORMAL && Math.abs(determinant) > ORIENTATION_ULPS*Math.ulp(magnitude)) {
            return determinant > 0 ? 1 : -1;
        }
        return orientation(new BigDecimal(a.x()), new BigDecimal(a.y()),
                new BigDecimal(b.x()), new BigDecimal(b.y()), new BigDecimal(c.x()), new BigDecimal(c.y()));
    }

    /** Tests the circumcircle of a positively oriented triangle using the exact represented binary coordinates.
     * Translates the fourth point to the origin and expands the three-by-three lifted determinant.
     * Standard incircle predicate: Shewchuk (1997), https://www.cs.cmu.edu/~quake/robust.html .
     * Uses ordinary BigDecimal arithmetic, not the published adaptive expansion implementation.
     * @param a first triangle vertex
     * @param b second triangle vertex
     * @param c third triangle vertex, with a,b,c in positive orientation
     * @param d candidate point
     * @return positive inside, zero cocircular, negative outside
     * @see <a href="../../../../README.md#pointmathincircle">Developer tutorial: inCircle</a>
     */
    public static int inCircle(Point a, Point b, Point c, Point d) {
        // Translate the lifted determinant so its fourth row is the origin; the remaining minor is 3x3.
        BigDecimal dx = new BigDecimal(d.x()), dy = new BigDecimal(d.y());
        BigDecimal ax = new BigDecimal(a.x()).subtract(dx), ay = new BigDecimal(a.y()).subtract(dy);
        BigDecimal bx = new BigDecimal(b.x()).subtract(dx), by = new BigDecimal(b.y()).subtract(dy);
        BigDecimal cx = new BigDecimal(c.x()).subtract(dx), cy = new BigDecimal(c.y()).subtract(dy);
        // Exact squared radii and cofactor expansion preserve the sign for nearly cocircular sites.
        BigDecimal aLift = ax.multiply(ax).add(ay.multiply(ay));
        BigDecimal bLift = bx.multiply(bx).add(by.multiply(by));
        BigDecimal cLift = cx.multiply(cx).add(cy.multiply(cy));
        return aLift.multiply(bx.multiply(cy).subtract(by.multiply(cx)))
                .add(bLift.multiply(cx.multiply(ay).subtract(cy.multiply(ax))))
                .add(cLift.multiply(ax.multiply(by).subtract(ay.multiply(bx)))).signum();
    }

    /** Returns the exact determinant sign for coordinates already represented without rounding.
     * Used for both the straight-line fallback and exact subdivided Bézier control polygons.
     * @param ax first point x
     * @param ay first point y
     * @param bx second point x
     * @param by second point y
     * @param cx third point x
     * @param cy third point y
     * @return sign of the oriented cross product
     * @see <a href="../../../../README.md#pointmathorientation">Developer tutorial: orientation</a>
     */
    static int orientation(BigDecimal ax, BigDecimal ay, BigDecimal bx, BigDecimal by,
                           BigDecimal cx, BigDecimal cy) {
        return bx.subtract(ax).multiply(cy.subtract(ay))
                .subtract(by.subtract(ay).multiply(cx.subtract(ax))).signum();
    }

    /** Compares finite coordinates, treating both signed zeros as the same location.
     * @param a first coordinate
     * @param b second coordinate
     * @return sign of their difference
     */
    private static int sign(double a, double b) { return a > b ? 1 : a < b ? -1 : 0; }

    /** Tests a point against the inclusive bounds of a segment already known to be collinear.
     * @param a start
     * @param b end
     * @param p candidate point
     * @return whether the point lies within both coordinate ranges
     */
    public static boolean withinSegmentBounds(Point a, Point b, Point p) {
        return p.x() >= Math.min(a.x(),b.x()) && p.x() <= Math.max(a.x(),b.x())
                && p.y() >= Math.min(a.y(),b.y()) && p.y() <= Math.max(a.y(),b.y());
    }

    /** Tests closed straight segments for intersection, including tangencies and overlaps.
     * @param a first start
     * @param b first end
     * @param c second start
     * @param d second end
     * @return true for any closed-set intersection
     */
    public static boolean segmentsIntersect(Point a, Point b, Point c, Point d) {
        int abC=orientation(a,b,c), abD=orientation(a,b,d), cdA=orientation(c,d,a), cdB=orientation(c,d,b);
        return abC*abD < 0 && cdA*cdB < 0
                || abC==0 && withinSegmentBounds(a,b,c) || abD==0 && withinSegmentBounds(a,b,d)
                || cdA==0 && withinSegmentBounds(c,d,a) || cdB==0 && withinSegmentBounds(c,d,b);
    }

    /** Interpolates coordinates at the given finite fraction, allowing extrapolation.
     * @param a first point of the geometric operation
     * @param b second point of the geometric operation
     * @param fraction finite interpolation parameter, with 0 at the first point and 1 at the second
     * @return interpolated or extrapolated point
     */
    public static Point interpolatePoint(Point a, Point b, double fraction) {
        return new Point(a.x() + (b.x() - a.x()) * fraction, a.y() + (b.y() - a.y()) * fraction);
    }

    /** Projects onto the closed line segment, clamping the projection fraction to [0,1]. A zero computed
     * squared segment length returns the start point.
     * @param point input point in the stated coordinate system
     * @param start start point of the segment
     * @param end end point of the segment
     * @return nearest point on the closed segment, including an endpoint if the projection falls outside
     */
    public static Point findClosestPointOnSegment(Point point, Point start, Point end) {
        double dx = end.x() - start.x(), dy = end.y() - start.y();
        double squaredLength = dx * dx + dy * dy;
        if (squaredLength == 0) return start;
        double fraction = ((point.x() - start.x()) * dx + (point.y() - start.y()) * dy) / squaredLength;
        return interpolatePoint(start, end, Math.clamp(fraction, 0, 1));
    }
}
