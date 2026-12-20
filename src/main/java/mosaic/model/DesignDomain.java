package mosaic.model;

/** Reference design dimensions, independent of original source, analysis and output raster sizes.
 * @param width positive width of the reference design in pixels
 * @param height positive height of the reference design in pixels
 */
public record DesignDomain(int width, int height) {
    /** Validates positive reference dimensions. */
    public DesignDomain {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Design dimensions must be positive");
        }
    }

    /** Returns the uniform coordinate scale derived from the larger reference dimension.
     * @return larger reference dimension in pixels
     */
    public int coordinateScale() { return Math.max(width, height); }

    /** Returns the width in internal geometric units.
     * @return reference width divided by the uniform coordinate scale
     */
    public double geometryWidth() { return (double) width / coordinateScale(); }

    /** Returns the height in internal geometric units.
     * @return reference height divided by the uniform coordinate scale
     */
    public double geometryHeight() { return (double) height / coordinateScale(); }
}
