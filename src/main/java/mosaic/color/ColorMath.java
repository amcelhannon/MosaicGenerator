package mosaic.color;

/** Shared Euclidean color-distance arithmetic. */
public final class ColorMath {
    /** Utility class. */
    private ColorMath() {}

    /** Calculates squared length of a three-coordinate difference.
     * @param x first coordinate difference
     * @param y second coordinate difference
     * @param z third coordinate difference
     * @return squared Euclidean length
     */
    public static double squaredDistance(double x, double y, double z) { return x*x + y*y + z*z; }

}
