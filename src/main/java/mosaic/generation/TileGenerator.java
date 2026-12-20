package mosaic.generation;

import java.awt.image.BufferedImage;
import mosaic.image.ImageSampling;
import mosaic.model.*;

/** Deterministic square tile generation with explicit edge handling; no seed or random source.
 * Row sizing, crop behavior and the workload ceiling are informed by the supplied legacy generation/TileGenerator.java.
 * See the root README.md (mathematical provenance) for the source archive and relationship.
 */
public final class TileGenerator {
    /** Provisional maximum tile workload, inherited as a policy from the supplied legacy generator. */
    private static final int MAXIMUM_TILE_COUNT = 500_000;

    /** Utility class. */
    private TileGenerator() {}

    /** Generates a colored tile design, leaving the caller's source image unchanged. Requested rows
     * determine the integer tile side by floor division of source height, with a minimum side of one;
     * the actual row count depends on the edge policy.
     * @param image source raster, read without modification
     * @param parameters validated generation settings
     * @return new validated design with representative color assignments
     */
    public static MosaicDesign generate(BufferedImage image, TileParameters parameters) {
        int size = Math.max(1, image.getHeight() / parameters.requestedRows());
        int width = image.getWidth(), height = image.getHeight();
        switch (parameters.edgePolicy()) {
            case PARTIAL -> { }
            case CROP -> {
                size = Math.min(size, width);
                width -= width % size;
                height -= height % size;
            }
            case FIT_TO_GRID -> {
                width = calculateNearestGridLength(width, size);
                height = calculateNearestGridLength(height, size);
            }
        }
        TileGrid grid = new TileGrid(new DesignDomain(width, height), size);
        if (grid.pieceCount() > MAXIMUM_TILE_COUNT) throw new IllegalArgumentException("Too many tiles; request fewer rows");
        boolean cropped = parameters.edgePolicy() == TileParameters.EdgePolicy.CROP;
        SourceTransformation source = new SourceTransformation(image.getWidth(), image.getHeight(), 0, 0,
                cropped ? width : image.getWidth(), cropped ? height : image.getHeight(), grid.domain());
        return ImageSampling.sampleDesign(image, grid, source);
    }

    /** Finds the closest positive multiple of tile size, checking for integer overflow.
     * @param length positive reference length in pixels
     * @param size positive tile side length in reference pixels
     * @return nearest positive whole-cell multiple of tile size
     * @see <a href="../../../../README.md#tilegeneratorcalculatenearestgridlength">Developer tutorial: TileGenerator.calculateNearestGridLength</a>
     */
    private static int calculateNearestGridLength(int length, int size) {
        long cells = Math.max(1, Math.round((double) length / size));
        return Math.toIntExact(cells * size);
    }

}
