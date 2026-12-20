package mosaic.generation;

import java.awt.image.BufferedImage;
import mosaic.image.AnalysisImage;
import mosaic.image.AnalysisOptions;
import mosaic.image.ImageSampling;
import mosaic.image.RectangularRegionStatistics;
import mosaic.geometry.LatticePartitionBuilder;
import mosaic.geometry.GeometryRefiner;
import mosaic.geometry.RefinementOptions;
import mosaic.model.DesignDomain;
import mosaic.model.MosaicDesign;
import mosaic.model.PieceGeometry;

/** Deterministic image-guided agglomeration of connected lattice regions into polygonal pieces. */
public final class IrregularGenerator {
    /** Initial detail allowance: aim for 110 analysis cells per requested piece, before image and analysis caps.
     * This internal artistic heuristic permits approximately ten cells across an average piece, matching historical AdaptiveRegionSegmenter density.
     */
    private static final int ANALYSIS_CELLS_PER_PIECE = 110;

    /** Utility class. */
    private IrregularGenerator() {}

    /** Generates and samples the original image with default analysis options.
     * @param image unchanged original source
     * @param parameters desired piece count
     * @return independently editable sampled design
     */
    public static MosaicDesign generate(BufferedImage image, IrregularParameters parameters) {
        return generate(image, parameters, AnalysisOptions.fullResolution());
    }

    /** Generates and samples the original image, retaining unquantized representatives.
     * @param image unchanged original source
     * @param parameters desired piece count
     * @param options maximum seed dimension and statistics payload budget
     * @return sampled design
     * @throws IllegalArgumentException if the statistics budget or geometry contracts cannot be met
     */
    public static MosaicDesign generate(BufferedImage image, IrregularParameters parameters, AnalysisOptions options) {
        return ImageSampling.sampleDesign(image, generateGeometry(image, parameters, options));
    }

    /** Generates geometry with default analysis options.
     * @param image unchanged original source
     * @param parameters desired piece count
     * @return validated shared-boundary polygonal partition
     */
    public static PieceGeometry generateGeometry(BufferedImage image, IrregularParameters parameters) {
        return generateGeometry(image, parameters, AnalysisOptions.fullResolution());
    }

    /** Allocates detail-weighted seeds, grows connected regions and merges them by normalized reconstruction, contour, neck and area costs.
     * The initial lattice is target-dependent and never exceeds the requested analysis maximum or source.
     * A target beyond the available cells returns fewer pieces. No merge creating a touching ring is accepted.
     * @param image unchanged original source
     * @param parameters desired piece count
     * @param options maximum seed dimension and statistics payload budget (no memory-driven reduction)
     * @return validated partition, with exactly the target if enough cells and legal merges exist
     * @throws IllegalArgumentException if the budget, array limits or geometry validation prevent generation
     * @see <a href="../../../../README.md#irregulargeneratorgenerategeometry">Developer tutorial: irregular generation</a>
     */
    public static PieceGeometry generateGeometry(BufferedImage image, IrregularParameters parameters, AnalysisOptions options) {
        return prepareGeometry(image,parameters,options,false).geometry();
    }

    /** Generates and refines a sampled irregular design in one operation. When count changes are allowed
     * and the requested refinement count is zero (starting count) or equals the generation target,
     * temporary merge lineage may recover a real previously removed cut. A successful exchange is
     * followed by fixed-count seam fitting. No lattice or lineage is retained in the returned design.
     * Standalone GeometryRefiner remains available for any design.
     * @param image unchanged original source
     * @param parameters desired piece count
     * @param options analysis dimension and statistics payload budget
     * @param refinement desired seam style and optional count changes
     * @return independently editable refined design
     * @throws IllegalArgumentException if generation or refinement contracts cannot be met
     * @see <a href="../../../../README.md#irregulargeneratorgeneraterefined">Developer tutorial: combined generation and refinement</a>
     */
    public static MosaicDesign generateRefined(BufferedImage image,IrregularParameters parameters,AnalysisOptions options,RefinementOptions refinement) {
        java.util.Objects.requireNonNull(refinement,"refinement");
        boolean recover=refinement.allowPieceCountChanges()&&(refinement.targetPieces()==0||refinement.targetPieces()==parameters.targetPieces());
        PreparedGeometry prepared=prepareGeometry(image,parameters,options,recover);
        // A successful history exchange already fulfilled the cleanup goal. Avoid a second speculative cut.
        RefinementOptions treatment=prepared.recoveredCut()?new RefinementOptions(refinement.style()):refinement;
        return GeometryRefiner.refine(image,ImageSampling.sampleDesign(image,prepared.geometry()),treatment);
    }

    /** One validated geometry plus the outcome of the optional transient recovery.
     * @param geometry validated partition
     * @param recoveredCut whether the historical exchange was accepted
     */
    private record PreparedGeometry(PieceGeometry geometry,boolean recoveredCut) {}

    /** Creates the one authoritative lattice partition, optionally attempting a count-preserving historical cut exchange.
     * @param image original source
     * @param parameters target count
     * @param options analysis constraints
     * @param recover whether the caller can benefit from a temporary lineage exchange
     * @return validated polygonal partition and exchange outcome
     * @see <a href="../../../../README.md#irregulargeneratorpreparegeometry">Developer tutorial: preparation transaction</a>
     */
    private static PreparedGeometry prepareGeometry(BufferedImage image,IrregularParameters parameters,AnalysisOptions options,boolean recover) {
        DesignDomain domain = new DesignDomain(image.getWidth(), image.getHeight());
        DesignDomain lattice = calculateLatticeDomain(image, parameters.targetPieces(), options.maximumDimension());
        RectangularRegionStatistics statistics = new RectangularRegionStatistics(image, lattice, options.tableBudgetBytes());
        AdaptiveRegionGrowth growth = new AdaptiveRegionGrowth(lattice, statistics, parameters.targetPieces());
        RegionAgglomeration regions = new RegionAgglomeration(domain, lattice, growth, parameters.targetPieces(),recover);
        regions.mergeUntil(parameters.targetPieces());
        PieceGeometry original=LatticePartitionBuilder.createGeometry(domain,lattice,regions.labels());
        if(recover) {
            int[] alternative=regions.recoverUsefulCut();
            if(alternative!=regions.labels())try {
                return new PreparedGeometry(LatticePartitionBuilder.createGeometry(domain,lattice,alternative),true);
            } catch(IllegalArgumentException rejected) {
                // The original validated snapshot survives any unsuccessful exchange.
            }
        }
        return new PreparedGeometry(original,false);
    }

    /** Chooses the smallest aspect-preserving lattice meeting the seed allowance, within the supplied cap.
     * Integer rounding can prevent an exact target; the monotonic cell count permits binary search.
     * @param image original source
     * @param target positive requested piece count
     * @param limit explicit analysis cap, zero for source maximum
     * @return positive seed lattice dimensions
     * @see <a href="../../../../README.md#irregulargeneratorcalculatelatticedomain">Developer tutorial: seed lattice</a>
     */
    static DesignDomain calculateLatticeDomain(BufferedImage image, int target, int limit) {
        DesignDomain maximum = AnalysisImage.calculateAnalysisDomain(image, limit);
        long desired = Math.min((long) maximum.width() * maximum.height(), (long) target * ANALYSIS_CELLS_PER_PIECE);
        int low = 1, high = Math.max(maximum.width(), maximum.height());
        while (low < high) {
            int middle = low + (high - low) / 2;
            DesignDomain candidate = AnalysisImage.calculateAnalysisDomain(image, middle);
            if ((long) candidate.width() * candidate.height() >= desired) high = middle;
            else low = middle + 1;
        }
        return AnalysisImage.calculateAnalysisDomain(image, low);
    }
}
