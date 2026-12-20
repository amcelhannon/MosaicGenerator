package mosaic.generation;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import mosaic.geometry.RectangularPartitionBuilder;
import mosaic.image.ImageSampling;
import mosaic.image.AnalysisImage;
import mosaic.image.AnalysisOptions;
import mosaic.image.RectangularRegionStatistics;
import mosaic.model.DesignDomain;
import mosaic.model.MosaicDesign;
import mosaic.model.PieceGeometry;

/** Initial deterministic image-adaptive rectangular generator, greedily reducing visible-coverage-weighted
 * squared Oklab residual on the selected analysis lattice. This is not yet a human-validated
 * visual objective.
 * Informed by the supplied legacy generation/intarsia/RectangleGenerator.java; independently implemented.
 * See the root README.md (mathematical provenance) for the source archive and differences.
 */
public final class RectangleGenerator {
    /** Stable ordering by top, left, height, then width. */
    private static final Comparator<Rectangle> REGION_ORDER = Comparator.comparingInt((Rectangle r) -> r.y)
            .thenComparingInt(r -> r.x).thenComparingInt(r -> r.height).thenComparingInt(r -> r.width);
    /** Descending gain, then region order, horizontal before vertical, then ascending cut position. */
    private static final Comparator<Cut> CUT_ORDER = Comparator.comparingDouble(Cut::gain).reversed()
            .thenComparing(Cut::region, REGION_ORDER).thenComparing(Cut::vertical).thenComparingInt(Cut::position);

    /** Utility class. */
    private RectangleGenerator() {}

    /** Describes a locally evaluated axis-aligned cut.
     * @param region rectangle in analysis pixel-edge coordinates
     * @param vertical true for a vertical cut at fixed x, false for a horizontal cut at fixed y
     * @param position integer pixel-edge position of the proposed cut
     * @param gain decrease in weighted reconstruction error produced by the cut
     */
    private record Cut(Rectangle region, boolean vertical, int position, double gain) {}

    /** Generates a colored design using the shared sampling operation.
     * @param image source raster, read without modification
     * @param parameters validated generation settings
     * @return new validated design with representative color assignments
     */
    public static MosaicDesign generate(BufferedImage image, RectangleParameters parameters) {
        return generate(image, parameters, AnalysisOptions.fullResolution());
    }

    /** Generates on an explicitly chosen analysis lattice and samples colors from the original.
     * @param image source raster, read without modification
     * @param parameters validated generation settings
     * @param options analysis resolution and statistics payload budget
     * @return new validated design with representative color assignments
     */
    public static MosaicDesign generate(BufferedImage image, RectangleParameters parameters, AnalysisOptions options) {
        return ImageSampling.sampleDesign(image, generateGeometry(image, parameters, options));
    }

    /** Repeatedly accepts the best available positive-gain cut, stopping at the target or local exhaustion.
     * @param image source raster, read without modification
     * @param parameters validated generation settings
     * @return validated rectangular partition in the original reference domain
     */
    public static PieceGeometry generateGeometry(BufferedImage image, RectangleParameters parameters) {
        return generateGeometry(image, parameters, AnalysisOptions.fullResolution());
    }

    /** Generates geometry at the requested analysis resolution but retains the original domain.
     * @param image source raster, read without modification
     * @param parameters validated generation settings
     * @param options analysis resolution and statistics payload budget
     * @return validated rectangular partition in the original reference domain
     */
    public static PieceGeometry generateGeometry(BufferedImage image, RectangleParameters parameters, AnalysisOptions options) {
        DesignDomain domain = new DesignDomain(image.getWidth(), image.getHeight());
        if (parameters.minimumSidePixels() > Math.min(domain.width(), domain.height())) {
            throw new IllegalArgumentException("Minimum side exceeds source dimensions");
        }
        DesignDomain lattice = AnalysisImage.calculateAnalysisDomain(image, options.maximumDimension());
        Rectangle whole = new Rectangle(lattice.width(), lattice.height());
        int minimumWidth = Math.max(1, (int) Math.ceil((double) parameters.minimumSidePixels() * lattice.width() / domain.width()));
        int minimumHeight = Math.max(1, (int) Math.ceil((double) parameters.minimumSidePixels() * lattice.height() / domain.height()));
        RectangularRegionStatistics statistics = new RectangularRegionStatistics(image, lattice, options.tableBudgetBytes());
        PriorityQueue<Cut> candidates = new PriorityQueue<>(CUT_ORDER);
        List<Rectangle> finished = new ArrayList<>();
        enqueueRegion(image, whole, statistics, minimumWidth, minimumHeight, candidates, finished);
        while (finished.size() + candidates.size() < parameters.targetPieces() && !candidates.isEmpty()) {
            Cut best = candidates.remove();
            for (Rectangle child : splitRegion(best.region(), best.vertical(), best.position())) {
                enqueueRegion(image, child, statistics, minimumWidth, minimumHeight, candidates, finished);
            }
        }
        for (Cut candidate : candidates) finished.add(candidate.region());
        finished.sort(REGION_ORDER);
        return RectangularPartitionBuilder.createGeometry(domain, lattice, finished);
    }

    /** Queues a region with its best cut or marks it finished when no worthwhile cut exists.
     * @param source original unchanged source used for numerical verification
     * @param region rectangle in analysis pixel-edge coordinates
     * @param statistics prepared rectangular central-moment statistics for the analysis lattice
     * @param minimumWidth minimum permitted rectangle width in analysis pixels
     * @param minimumHeight minimum permitted rectangle height in analysis pixels
     * @param candidates priority queue of currently splittable regions
     * @param finished destination list of terminal regions
     */
    private static void enqueueRegion(BufferedImage source, Rectangle region, RectangularRegionStatistics statistics, int minimumWidth, int minimumHeight,
                                      PriorityQueue<Cut> candidates, List<Rectangle> finished) {
        Cut best = findBestCut(source, region, statistics, minimumWidth, minimumHeight);
        if (best == null) finished.add(region); else candidates.add(best);
    }

    /** Evaluates every legal integer cut in both axes; deterministic tie-breaking uses {@link #CUT_ORDER}.
     * @param source original unchanged source used for numerical verification
     * @param region rectangle in analysis pixel-edge coordinates
     * @param statistics prepared rectangular central-moment statistics for the analysis lattice
     * @param minimumWidth minimum permitted rectangle width in analysis pixels
     * @param minimumHeight minimum permitted rectangle height in analysis pixels
     * @return highest-gain eligible cut, or {@code null} if no eligible gain is strictly positive
     */
    private static Cut findBestCut(BufferedImage source, Rectangle region, RectangularRegionStatistics statistics, int minimumWidth, int minimumHeight) {
        Cut best = null;
        double[][] eligibleGains=statistics.calculateEligibleSplitGains(source,region,minimumWidth,minimumHeight);
        for (boolean vertical : new boolean[]{true, false}) {
            int length = vertical ? region.width : region.height;
            int start = vertical ? region.x : region.y;
            int minimumSide = vertical ? minimumWidth : minimumHeight;
            double[] gains = eligibleGains[vertical?0:1];
            for (int offset = minimumSide; offset <= length - minimumSide; offset++) {
                int position = start + offset;
                double gain = gains[offset];
                if (gain <= 0) continue;
                Cut candidate = new Cut(region, vertical, position, gain);
                if (best == null || CUT_ORDER.compare(candidate, best) < 0) best = candidate;
            }
        }
        return best;
    }

    /** Returns two nonoverlapping rectangles whose union is exactly the input region.
     * @param region rectangle to split in integer analysis coordinates
     * @param vertical true for a vertical cut at fixed x, false for a horizontal cut at fixed y
     * @param position integer pixel-edge position of the proposed cut
     * @return two new complementary rectangles covering the input exactly
     */
    private static List<Rectangle> splitRegion(Rectangle region, boolean vertical, int position) {
        if (vertical) return List.of(new Rectangle(region.x, region.y, position - region.x, region.height),
                new Rectangle(position, region.y, region.x + region.width - position, region.height));
        return List.of(new Rectangle(region.x, region.y, region.width, position - region.y),
                new Rectangle(region.x, position, region.width, region.y + region.height - position));
    }
}
