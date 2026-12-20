package mosaic.model;

/** Finite point in the design's uniformly scaled geometric coordinate system.
 * @param x finite horizontal coordinate in normalized geometry units
 * @param y finite vertical coordinate in normalized geometry units
 */
public record Point(double x, double y) {
    /** Rejects non-finite coordinates. */
    public Point {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException("Point coordinates must be finite");
        }
        // Negative and positive zero are the same geometric coordinate.
        if (x == 0) x = 0;
        if (y == 0) y = 0;
    }
}
