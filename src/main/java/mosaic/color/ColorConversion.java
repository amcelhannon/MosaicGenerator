package mosaic.color;

/** Standard sRGB transfer functions (IEC 61966-2-1). */
public final class ColorConversion {
    /** sRGB encoded threshold for the linear transfer branch. */
    private static final double ENCODED_BREAKPOINT = 0.04045;
    /** Linear-light threshold for the inverse transfer branch. */
    private static final double LINEAR_BREAKPOINT = 0.0031308;
    /** Slope of the sRGB linear branch. */
    private static final double LINEAR_SLOPE = 12.92;
    /** Offset in the nonlinear sRGB transfer. */
    private static final double OFFSET = 0.055;
    /** Scale in the nonlinear sRGB transfer. */
    private static final double SCALE = 1.055;
    /** sRGB decoding power; inverse used during encoding. */
    private static final double EXPONENT = 2.4;
    /** Immutable lookup values for all 256 encoded channel levels. */
    private static final double[] LINEAR_CHANNELS = createLinearChannelTable();

    /** Utility class. */
    private ColorConversion() {}

    /** Decodes an unsigned eight-bit sRGB channel to linear-light intensity.
     * @param channel unsigned encoded sRGB channel in [0,255]
     * @return linear-light channel in [0,1]
     */
    public static double toLinear(int channel) {
        if (channel < 0 || channel > ARGB.MAX_CHANNEL) throw new IllegalArgumentException("Invalid sRGB channel");
        return LINEAR_CHANNELS[channel];
    }

    /** Clamps a finite linear-light intensity to [0,1], then encodes and quantizes it to eight-bit sRGB.
     * @param linear finite linear-light channel value, clamped to the unit interval
     * @return quantized encoded sRGB channel in [0,255]
     */
    public static int toSrgb(double linear) {
        if (!Double.isFinite(linear)) throw new IllegalArgumentException("Non-finite linear intensity");
        double value = Math.clamp(linear, 0, 1);
        return ARGB.quantize(value <= LINEAR_BREAKPOINT ? LINEAR_SLOPE * value
                : SCALE * Math.pow(value, 1 / EXPONENT) - OFFSET);
    }

    /** Precomputes the standard transfer function for all representable input channels.
     * @return 256 linear-light values indexed by encoded channel
     */
    private static double[] createLinearChannelTable() {
        double[] table = new double[ARGB.MAX_CHANNEL + 1];
        for (int channel = 0; channel < table.length; channel++) {
            double encoded = (double) channel / ARGB.MAX_CHANNEL;
            table[channel] = encoded <= ENCODED_BREAKPOINT ? encoded / LINEAR_SLOPE
                    : Math.pow((encoded + OFFSET) / SCALE, EXPONENT);
        }
        return table;
    }
}
