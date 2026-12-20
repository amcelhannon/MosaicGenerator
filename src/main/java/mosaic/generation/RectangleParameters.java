package mosaic.generation;

/** Target rectangle count and minimum side length in source pixels.
 * @param targetPieces positive desired piece count; generation may terminate earlier
 * @param minimumSidePixels minimum side length in original reference pixels
 */
public record RectangleParameters(int targetPieces, int minimumSidePixels) {
    /** Validates positive settings; the target is not a guarantee. */
    public RectangleParameters {
        if (targetPieces < 1 || minimumSidePixels < 1) throw new IllegalArgumentException("Rectangle settings must be positive");
    }
}
