package mosaic.image;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import mosaic.model.DesignDomain;

/** Exact rational source-pixel coverage of integer rectangles on a full-source analysis lattice.
 * All overlap areas have the same denominator (lattice width times height). This avoids
 * rounding the transformed edges independently before measuring very small overlaps. */
final class LatticePixelCoverage {
    /** Original source width. */
    private final int sourceWidth;
    /** Original source height. */
    private final int sourceHeight;
    /** Analysis lattice width. */
    private final int width;
    /** Analysis lattice height. */
    private final int height;

    /** Creates the rational edge mapping.
     * @param image original raster
     * @param lattice selected analysis dimensions, not larger than source
     */
    LatticePixelCoverage(BufferedImage image, DesignDomain lattice) {
        sourceWidth = image.getWidth(); sourceHeight = image.getHeight();
        width = lattice.width(); height = lattice.height();
    }

    /** Returns the common denominator of all geometric overlap areas.
     * @return positive integer lattice area
     */
    long denominator() { return (long) width * height; }

    /** Receives a source pixel with its exact geometric area numerator. */
    @FunctionalInterface
    interface PixelConsumer {
        /** Accepts one positive overlap.
         * @param argb encoded source pixel
         * @param numerator positive overlap numerator over the common area denominator
         */
        void accept(int argb, long numerator);
    }

    /** Visits original pixels with exact integer overlap numerators.
     * @param image original source of the mapped dimensions
     * @param region validated nonempty integer rectangle on the analysis lattice
     * @param consumer destination of pixel contributions
     */
    void forEachPixel(BufferedImage image, Rectangle region, PixelConsumer consumer) {
        long left=(long)region.x*sourceWidth, right=(long)(region.x+region.width)*sourceWidth;
        long top=(long)region.y*sourceHeight, bottom=(long)(region.y+region.height)*sourceHeight;
        // Products of two positive int dimensions fit in long. Ceil division avoids a rounded edge.
        int firstX=(int)(left/width), endX=(int)((right-1)/width+1);
        int firstY=(int)(top/height), endY=(int)((bottom-1)/height+1);
        for (int y=firstY;y<endY;y++) {
            long dy=Math.min(bottom,(y+1L)*height)-Math.max(top,(long)y*height);
            for (int x=firstX;x<endX;x++) {
                long dx=Math.min(right,(x+1L)*width)-Math.max(left,(long)x*width);
                consumer.accept(image.getRGB(x,y),dx*dy);
            }
        }
    }
}
