package mosaic.model;

/** Segment shape; endpoints are supplied by the enclosing boundary, not duplicated here. */
public sealed interface CurveSegment permits CurveSegment.Line, CurveSegment.Quadratic, CurveSegment.Cubic {
    /** Straight segment between the supplied endpoints. */
    record Line() implements CurveSegment {}

    /** Quadratic segment with one control point.
     * @param control quadratic control point in geometry units
     */
    record Quadratic(Point control) implements CurveSegment {
        /** Requires a finite control point. */
        public Quadratic { java.util.Objects.requireNonNull(control, "control"); }
    }

    /** Cubic segment with two controls in forward traversal order.
     * @param firstControl first cubic control point in forward traversal order
     * @param secondControl second cubic control point in forward traversal order
     */
    record Cubic(Point firstControl, Point secondControl) implements CurveSegment {
        /** Requires both control points. */
        public Cubic {
            java.util.Objects.requireNonNull(firstControl, "firstControl");
            java.util.Objects.requireNonNull(secondControl, "secondControl");
        }
    }
}
