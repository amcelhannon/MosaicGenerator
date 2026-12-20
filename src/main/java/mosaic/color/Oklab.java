package mosaic.color;

/** Unquantized, numerically representable Oklab coordinates (not limited to the display gamut). Conversion matrices are Björn Ottosson's published
 * 2021-01-25 linear sRGB/Oklab matrices: https://bottosson.github.io/posts/oklab/ .
 * @param lightness perceptual lightness
 * @param a red-green opponent coordinate
 * @param b yellow-blue opponent coordinate
 */
public record Oklab(double lightness, double a, double b) {
    /** Strict upper bound on the absolute row sums of the published inverse opponent matrix. */
    private static final double INVERSE_OPPONENT_ROW_BOUND = 3;
    /** Strict upper bound on the absolute row sums of the published inverse linear-RGB matrix. */
    private static final double INVERSE_RGB_ROW_BOUND = 8;
    /** Numerical headroom for rounding in the inverse transform; not a perceptual or gamut limit. */
    private static final double OVERFLOW_HEADROOM = 2;
    /** Uniform coordinate bound derived from the inverse matrix row bounds and cubing.
     * The bound also leaves ample headroom for squared distances between any two accepted colors.
     */
    private static final double MAX_COORDINATE = Math.cbrt(Double.MAX_VALUE / OVERFLOW_HEADROOM
            / INVERSE_RGB_ROW_BOUND) / INVERSE_OPPONENT_ROW_BOUND;

    /** Rejects coordinates outside the conservative binary64 representability domain.
     * For maximum absolute coordinate M, each inverse opponent value is bounded by 3M and
     * each linear RGB channel by 8(3M)^3. The chosen bound leaves a factor of two for rounding.
     * Pairwise squared distance is at most 12M^2, far below binary64 overflow. No gamut clamp
     * or perceptual restriction is applied to accepted coordinates.
     * @throws IllegalArgumentException if a coordinate is non-finite or exceeds the numerical bound
     * @see <a href="../../../../README.md#oklab-numerical-representability">Developer tutorial: Oklab numerical representability</a>
     */
    public Oklab {
        if (!Double.isFinite(lightness) || !Double.isFinite(a) || !Double.isFinite(b)) {
            throw new IllegalArgumentException("Non-finite Oklab coordinate");
        }
        if (Math.max(Math.abs(lightness), Math.max(Math.abs(a), Math.abs(b))) > MAX_COORDINATE) {
            throw new IllegalArgumentException("Oklab coordinate exceeds numerical representability bound");
        }
    }

    /** Decodes RGB independently of opacity.
     * @param argb encoded straight-alpha pixel
     * @return unquantized perceptual coordinates
     */
    public static Oklab fromArgb(int argb) {
        double r = ColorConversion.toLinear(ARGB.red(argb));
        double g = ColorConversion.toLinear(ARGB.green(argb));
        double b = ColorConversion.toLinear(ARGB.blue(argb));
        // Published linear RGB -> LMS matrix, component-wise cube root, then LMS -> Oklab.
        double l = Math.cbrt(0.4122214708*r + 0.5363325363*g + 0.0514459929*b);
        double m = Math.cbrt(0.2119034982*r + 0.6806995451*g + 0.1073969566*b);
        double s = Math.cbrt(0.0883024619*r + 0.2817188376*g + 0.6299787005*b);
        return new Oklab(0.2104542553*l + 0.7936177850*m - 0.0040720468*s,
                1.9779984951*l - 2.4285922050*m + 0.4505937099*s,
                0.0259040371*l + 0.7827717662*m - 0.8086757660*s);
    }

    /** Converts to linear sRGB without clipping; values can lie outside the display gamut.
     * @return red, green and blue linear intensities
     */
    public double[] toLinearRgb() {
        double l = cube(lightness + 0.3963377774*a + 0.2158037573*b);
        double m = cube(lightness - 0.1055613458*a - 0.0638541728*b);
        double s = cube(lightness - 0.0894841775*a - 1.2914855480*b);
        return new double[]{4.0767416621*l - 3.3077115913*m + 0.2309699292*s,
                -1.2684380046*l + 2.6097574011*m - 0.3413193965*s,
                -0.0041960863*l - 0.7034186147*m + 1.7076147010*s};
    }

    /** Cubes an LMS coordinate.
     * @param value coordinate after inverse opponent transform
     * @return cubed coordinate
     */
    private static double cube(double value) { return value * value * value; }

    /** Encodes display output using the existing bounded sRGB channel conversion.
     * Clipping is not an optimal perceptual gamut projection and never changes the stored mean.
     * @param alpha normalized opacity
     * @return encoded straight-alpha display pixel
     */
    public int toArgb(double alpha) {
        int opacity = ARGB.quantize(alpha);
        if (opacity == 0) return 0;
        double[] rgb = toLinearRgb();
        return ARGB.pack(opacity, ColorConversion.toSrgb(rgb[0]), ColorConversion.toSrgb(rgb[1]), ColorConversion.toSrgb(rgb[2]));
    }

    /** Measures squared Euclidean distance in the selected perceptual coordinate system.
     * @param other comparison color
     * @return squared Oklab distance
     */
    public double squaredDistance(Oklab other) {
        return ColorMath.squaredDistance(lightness-other.lightness, a-other.a, b-other.b);
    }
}
