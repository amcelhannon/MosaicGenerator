package mosaic.render;

import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import mosaic.color.ARGB;
import mosaic.color.ColorConversion;
import mosaic.geometry.AreaMath;
import mosaic.geometry.CoordinateConversion;
import mosaic.geometry.GeometryValidation;
import mosaic.geometry.PiecePathBuilder;
import mosaic.model.*;

/** Area-weighted rasterization of disjoint pieces; visible colors blend in premultiplied linear light. */
public final class MosaicRenderer {
    /** Roundoff allowance in coordinate ulps per contribution; a diagnostic limit, not a fabrication tolerance.
     * Native Area clipping is not formally bounded by this allowance. Larger discrepancies fail visibly. */
    private static final int COVERAGE_ULPS_PER_CONTRIBUTION = 64;
    /** Utility class. */
    private MosaicRenderer() {}

    /** Renders fractional coverage at the requested raster size; working pixel sums are one row only.
     * @param design design with complete assignments
     * @param options requested raster width
     * @return new straight-alpha sRGB raster
     */
    public static BufferedImage render(MosaicDesign design, RenderingOptions options) {
        DesignDomain domain = design.geometry().domain();
        int width = options.width();
        int height = Math.toIntExact(Math.max(1, Math.round((double) width * domain.height() / domain.width())));
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        // Convert the existing normalized filled-area validation allowance to a raster pixel area.
        double areaScale = (width / domain.geometryWidth()) * (height / domain.geometryHeight());
        Row row = new Row(width, Math.min(GeometryValidation.PARTITION_AREA_TOLERANCE * areaScale,
                0.5 / ARGB.MAX_CHANNEL));
        switch (design.geometry()) {
            case TileGrid grid -> renderTiles(design, grid, result, row);
            case PieceGeometry pieces -> renderPieces(design, pieces, result, row);
        }
        return result;
    }

    /** Visits only implicit tile rows intersecting each target row; no explicit tile paths are allocated.
     * @param design source assignments
     * @param grid implicit grid
     * @param result destination raster
     * @param sums reusable row buffer
     */
    private static void renderTiles(MosaicDesign design, TileGrid grid, BufferedImage result, Row sums) {
        var transform = CoordinateConversion.createRasterTransform(grid.domain(), result.getWidth(), result.getHeight());
        for (int y = 0; y < result.getHeight(); y++) {
            int first = Math.max(0, (int) Math.floor((double) y * grid.domain().height() / result.getHeight() / grid.tileSize()));
            int last = Math.min(grid.rows()-1, (int) Math.floor((y+1.0) * grid.domain().height() / result.getHeight() / grid.tileSize()));
            // One neighboring row guards against edge rounding in the index arithmetic; exact overlap decides contribution.
            for (int r = Math.max(0, first-1); r <= Math.min(grid.rows()-1, last+1); r++) {
                for (int c = 0; c < grid.columns(); c++) {
                    Rectangle tile = grid.tileBounds(r, c);
                    Point topLeft = CoordinateConversion.fromReferencePixels(grid.domain(), tile.x, tile.y);
                    Point bottomRight = CoordinateConversion.fromReferencePixels(grid.domain(), tile.x+tile.width,
                            tile.y+tile.height);
                    double left = topLeft.x()*transform.getScaleX(), right = bottomRight.x()*transform.getScaleX();
                    double top = topLeft.y()*transform.getScaleY(), bottom = bottomRight.y()*transform.getScaleY();
                    if (top >= y+1 || bottom <= y) continue;
                    Rectangle2D bounds = new Rectangle2D.Double(left, top, right-left, bottom-top);
                    sums.addRectangle(bounds, y, design.displayArgb(grid.pieceId(r,c)));
                }
            }
            sums.writeAndClearRow(result, y);
        }
    }

    /** Caches explicit filled shapes, and sweeps their bounding boxes in row order.
     * @param design source assignments
     * @param geometry explicit partition
     * @param result destination raster
     * @param sums reusable row buffer
     */
    private static void renderPieces(MosaicDesign design, PieceGeometry geometry, BufferedImage result, Row sums) {
        var transform = CoordinateConversion.createRasterTransform(geometry.domain(), result.getWidth(), result.getHeight());
        List<Region> regions = new ArrayList<>();
        for (Piece piece : geometry.pieces().values()) {
            var path = PiecePathBuilder.createPiecePath(geometry, piece);
            path.transform(transform);
            Area area = new Area(path);
            regions.add(new Region(area, area.getBounds2D(), design.displayArgb(piece.id())));
        }
        regions.sort(Comparator.comparingDouble(r -> r.bounds().getMinY()));
        List<Region> active = new ArrayList<>();
        int next = 0;
        for (int y = 0; y < result.getHeight(); y++) {
            while (next < regions.size() && regions.get(next).bounds().getMinY() < y+1.0) active.add(regions.get(next++));
            int scanY = y;
            active.removeIf(r -> r.bounds().getMaxY() <= scanY);
            for (Region region : active) {
                if (region.area().isRectangular()) sums.addRectangle(region.bounds(), y, region.argb());
                else sums.addArea(region, y);
            }
            sums.writeAndClearRow(result, y);
        }
    }

    /** Cached raster-space native area and its display color.
     * @param area filled shape, including holes
     * @param bounds raster bounds
     * @param argb assigned encoded display color
     */
    private record Region(Area area, Rectangle2D bounds, int argb) {}

    /** Reusable row of geometric and visible coverage, and premultiplied linear RGB. */
    private static final class Row {
        /** Geometric coverage per pixel. */
        private final double[] coverage;
        /** Visible coverage per pixel. */
        private final double[] alpha;
        /** Premultiplied red per pixel. */
        private final double[] red;
        /** Premultiplied green per pixel. */
        private final double[] green;
        /** Premultiplied blue per pixel. */
        private final double[] blue;
        /** Counts positive coverage contributions for the numerical diagnostic. */
        private final int[] count;
        /** Whether native Boolean clipping contributed to this pixel. */
        private final boolean[] nativeClip;
        /** Native clipping diagnostic allowance, capped at half an encoded opacity step. */
        private final double nativeTolerance;

        /** Allocates row-sized working buffers.
         * @param width target raster width
         * @param nativeTolerance maximum native clipping discrepancy in pixel-area units
         */
        private Row(int width, double nativeTolerance) {
            coverage = new double[width]; alpha = new double[width]; red = new double[width];
            green = new double[width]; blue = new double[width]; count = new int[width];
            nativeClip = new boolean[width]; this.nativeTolerance = nativeTolerance;
        }

        /** Adds one rectangle to the current row.
         * @param bounds raster rectangle
         * @param y target row
         * @param argb display color
         */
        private void addRectangle(Rectangle2D bounds, int y, int argb) {
            for (int x = Math.max(0, (int)Math.floor(bounds.getMinX())); x < Math.min(coverage.length, Math.ceil(bounds.getMaxX())); x++) {
                addPixelContribution(x, AreaMath.calculateRectangleCoverage(bounds, x, y), argb);
            }
        }

        /** Adds one general filled region to the current row.
         * @param region cached raster shape and color
         * @param y target row
         */
        private void addArea(Region region, int y) {
            for (int x = Math.max(0, (int)Math.floor(region.bounds().getMinX())); x < Math.min(coverage.length, Math.ceil(region.bounds().getMaxX())); x++) {
                double fraction = AreaMath.calculatePixelCoverage(region.area(), x, y);
                // Native clipping can return a slight overshoot as well as a partial fraction.
                if (fraction > 0 && fraction != 1) nativeClip[x] = true;
                addPixelContribution(x, fraction, region.argb());
            }
        }

        /** Adds a disjoint covered fraction; invisible color contributes geometric coverage only.
         * @param x target column
         * @param fraction geometric pixel fraction
         * @param argb straight-alpha display color
         * @see <a href="../../../../README.md#mosaicrendererrowaddpixelcontribution">Developer tutorial: addPixelContribution</a>
         */
        private void addPixelContribution(int x, double fraction, int argb) {
            if (fraction == 0) return;
            double weight = fraction * ARGB.alpha(argb) / ARGB.MAX_CHANNEL;
            coverage[x] += fraction; alpha[x] += weight; count[x]++;
            red[x] += weight * ColorConversion.toLinear(ARGB.red(argb));
            green[x] += weight * ColorConversion.toLinear(ARGB.green(argb));
            blue[x] += weight * ColorConversion.toLinear(ARGB.blue(argb));
        }

        /** Checks conservation, encodes straight-alpha output, and clears the working row.
         * No substantial geometric gaps or overlaps are normalized away.
         * @param result target raster
         * @param y target row
         * @see <a href="../../../../README.md#mosaicrendererrowwriteandclearrow">Developer tutorial: writeAndClearRow</a>
         */
        private void writeAndClearRow(BufferedImage result, int y) {
            double ulp = Math.ulp((double)Math.max(result.getWidth(), result.getHeight()));
            for (int x = 0; x < coverage.length; x++) {
                double tolerance = COVERAGE_ULPS_PER_CONTRIBUTION * ulp * Math.max(1, count[x]);
                // Native Area intersection solves curve roots approximately. Its diagnostic allowance
                // is bounded by the existing geometric area contract and output opacity precision.
                // This is not a proven root-error bound: actual contributions are never normalized.
                if (nativeClip[x]) tolerance = Math.max(tolerance, nativeTolerance);
                if (!(Math.abs(coverage[x]-1) <= tolerance)) {
                    throw new IllegalArgumentException("Raster coverage at ("+x+","+y+") is "+coverage[x]+", expected unity");
                }
                int opacity = ARGB.quantize(alpha[x]);
                int argb = opacity == 0 ? 0 : ARGB.pack(opacity, ColorConversion.toSrgb(red[x]/alpha[x]),
                        ColorConversion.toSrgb(green[x]/alpha[x]), ColorConversion.toSrgb(blue[x]/alpha[x]));
                result.setRGB(x, y, argb);
                coverage[x] = alpha[x] = red[x] = green[x] = blue[x] = 0; count[x] = 0; nativeClip[x] = false;
            }
        }
    }
}
