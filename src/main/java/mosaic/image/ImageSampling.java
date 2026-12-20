package mosaic.image;

import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.TreeMap;
import mosaic.geometry.AreaMath;
import mosaic.geometry.CoordinateConversion;
import mosaic.geometry.PiecePathBuilder;
import mosaic.model.*;

/** Source-pixel sampling by covered pixel area, treating each source pixel as a constant color
 * over its unit square. Axis-aligned rectangles use analytic overlaps; general paths use native
 * area intersection and an integrated contour area for curved boundary pixels. Both accumulate
 * the same visible-coverage-weighted Oklab moments. The color metric is not a validated
 * model of human visual similarity. The caller must not modify the raster during sampling.
 */
public final class ImageSampling {
    /** Existing four-ULP allowance for rounding a rectangle edge at the source-raster scale.
     * This is a numerical input-validation allowance, not an image resampling or physical tolerance.
     */
    private static final int RECTANGLE_EDGE_ROUNDOFF_ULPS = 4;
    /** Utility class. */
    private ImageSampling() {}

    /** Returns the perceptual representative display color of an integer source rectangle.
     * @param image source raster, read without modification
     * @param rectangle rectangle in original pixel-edge coordinates; must lie within the image
     * @return packed straight-alpha representative color
     */
    public static int sampleMean(BufferedImage image, Rectangle rectangle) {
        return collectRectangleStatistics(image, rectangle).toDisplayArgb();
    }

    /** Collects moments with analytic fractional area weights for an axis-aligned rectangle, subject to floating-point roundoff.
     * The rectangle must be finite, have positive dimensions and lie within the source, allowing four ulps of edge roundoff.
     * @param image source raster, read without modification
     * @param rectangle rectangle in original pixel-edge coordinates; must lie within the image
     * @return new accumulator containing fractional-coverage-weighted color moments
     * @throws IllegalArgumentException if the rectangle is nonpositive, non-finite or outside the allowed edge tolerance
     * @see <a href="../../../../README.md#imagesamplingcollectrectanglestatistics">Developer tutorial: collectRectangleStatistics</a>
     */
    public static ColorMomentAccumulator collectRectangleStatistics(BufferedImage image, Rectangle2D rectangle) {
        double left = rectangle.getMinX();
        double top = rectangle.getMinY();
        double right = rectangle.getMaxX();
        double bottom = rectangle.getMaxY();
        double tolerance = RECTANGLE_EDGE_ROUNDOFF_ULPS * Math.ulp((double) Math.max(image.getWidth(), image.getHeight()));
        if (!(right > left && bottom > top && left >= -tolerance && top >= -tolerance
                && right <= image.getWidth() + tolerance && bottom <= image.getHeight() + tolerance)) {
            throw new IllegalArgumentException("Sample rectangle outside source");
        }
        left = Math.max(0, left);
        top = Math.max(0, top);
        right = Math.min(image.getWidth(), right);
        bottom = Math.min(image.getHeight(), bottom);
        ColorMomentAccumulator accumulator = new ColorMomentAccumulator();
        if (right <= left || bottom <= top) return accumulator;
        for (int y = (int) Math.floor(top); y < Math.ceil(bottom); y++) {
            double verticalCoverage = Math.min(bottom, y + 1.0) - Math.max(top, y);
            for (int x = (int) Math.floor(left); x < Math.ceil(right); x++) {
                double horizontalCoverage = Math.min(right, x + 1.0) - Math.max(left, x);
                accumulator.addPixel(image.getRGB(x, y), horizontalCoverage * verticalCoverage);
            }
        }
        return accumulator;
    }

    /** Samples a filled path in original pixel coordinates using fractional coverage and the path's winding rule.
     * @param image source raster, read without modification
     * @param path path in original source pixel-edge coordinates, including holes
     * @return packed straight-alpha representative color
     */
    public static int sampleMean(BufferedImage image, Path2D path) {
        return collectColorStatistics(image, path).toDisplayArgb();
    }

    /** Collects moments weighted by the area of each pixel square inside the filled path.
     * The path is clipped to the image; its winding rule determines the filled area, including
     * holes. Whole interior and exterior blocks bypass per-pixel geometric tests. Only unit squares that cannot be classified as wholly inside or outside
     * require intersection-area calculation.
     * Native contours are integrated analytically, subject to floating-point roundoff and native clipping accuracy.
     * @param image source raster, read without modification
     * @param path finite path in original source pixel-edge coordinates; open subpaths are implicitly closed by Area
     * @return new accumulator of fractional geometric coverage and opacity-weighted color moments
     */
    public static ColorMomentAccumulator collectColorStatistics(BufferedImage image, Path2D path) {
        Area region = new Area(path);
        Rectangle bounds = region.getBounds().intersection(new Rectangle(image.getWidth(), image.getHeight()));
        ColorMomentAccumulator accumulator = new ColorMomentAccumulator();
        if (bounds.isEmpty()) return accumulator;
        if (region.isRectangular()) {
            Rectangle2D clipped = region.getBounds2D().createIntersection(bounds);
            if (!clipped.isEmpty()) return collectRectangleStatistics(image, clipped);
            return accumulator;
        }
        collectRegionBlock(image, region, bounds.x, bounds.y, bounds.width, bounds.height, accumulator);
        return accumulator;
    }

    /** Classifies a rectangular block against a filled path before visiting its pixels. Fully
     * contained blocks contribute every pixel at weight one; disjoint blocks contribute nothing.
     * Mixed blocks are split along their longer integer axis until reaching unit pixels. This
     * avoids repeated geometric tests for large homogeneous interior or exterior areas without
     * replacing the boundary-pixel intersection calculation with a coarser sample. Accumulation order is deterministic but can
     * differ from a row-major rectangle scan, with corresponding floating-point roundoff.
     * @param image source raster, read without modification
     * @param region filled region in original pixel coordinates, not mutated
     * @param left left pixel edge of a block inside the source
     * @param top top pixel edge of the block
     * @param width positive block width in pixels
     * @param height positive block height in pixels
     * @param accumulator destination color moments, updated in place
     */
    private static void collectRegionBlock(BufferedImage image, Area region, int left, int top,
                                            int width, int height, ColorMomentAccumulator accumulator) {
        if (region.contains(left, top, width, height)) {
            for (int y = top; y < top + height; y++) {
                for (int x = left; x < left + width; x++) {
                    accumulator.addPixel(image.getRGB(x, y));
                }
            }
            return;
        }
        if (!region.intersects(left, top, width, height)) return;
        if (width == 1 && height == 1) {
            double coverage = Math.min(1, AreaMath.calculatePixelCoverage(region, left, top));
            if (coverage > 0) accumulator.addPixel(image.getRGB(left, top), coverage);
        } else if (width >= height) {
            int firstWidth = width / 2;
            collectRegionBlock(image, region, left, top, firstWidth, height, accumulator);
            collectRegionBlock(image, region, left + firstWidth, top, width - firstWidth, height, accumulator);
        } else {
            int firstHeight = height / 2;
            collectRegionBlock(image, region, left, top, width, firstHeight, accumulator);
            collectRegionBlock(image, region, left, top + firstHeight, width, height - firstHeight, accumulator);
        }
    }

    /** Collects unquantized moments for a specified piece through its original-source mapping.
     * Use this contract for catalog matching or constrained scoring; the design also retains the sampled mean independently of any override.
     * @param image unchanged original source
     * @param geometry validated partition or implicit grid
     * @param source original-source mapping for the geometry
     * @param pieceId existing piece ID
     * @return original-source geometric and visible moments
     */
    public static ColorMomentAccumulator collectPieceStatistics(BufferedImage image, MosaicGeometry geometry,
                                                                         SourceTransformation source,int pieceId) {
        source.validateSource(image);
        if (!source.domain().equals(geometry.domain())) throw new IllegalArgumentException("Source mapping domain mismatch");
        return switch (geometry) {
            case TileGrid grid -> {
                if (pieceId<=0||pieceId>grid.pieceCount()) throw new IllegalArgumentException("Unknown piece "+pieceId);
                int index=pieceId-1;
                yield collectRectangleStatistics(image,source.toSourceBounds(grid.tileBounds(index/grid.columns(),index%grid.columns())));
            }
            case PieceGeometry pieces -> {
                Piece piece=pieces.pieces().get(pieceId);
                if(piece==null)throw new IllegalArgumentException("Unknown piece "+pieceId);
                var path=PiecePathBuilder.createPiecePath(pieces,piece);
                path.transform(CoordinateConversion.createSourceTransform(source));
                yield collectColorStatistics(image,path);
            }
        };
    }

    /** Samples an untransformed original source with matching reference dimensions.
     * @param image source raster, read without modification
     * @param geometry geometry snapshot defining piece IDs, domain and topology
     * @return new design with the supplied geometry, source mapping and fresh unrestricted representative colors
     * @throws IllegalArgumentException if source dimensions or reference domain do not match
     */
    public static MosaicDesign sampleDesign(BufferedImage image, MosaicGeometry geometry) {
        return sampleDesign(image, geometry, SourceTransformation.identity(geometry.domain()));
    }

    /** Samples the original source through a retained mapping, creating fresh assignments.
     * @param image source raster, read without modification
     * @param geometry geometry snapshot defining piece IDs, domain and topology
     * @param source mapping from the reference domain to the original image crop
     * @return new design with the supplied geometry, source mapping and fresh unrestricted representative colors
     * @throws IllegalArgumentException if source dimensions or reference domain do not match
     */
    public static MosaicDesign sampleDesign(BufferedImage image, MosaicGeometry geometry, SourceTransformation source) {
        source.validateSource(image);
        if (!source.domain().equals(geometry.domain())) throw new IllegalArgumentException("Source mapping domain mismatch");
        Map<Integer, PieceAssignment> assignments = new TreeMap<>();
        geometry.pieceIds().forEach(id -> assignments.put(id,
                PieceAssignment.sampled(collectPieceStatistics(image,geometry,source,id).calculateRepresentativeColor())));
        return new MosaicDesign(geometry, source, assignments);
    }
    /** Refreshes representative colors from the original source without changing geometry or overrides.
     * @param image compatible original-source raster
     * @param design caller-owned design, not mutated
     * @return detached design with fresh samples and previous explicit overrides
     * @throws IllegalArgumentException if source dimensions are incompatible
     * @see <a href="../../../../README.md#imagesamplingresampledesign">Developer tutorial: ImageSampling.resampleDesign</a>
     */
    public static MosaicDesign resampleDesign(BufferedImage image, MosaicDesign design) {
        MosaicDesign sampled = sampleDesign(image, design.geometry(), design.sourceTransformation());
        Map<Integer, PieceAssignment> assignments = new TreeMap<>();
        sampled.getAssignments().forEach((id, assignment) -> assignments.put(id,
                design.getAssignment(id).withRepresentativeColor(assignment.representativeColor())));
        sampled.setAssignments(assignments);
        return sampled;
    }

}
