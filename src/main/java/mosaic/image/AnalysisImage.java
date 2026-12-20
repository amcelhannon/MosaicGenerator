package mosaic.image;

import java.awt.image.BufferedImage;
import mosaic.model.DesignDomain;

/** Selects the explicitly requested analysis lattice without constructing a resampled image. */
public final class AnalysisImage {
    /** Utility class. */
    private AnalysisImage() {}

    /** Selects a lattice preserving source aspect ratio up to integer rounding; zero means full resolution.
     * @param original original caller-owned raster, read without modification
     * @param limit maximum analysis side in pixels, or zero for original dimensions
     * @return selected positive analysis dimensions; full size when no reduction is requested
     */
    public static DesignDomain calculateAnalysisDomain(BufferedImage original, int limit) {
        if (limit < 0) throw new IllegalArgumentException("Negative analysis dimension limit");
        int longest = Math.max(original.getWidth(), original.getHeight());
        int width = original.getWidth();
        int height = original.getHeight();
        if (limit > 0 && limit < longest) {
            width = Math.max(1, (int) Math.round((double) width * limit / longest));
            height = Math.max(1, (int) Math.round((double) height * limit / longest));
        }
        return new DesignDomain(width, height);
    }

}
