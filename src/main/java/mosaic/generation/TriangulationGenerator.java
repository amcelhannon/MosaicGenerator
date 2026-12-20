package mosaic.generation;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import mosaic.geometry.CoordinateConversion;
import mosaic.image.AnalysisImage;
import mosaic.image.AnalysisOptions;
import mosaic.image.ImageSampling;
import mosaic.image.RectangularRegionStatistics;
import mosaic.model.DesignDomain;
import mosaic.model.MosaicDesign;
import mosaic.model.PieceGeometry;
import mosaic.model.Point;

/** Deterministic image-adaptive Delaunay generator. Regional Oklab scatter prioritizes sites;
 * it is a heuristic for detail allocation, not a global reconstruction optimizer. */
public final class TriangulationGenerator {
    /** Utility class. */
    private TriangulationGenerator() {}

    /** An analysis region and its original-source reconstruction scatter.
     * @param bounds analysis pixel-edge rectangle
     * @param scatter weighted squared Oklab scatter
     */
    private record Region(Rectangle bounds, double scatter) {}

    /** Prefer high scatter, then large area (including uniform imagery), then stable spatial order. */
    private static final Comparator<Region> REGION_ORDER = Comparator.comparingDouble(Region::scatter).reversed()
            .thenComparing(Comparator.comparingLong((Region r) -> (long) r.bounds.width * r.bounds.height).reversed())
            .thenComparingInt(r -> r.bounds.y).thenComparingInt(r -> r.bounds.x)
            .thenComparingInt(r -> r.bounds.height).thenComparingInt(r -> r.bounds.width);

    /** Generates a validated design with original-source sampled representatives.
     * @param image unchanged source
     * @param parameters requested triangle count
     * @return newly sampled mosaic
     */
    public static MosaicDesign generate(BufferedImage image, TriangulationParameters parameters) {
        return generate(image, parameters, AnalysisOptions.fullResolution());
    }

    /** Generates on an explicit analysis lattice, then samples original pixels.
     * @param image unchanged source
     * @param parameters requested triangle count
     * @param options analysis resolution and statistics budget
     * @return newly sampled mosaic
     */
    public static MosaicDesign generate(BufferedImage image, TriangulationParameters parameters, AnalysisOptions options) {
        return ImageSampling.sampleDesign(image, generateGeometry(image, parameters, options));
    }

    /** Generates geometry alone at full analysis resolution.
     * @param image unchanged source
     * @param parameters requested triangle count
     * @return validated triangular partition
     * @see <a href="../../../../README.md#triangulationgeneratorgenerategeometry">Developer tutorial: generateGeometry</a>
     */
    public static PieceGeometry generateGeometry(BufferedImage image, TriangulationParameters parameters) {
        return generateGeometry(image, parameters, AnalysisOptions.fullResolution());
    }

    /** Allocates sites from a scatter-prioritized binary subdivision of the analysis rectangle.
     * Every visited region offers its center and projections onto exterior sides that it touches.
     * Interior insertion costs two triangles; exterior insertion costs one. Sites are unique and
     * never overshoot the budget. Exhaustion of the finite lattice may stop generation early.
     * @param image unchanged source
     * @param parameters requested triangle count
     * @param options analysis lattice and statistics payload budget
     * @return validated triangular partition in original reference coordinates
     * @see <a href="../../../../README.md#triangulationgeneratorgenerategeometry">Developer tutorial: generateGeometry</a>
     */
    public static PieceGeometry generateGeometry(BufferedImage image, TriangulationParameters parameters, AnalysisOptions options) {
        DesignDomain domain = new DesignDomain(image.getWidth(), image.getHeight());
        DelaunayMesh mesh = new DelaunayMesh(domain);
        int target = parameters.targetPieces();
        if (target == mesh.pieceCount()) return mesh.createGeometry();
        DesignDomain lattice = AnalysisImage.calculateAnalysisDomain(image, options.maximumDimension());
        RectangularRegionStatistics statistics = new RectangularRegionStatistics(image, lattice, options.tableBudgetBytes());
        PriorityQueue<Region> pending = new PriorityQueue<>(REGION_ORDER);
        enqueueRegion(pending, statistics, new Rectangle(lattice.width(), lattice.height()));
        while (mesh.pieceCount() < target && !pending.isEmpty()) {
            Rectangle region = pending.remove().bounds;
            for (Point site : createSites(domain, lattice, region)) {
                int cost = mesh.isExterior(site) ? 1 : 2;
                if (target - mesh.pieceCount() >= cost) mesh.insertSite(site);
                if (mesh.pieceCount() == target) break;
            }
            if (mesh.pieceCount() == target) break;
            for (Rectangle child : splitRegion(domain, lattice, region)) enqueueRegion(pending, statistics, child);
        }
        return mesh.createGeometry();
    }

    /** Queues a region by its unquantized original-source color scatter.
     * @param pending candidate queue
     * @param statistics prepared moments
     * @param bounds analysis bounds
     * @see <a href="../../../../README.md#triangulationgeneratorenqueueregion">Developer tutorial: enqueueRegion</a>
     */
    private static void enqueueRegion(PriorityQueue<Region> pending, RectangularRegionStatistics statistics, Rectangle bounds) {
        pending.add(new Region(bounds, statistics.collectStatistics(bounds).colorError()));
    }

    /** Offers a center followed by boundary projections in fixed top, right, bottom, left order.
     * Exterior sites use the exact domain edge coordinate rather than an approximate intersection.
     * @param domain reference domain
     * @param lattice analysis dimensions
     * @param region visited region
     * @return ordered site candidates
     * @see <a href="../../../../README.md#triangulationgeneratorcreatesites">Developer tutorial: createSites</a>
     */
    private static List<Point> createSites(DesignDomain domain, DesignDomain lattice, Rectangle region) {
        double x = region.getCenterX() / lattice.width();
        double y = region.getCenterY() / lattice.height();
        List<Point> sites = new ArrayList<>();
        sites.add(CoordinateConversion.fromRelativePosition(domain, x, y));
        if (region.y == 0) sites.add(CoordinateConversion.fromRelativePosition(domain, x, 0));
        if (region.x + region.width == lattice.width()) sites.add(CoordinateConversion.fromRelativePosition(domain, 1, y));
        if (region.y + region.height == lattice.height()) sites.add(CoordinateConversion.fromRelativePosition(domain, x, 1));
        if (region.x == 0) sites.add(CoordinateConversion.fromRelativePosition(domain, 0, y));
        return sites;
    }

    /** Bisects along the longest available physical side, using integer analysis edges.
     * A single analysis cell cannot be subdivided further.
     * @param domain reference domain
     * @param lattice analysis dimensions
     * @param region parent rectangle
     * @return two disjoint child regions, or none at lattice exhaustion
     * @see <a href="../../../../README.md#triangulationgeneratorsplitregion">Developer tutorial: splitRegion</a>
     */
    private static List<Rectangle> splitRegion(DesignDomain domain, DesignDomain lattice, Rectangle region) {
        if (region.width == 1 && region.height == 1) return List.of();
        double width = (double) region.width * domain.width() / lattice.width();
        double height = (double) region.height * domain.height() / lattice.height();
        if (region.width > 1 && (region.height == 1 || width >= height)) {
            int first = region.width / 2;
            return List.of(new Rectangle(region.x, region.y, first, region.height),
                    new Rectangle(region.x + first, region.y, region.width - first, region.height));
        }
        int first = region.height / 2;
        return List.of(new Rectangle(region.x, region.y, region.width, first),
                new Rectangle(region.x, region.y + first, region.width, region.height - first));
    }
}
