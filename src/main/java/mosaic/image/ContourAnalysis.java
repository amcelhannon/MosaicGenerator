package mosaic.image;

import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import mosaic.geometry.CoordinateConversion;
import mosaic.model.Point;
import mosaic.model.RepresentativeColor;
import mosaic.model.SourceTransformation;

/** Shared visible-color contrast and original-source subpixel probes for generation and refinement. */
public final class ContourAnalysis {
    /** Source raster, read-only during analysis. */
    private final BufferedImage image;
    /** Crop and geometry mapping. */
    private final SourceTransformation source;
    /** Maps geometry to source pixel-edge coordinates. */
    private final AffineTransform transform;

    /** Prepares a source-coordinate probe.
     * @param image original source
     * @param source mapping of the analyzed geometry
     * @throws IllegalArgumentException for inconsistent source dimensions
     */
    public ContourAnalysis(BufferedImage image, SourceTransformation source) {
        source.validateSource(image);
        this.image=image; this.source=source;
        transform=CoordinateConversion.createSourceTransform(source);
    }

    /** Measures visible contrast, excluding hidden RGB. This is a contour cue, not a reconstruction objective.
     * @param first one sampled representative
     * @param second adjacent representative
     * @return jointly visible Oklab distance
     * @see <a href="../../../../README.md#contouranalysiscalculatecontrast">Developer tutorial: common visible contrast</a>
     */
    public static double calculateContrast(RepresentativeColor first, RepresentativeColor second) {
        return first.color()==null||second.color()==null?0:
                Math.min(first.opacity(),second.opacity())*Math.sqrt(first.color().squaredDistance(second.color()));
    }

    /** Computes a minimum geometry-space radius corresponding to a source pixel radius.
     * @param pixels source radius
     * @return geometry-space radius along the less densely sampled axis
     */
    public double calculateProbeRadius(double pixels) {
        return pixels/Math.min(transform.getScaleX(),transform.getScaleY());
    }

    /** Bilinearly samples visible color on the original pixel-center lattice, clamped to the mapped crop.
     * @param point geometry position
     * @return unquantized local representative
     * @see <a href="../../../../README.md#contouranalysissample">Developer tutorial: source probe</a>
     */
    public RepresentativeColor sample(Point point) {
        Point2D q=transform.transform(new Point2D.Double(point.x(),point.y()),null);
        double x=Math.clamp(q.getX()-.5,source.cropX(),source.cropX()+source.cropWidth()-1);
        double y=Math.clamp(q.getY()-.5,source.cropY(),source.cropY()+source.cropHeight()-1);
        int ix=(int)x,iy=(int)y,rx=Math.min(ix+1,source.cropX()+source.cropWidth()-1),by=Math.min(iy+1,source.cropY()+source.cropHeight()-1);
        double dx=x-ix,dy=y-iy;
        // Interpolate coverage and visible color together, rather than encoded RGB or hidden transparent color.
        var moment=new ColorMomentAccumulator();
        moment.addPixel(image.getRGB(ix,iy),(1-dx)*(1-dy)); moment.addPixel(image.getRGB(rx,iy),dx*(1-dy));
        moment.addPixel(image.getRGB(ix,by),(1-dx)*dy); moment.addPixel(image.getRGB(rx,by),dx*dy);
        return moment.calculateRepresentativeColor();
    }
}
