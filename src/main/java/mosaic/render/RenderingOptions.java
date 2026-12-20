package mosaic.render;

/** Output raster dimensions. A requested width preserves aspect ratio up to pixel rounding.
 * @param width requested positive output raster width in pixels
 */
public record RenderingOptions(int width) {
    /** Validates positive output width. */
    public RenderingOptions {
        if (width <= 0) throw new IllegalArgumentException("Rendering width must be positive");
    }
}
