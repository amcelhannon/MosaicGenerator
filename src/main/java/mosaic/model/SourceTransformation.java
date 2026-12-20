package mosaic.model;

import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** Immutable original-pixel crop and destination domain. A fit changes the coordinate mapping,
 * not the original image, which is not retained by this record. Pixel-edge coordinates are used throughout.
 * @param sourceWidth positive original source width in pixels
 * @param sourceHeight positive original source height in pixels
 * @param cropX left pixel edge of the crop in the original image
 * @param cropY top pixel edge of the crop in the original image
 * @param cropWidth positive width of the represented original-source crop in pixels
 * @param cropHeight positive height of the represented original-source crop in pixels
 * @param domain reference destination domain represented by the original crop
 */
public record SourceTransformation(int sourceWidth, int sourceHeight, int cropX, int cropY,
                                   int cropWidth, int cropHeight, DesignDomain domain) {
    /** Requires a positive crop contained in the original image and a non-null domain. */
    public SourceTransformation {
        java.util.Objects.requireNonNull(domain, "domain");
        if (sourceWidth <= 0 || sourceHeight <= 0 || cropX < 0 || cropY < 0 || cropWidth <= 0 || cropHeight <= 0
                || (long) cropX + cropWidth > sourceWidth || (long) cropY + cropHeight > sourceHeight) {
            throw new IllegalArgumentException("Invalid original-source crop");
        }
    }

    /** Maps a domain to an original image of identical dimensions.
     * @param domain reference destination domain represented by the original crop
     * @return source mapping covering the entire identical-size original image
     */
    public static SourceTransformation identity(DesignDomain domain) {
        return new SourceTransformation(domain.width(), domain.height(), 0, 0, domain.width(), domain.height(), domain);
    }

    /** Checks dimensions only, not image identity or content. A same-size replacement image is permitted.
     * @param image source raster, read without modification
     */
    public void validateSource(BufferedImage image) {
        if (image.getWidth() != sourceWidth || image.getHeight() != sourceHeight) {
            throw new IllegalArgumentException("Original source dimensions mismatch");
        }
    }

    /** Maps reference-domain pixel edges back to the original source, including fractional edges.
     * Does not clamp or validate the input rectangle against the domain.
     * @param bounds rectangle in the reference domain, measured at pixel edges
     * @return new rectangle in original pixel-edge coordinates
     */
    public Rectangle2D.Double toSourceBounds(Rectangle2D bounds) {
        double scaleX = (double) cropWidth / domain.width();
        double scaleY = (double) cropHeight / domain.height();
        double left = cropX + bounds.getMinX() * scaleX;
        double top = cropY + bounds.getMinY() * scaleY;
        double right = cropX + bounds.getMaxX() * scaleX;
        double bottom = cropY + bounds.getMaxY() * scaleY;
        return new Rectangle2D.Double(left, top, right - left, bottom - top);
    }
}
