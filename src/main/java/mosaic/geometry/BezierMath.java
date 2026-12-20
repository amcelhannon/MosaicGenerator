package mosaic.geometry;

import mosaic.model.CurveSegment;
import mosaic.model.Point;

/** Bézier evaluation using successive linear interpolation (de Casteljau construction).
 * Independent implementation of the named mathematical construction; historical source not established.
 * See the root README.md (mathematical provenance).
 */
public final class BezierMath {
    /** Utility class. */
    private BezierMath() {}

    /** Evaluates a line, quadratic or cubic segment for a parameter in [0,1].
     * @param start start point of the segment
     * @param segment line, quadratic or cubic segment without duplicated endpoints
     * @param end end point of the segment
     * @param t curve parameter from 0 at start to 1 at end
     * @return point on the supplied segment at the specified parameter
     */
    public static Point evaluatePoint(Point start, CurveSegment segment, Point end, double t) {
        if (!(t >= 0 && t <= 1)) throw new IllegalArgumentException("Curve parameter must be in [0,1]");
        if (t == 0) return start;
        if (t == 1) return end;
        return switch (segment) {
            case CurveSegment.Line ignored -> PointMath.interpolatePoint(start, end, t);
            case CurveSegment.Quadratic quadratic -> evaluateQuadratic(start, quadratic.control(), end, t);
            case CurveSegment.Cubic cubic -> PointMath.interpolatePoint(
                    evaluateQuadratic(start, cubic.firstControl(), cubic.secondControl(), t),
                    evaluateQuadratic(cubic.firstControl(), cubic.secondControl(), end, t), t);
        };
    }

    /** Evaluates a quadratic by interpolating two adjacent control-polygon edges, then their results.
     * @param a quadratic start point
     * @param b quadratic control point
     * @param c quadratic endpoint
     * @param t curve parameter from 0 at start to 1 at end
     * @return quadratic curve position after two levels of affine interpolation
     */
    private static Point evaluateQuadratic(Point a, Point b, Point c, double t) {
        return PointMath.interpolatePoint(PointMath.interpolatePoint(a, b, t), PointMath.interpolatePoint(b, c, t), t);
    }

    /** Reverses control order for traversal from the original endpoint back to the start.
     * @param segment line, quadratic or cubic segment without duplicated endpoints
     * @return same segment locus with its control sequence reversed where needed
     */
    public static CurveSegment reverseSegment(CurveSegment segment) {
        return switch (segment) {
            case CurveSegment.Line line -> line;
            case CurveSegment.Quadratic quadratic -> quadratic;
            case CurveSegment.Cubic cubic -> new CurveSegment.Cubic(cubic.secondControl(), cubic.firstControl());
        };
    }
}
