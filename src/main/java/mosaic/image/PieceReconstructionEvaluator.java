package mosaic.image;

import java.awt.image.BufferedImage;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import mosaic.color.Oklab;
import mosaic.material.MaterialColorMatcher;
import mosaic.model.*;

/** Evaluates image reconstruction independently of the choice to accept a geometry edit. */
public final class PieceReconstructionEvaluator {
    /** Utility class. */
    private PieceReconstructionEvaluator() {}

    /** Calculates the sum of alpha-weighted squared Oklab residuals of selected pieces.
     * Fractional pixel coverage and color statistics are shared with ordinary image sampling.
     * This is the approved working perceptual objective, not a proof of human preference.
     * @param image source raster with the geometry reference dimensions, read without modification
     * @param geometry partition to evaluate
     * @param pieceIds distinct piece IDs to evaluate
     * @return nonnegative residual sum about each piece's unquantized mean
     * @throws IllegalArgumentException if dimensions or piece IDs are invalid
     */
    public static double calculateReconstructionError(BufferedImage image, PieceGeometry geometry, Collection<Integer> pieceIds) {
        return calculateReconstructionError(image, geometry, SourceTransformation.identity(geometry.domain()), pieceIds);
    }

    /** Scores selected pieces directly against the original image through the recorded mapping.
     * Uses the same fractional coverage and squared Oklab residual as the identity-mapping overload.
     * @param image source raster, read without modification
     * @param geometry geometry snapshot defining piece IDs, domain and topology
     * @param source original-source mapping corresponding to the supplied geometry domain
     * @param pieceIds distinct IDs of pieces to score, in any iteration order
     * @return sum of area- and alpha-weighted squared Oklab residuals about the pieces' unquantized means
     */
    public static double calculateReconstructionError(BufferedImage image, PieceGeometry geometry,
                                                       SourceTransformation source, Collection<Integer> pieceIds) {
        source.validateSource(image);
        if (!geometry.domain().equals(source.domain())) throw new IllegalArgumentException("Source mapping domain mismatch");
        if (new HashSet<>(pieceIds).size() != pieceIds.size()) throw new IllegalArgumentException("Duplicate piece IDs");
        double error = 0;
        for (int id : pieceIds.stream().sorted().toList()) {
            error += ImageSampling.collectPieceStatistics(image, geometry, source, id).colorError();
        }
        return error;
    }
    /** Calculates total visible-source error with a fixed eligible palette and optional protected display colors.
     * Unrestricted scatter and the assignment-dependent excess are evaluated together for every requested
     * piece. Protected colors do not participate in rematching; preview alpha is not a perceptual coordinate.
     * @param image original source raster
     * @param geometry partition or implicit grid to evaluate
     * @param source original-source mapping
     * @param pieceIds distinct existing piece IDs to score
     * @param matcher prepared, nonempty fixed palette
     * @param fixedColors protected piece IDs mapped to their explicit ARGB display colors
     * @return total weighted squared Oklab reconstruction error in original pixel units
     * @throws IllegalArgumentException for duplicate or unknown piece IDs or mismatched source mapping
     * @see <a href="../../../../README.md#piecereconstructionevaluatorcalculatematerialconstrainederror">Developer tutorial: constrained reconstruction</a>
     */
    public static double calculateMaterialConstrainedError(BufferedImage image, MosaicGeometry geometry,
            SourceTransformation source, Collection<Integer> pieceIds, MaterialColorMatcher matcher,
            Map<Integer, Integer> fixedColors) {
        source.validateSource(image);
        if (!geometry.domain().equals(source.domain())) throw new IllegalArgumentException("Source mapping domain mismatch");
        if (new HashSet<>(pieceIds).size() != pieceIds.size()) throw new IllegalArgumentException("Duplicate piece IDs");
        double error = 0;
        for (int id : pieceIds.stream().sorted().toList()) {
            ColorMomentAccumulator moments = ImageSampling.collectPieceStatistics(image, geometry, source, id);
            if (moments.visibleArea() == 0) continue;
            Integer fixed = fixedColors.get(id);
            Oklab color = fixed == null ? matcher.findNearestColor(moments.mean()) : Oklab.fromArgb(fixed);
            error += moments.calculateConstrainedError(color);
        }
        return error;
    }
}
