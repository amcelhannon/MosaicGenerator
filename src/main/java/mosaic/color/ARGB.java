package mosaic.color;

/** Packed 8-bit straight-alpha ARGB channels as specified by Java ColorModel. */
public final class ARGB {
    /** Largest unsigned 8-bit channel value. */
    public static final int MAX_CHANNEL = 255;
    /** Mask selecting the lowest eight bits. */
    private static final int CHANNEL_MASK = 0xff;
    /** Bit offset of alpha in Java straight ARGB. */
    private static final int ALPHA_SHIFT = 24;
    /** Bit offset of red. */
    private static final int RED_SHIFT = 16;
    /** Bit offset of green. */
    private static final int GREEN_SHIFT = 8;

    /** Utility class. */
    private ARGB() {}

    /** Extracts unsigned alpha.
     * @param argb packed straight-alpha ARGB pixel
     * @return unsigned alpha channel in [0,255]
     */
    public static int alpha(int argb) { return argb >>> ALPHA_SHIFT; }
    /** Extracts unsigned red.
     * @param argb packed straight-alpha ARGB pixel
     * @return unsigned encoded red channel in [0,255]
     */
    public static int red(int argb) { return (argb >>> RED_SHIFT) & CHANNEL_MASK; }
    /** Extracts unsigned green.
     * @param argb packed straight-alpha ARGB pixel
     * @return unsigned encoded green channel in [0,255]
     */
    public static int green(int argb) { return (argb >>> GREEN_SHIFT) & CHANNEL_MASK; }
    /** Extracts unsigned blue.
     * @param argb packed straight-alpha ARGB pixel
     * @return unsigned encoded blue channel in [0,255]
     */
    public static int blue(int argb) { return argb & CHANNEL_MASK; }

    /** Returns the encoded RGB code with alpha removed.
     * @param argb straight-alpha pixel
     * @return unsigned 24-bit RGB code
     */
    public static int rgb(int argb) { return argb & ((1 << ALPHA_SHIFT) - 1); }

    /** Packs validated unsigned channels; never silently wraps out-of-range input.
     * @param alpha unsigned opacity channel in [0,255]
     * @param red unsigned encoded red channel in [0,255]
     * @param green unsigned encoded green channel in [0,255]
     * @param blue unsigned encoded blue channel in [0,255]
     * @return packed straight-alpha ARGB value
     * @throws IllegalArgumentException if any channel is outside [0, 255]
     */
    public static int pack(int alpha, int red, int green, int blue) {
        validateChannel(alpha); validateChannel(red); validateChannel(green); validateChannel(blue);
        return (alpha << ALPHA_SHIFT) | (red << RED_SHIFT) | (green << GREEN_SHIFT) | blue;
    }

    /** Converts a finite unit value to its nearest bounded eight-bit representation.
     * @param value finite normalized channel value before clamping and quantization
     * @return nearest unsigned 8-bit value after clamping
     * @throws IllegalArgumentException if the value is nonfinite
     */
    public static int quantize(double value) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite channel");
        return (int) Math.round(Math.clamp(value, 0, 1) * MAX_CHANNEL);
    }

    /** Rejects channels outside the unsigned byte range.
     * @param channel unsigned alpha or encoded RGB channel in [0,255]
     */
    private static void validateChannel(int channel) {
        if (channel < 0 || channel > MAX_CHANNEL) throw new IllegalArgumentException("Invalid channel: " + channel);
    }
}
