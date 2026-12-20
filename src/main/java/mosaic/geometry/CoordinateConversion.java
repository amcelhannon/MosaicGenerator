package mosaic.geometry;

import java.awt.geom.AffineTransform;
import mosaic.model.SourceTransformation;
import mosaic.model.DesignDomain;
import mosaic.model.Point;

/** Converts reference pixel-edge and axis-relative positions to and from uniform geometry units; also creates source and raster transforms. */
public final class CoordinateConversion {
    /** Utility class. */
    private CoordinateConversion() {}

    /** Converts reference-domain pixel-edge coordinates to a uniformly scaled point.
     * @param domain reference design dimensions and normalized-coordinate convention
     * @param x horizontal reference pixel-edge coordinate
     * @param y vertical reference pixel-edge coordinate
     * @return point in uniformly normalized design units
     * @see <a href="../../../../README.md#coordinateconversionfromreferencepixels">Developer tutorial: CoordinateConversion.fromReferencePixels</a>
     */
    public static Point fromReferencePixels(DesignDomain domain, double x, double y) {
        return new Point(x / domain.coordinateScale(), y / domain.coordinateScale());
    }

    /** Converts width- and height-relative coordinates without requiring the caller to know the longer side.
     * @param domain reference design dimensions and normalized-coordinate convention
     * @param x horizontal fraction of the corresponding domain dimension
     * @param y vertical fraction of the corresponding domain dimension
     * @return point in uniformly normalized design units
     */
    public static Point fromRelativePosition(DesignDomain domain, double x, double y) {
        return new Point(x * domain.geometryWidth(), y * domain.geometryHeight());
    }

    /** Converts a geometry point to reference-domain pixel-edge coordinates, not necessarily original source pixels.
     * @param domain reference design dimensions and normalized-coordinate convention
     * @param point point in uniformly normalized design coordinates
     * @return point in reference pixel-edge coordinates
     * @see <a href="../../../../README.md#coordinateconversiontoreferencepixels">Developer tutorial: CoordinateConversion.toReferencePixels</a>
     */
    public static Point toReferencePixels(DesignDomain domain, Point point) {
        return new Point(point.x() * domain.coordinateScale(), point.y() * domain.coordinateScale());
    }

    /** Converts a geometry point to width- and height-relative coordinates.
     * @param domain reference design dimensions and normalized-coordinate convention
     * @param point point in uniformly normalized design coordinates
     * @return point expressed as independent fractions of domain width and height
     */
    public static Point toRelativePosition(DesignDomain domain, Point point) {
        return new Point(point.x() / domain.geometryWidth(), point.y() / domain.geometryHeight());
    }
    /** Maps normalized geometry to the requested raster dimensions, independent of analysis size.
     * @param domain reference design dimensions and normalized-coordinate convention
     * @param width positive width in pixels
     * @param height positive height in pixels
     * @return new transform mapping uniform geometry units to target pixel edges
     */
    public static AffineTransform createRasterTransform(DesignDomain domain, int width, int height) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("Invalid raster dimensions");
        return AffineTransform.getScaleInstance(width / domain.geometryWidth(), height / domain.geometryHeight());
    }

    /** Maps normalized geometry directly to the original crop's pixel edges.
     * @param source immutable original-source crop and reference domain mapping
     * @return new transform mapping geometry directly to original source pixel edges
     * @see <a href="../../../../README.md#coordinateconversioncreatesourcetransform">Developer tutorial: createSourceTransform</a>
     */
    public static AffineTransform createSourceTransform(SourceTransformation source) {
        AffineTransform transform = AffineTransform.getTranslateInstance(source.cropX(), source.cropY());
        transform.concatenate(createRasterTransform(source.domain(), source.cropWidth(), source.cropHeight()));
        return transform;
    }

}
