package mosaic.geometry;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.function.BiPredicate;
import mosaic.image.ImageSampling;
import mosaic.image.PieceReconstructionEvaluator;
import mosaic.material.MaterialCatalog;
import mosaic.material.MaterialColorMatcher;
import mosaic.model.*;

/** Automatic, deterministic refinement of a validated mosaic. Edits are published only as fully validated snapshots. */
public final class GeometryRefiner {
    /** Maximum relative loss allowance for simplification, selected empirically from 0%, 5% and 15%
     * on four matched curved-refinement fixtures. See docs/GEOMETRY_COHERENCE_CORRECTION_01.md.
     * The 5% fraction is dimensionless and provisional, not an externally sourced perceptual tolerance.
     */
    private static final double SIMPLIFICATION_LOSS_FRACTION = .05;
    /** Utility class. */
    private GeometryRefiner() {}

    /** Cleans and refines a design using the original source mapping. Does not mutate the source design or image.
     * Resamples the completed geometry; surviving IDs preserve manual/material overrides. Overridden pieces are
     * protected from merging and splitting, but their boundaries may move. New pieces receive sampled assignments.
     * Unrestricted edits use affected-piece reconstruction loss and a non-replenishing simplification allowance.
     * Counts are goals when changes are enabled; impossible or unbeneficial edits can leave a shortfall.
     * @param image original source raster, unchanged during refinement
     * @param original validated design with complete assignments
     * @param options boundary style and optional topology changes
     * @return independent design with a validated refined partition and refreshed representatives
     * @throws IllegalArgumentException if the source dimensions do not match the original mapping
     * @see <a href="../../../../README.md#geometryrefinerrefine">Developer tutorial: refinement transaction</a>
     */
    public static MosaicDesign refine(BufferedImage image, MosaicDesign original, RefinementOptions options) {
        return refineDesign(image, original, options, null);
    }

    /** Explicitly authorizes rematching visible nonmanual samples to a fixed, nonempty palette while refining.
     * Each accepted seam/junction or cleanup transaction must not increase total affected-piece constrained
     * reconstruction loss. Existing overrides remain protected from merging/splitting. Manual colors and
     * previously invisible/absent material overrides are fixed; other visible pieces can be rematched.
     * Implicit tile geometry is retained unchanged. A count goal can remain unmet. The original is unchanged.
     * @param image original source raster
     * @param original complete design to refine
     * @param options boundary style and optional topology changes
     * @param palette fixed eligible materials (never modified or regenerated)
     * @return independent resampled and explicitly rematched design
     * @throws IllegalArgumentException for an empty palette, conflicting material definitions or mismatched source
     * @see <a href="../../../../README.md#geometryrefinerrefinewithpalette">Developer tutorial: fixed-palette refinement</a>
     */
    public static MosaicDesign refine(BufferedImage image, MosaicDesign original, RefinementOptions options, MaterialCatalog palette) {
        Objects.requireNonNull(palette, "palette");
        var definitions = new ArrayList<>(palette.materials());
        original.getAssignments().values().forEach(a -> a.assignedMaterial().ifPresent(definitions::add));
        MaterialCatalog.validateDefinitions(definitions);
        return refineDesign(image, original, options, new MaterialColorMatcher(palette));
    }

    /** Runs one shared geometry workflow and refreshes samples and overrides according to the matching policy.
     * @param image original raster
     * @param original original design
     * @param options refinement options
     * @param matcher fixed palette when rematching was authorized, otherwise null
     * @return independent design
     * @see <a href="../../../../README.md#geometryrefinerrefinedesign">Developer tutorial: shared refinement workflow</a>
     */
    private static MosaicDesign refineDesign(BufferedImage image, MosaicDesign original, RefinementOptions options,
                                             MaterialColorMatcher matcher) {
        Objects.requireNonNull(options, "options");
        SourceTransformation source = original.sourceTransformation();
        source.validateSource(image);
        Map<Integer, PieceAssignment> assignments = original.getAssignments();
        Set<Integer> protectedIds = new TreeSet<>();
        Map<Integer, Integer> fixedColors = new TreeMap<>();
        assignments.forEach((id, assignment) -> {
            if (assignment.manualArgb() != null || assignment.material() != null) protectedIds.add(id);
            RepresentativeColor sample = assignment.representativeColor();
            if (assignment.manualArgb() != null || assignment.material() != null && (sample == null || sample.color() == null)) {
                fixedColors.put(id, assignment.displayArgb());
            }
        });
        MosaicGeometry geometry = original.geometry();
        if (matcher == null || geometry instanceof PieceGeometry) {
            PieceGeometry initial = explicitGeometry(geometry);
            BiPredicate<PieceGeometry, PieceGeometry> acceptEdit;
            if (matcher == null) {
                Map<Integer, Double> remainingAllowance = new TreeMap<>();
                // Budget against the initial source error, not the progressively modified design.
                for (int id : initial.pieces().keySet()) {
                    double error = PieceReconstructionEvaluator.calculateReconstructionError(image, initial, source, List.of(id));
                    remainingAllowance.put(id, error * SIMPLIFICATION_LOSS_FRACTION);
                }
                acceptEdit = (before, after) -> acceptUnrestrictedEdit(image, source, before, after, remainingAllowance);
            } else {
                acceptEdit = (before, after) -> acceptConstrainedEdit(image, source, before, after, matcher, fixedColors);
            }
            geometry = refineGeometry(image, source, initial, options, protectedIds, acceptEdit);
        }
        MosaicDesign result = ImageSampling.sampleDesign(image, geometry, source);
        Map<Integer, PieceAssignment> replacement = new TreeMap<>(result.getAssignments());
        for (var entry : replacement.entrySet()) {
            int id = entry.getKey();
            PieceAssignment refreshed = entry.getValue();
            PieceAssignment old = assignments.get(id);
            if (old != null && (matcher == null || fixedColors.containsKey(id))) {
                entry.setValue(old.withRepresentativeColor(refreshed.representativeColor()));
            } else if (matcher != null && refreshed.representativeColor() != null && refreshed.representativeColor().color() != null) {
                entry.setValue(refreshed.withMaterial(matcher.findNearestMaterial(refreshed.representativeColor())));
            } else if (old != null && old.material() != null) {
                // Do not erase an explicit material when a surviving piece becomes invisible during resampling.
                entry.setValue(old.withRepresentativeColor(refreshed.representativeColor()));
            }
        }
        result.setAssignments(replacement);
        return result;
    }

    /** Proposes a bounded round-robin subset of existing interior seams for a new video frame.
     * The existing contour guide and full snapshot validator are reused; no splitting, merging,
     * junction relocation or simplification loss allowance is performed. Explicit overrides are protected.
     * @param image current original-source frame
     * @param original current geometry and protected assignment snapshot
     * @param firstCandidate nonnegative rotating seam index
     * @param attempts maximum number of interior seams examined
     * @param minimumRelativeGain caller-selected fractional reduction in affected-piece loss, in [0,1]
     * @param palette optional fixed eligible palette for constrained scoring, null for unrestricted scoring
     * @param acceptTemporal final caller gate for an improving proposal, evaluated before commit
     * @return validated geometry, possibly unchanged, with all identities preserved
     * @throws IllegalArgumentException for invalid controls or incompatible source dimensions
     * @see <a href="../../../../README.md#geometryrefineradaptseams">Developer tutorial: bounded temporal seam adaptation</a>
     */
    public static MosaicGeometry adaptSeams(BufferedImage image, MosaicDesign original, long firstCandidate,
            int attempts, double minimumRelativeGain, MaterialCatalog palette,
            BiPredicate<PieceGeometry, PieceGeometry> acceptTemporal) {
        original.sourceTransformation().validateSource(image);
        if (firstCandidate < 0 || attempts < 0 || !(minimumRelativeGain >= 0 && minimumRelativeGain <= 1)) {
            throw new IllegalArgumentException("Invalid adaptation controls");
        }
        if (!(original.geometry() instanceof PieceGeometry initial) || attempts == 0) return original.geometry();
        var adjacency = new GeometryAdjacency(initial);
        var assignments = original.getAssignments();
        var seams = initial.boundaries().values().stream().filter(seam -> {
            var ids = adjacency.getIncidentPieceIds(seam.id());
            return ids.size() == 2 && ids.stream().noneMatch(id -> {
                var assignment = assignments.get(id);
                return assignment.manualArgb() != null || assignment.material() != null;
            });
        }).toList();
        if (seams.isEmpty()) return initial;
        var source = original.sourceTransformation();
        double scale = SeamGuide.calculateGuideScale(initial.domain().geometryWidth()
                * initial.domain().geometryHeight() / initial.pieceCount());
        var guide = new SeamGuide(image, source, initial, scale);
        var matcher = palette == null ? null : new MaterialColorMatcher(palette);
        PieceGeometry current = initial;
        int start = (int) (firstCandidate % seams.size());
        for (int i = 0; i < Math.min(attempts, seams.size()); i++) {
            Boundary seam = seams.get((int) (((long) start + i) % seams.size()));
            Boundary proposal = guide.proposeBoundary(seam, RefinementOptions.Style.CURVED);
            if (proposal.equals(seam)) continue;
            PieceGeometry candidate;
            try {
                candidate = BoundaryRefiner.reshapeBoundary(current, seam.id(), proposal.segments(), proposal.joins());
            } catch (IllegalArgumentException invalid) {
                continue;
            }
            var ids = adjacency.getIncidentPieceIds(seam.id());
            double before = matcher == null
                    ? PieceReconstructionEvaluator.calculateReconstructionError(image, current, source, ids)
                    : PieceReconstructionEvaluator.calculateMaterialConstrainedError(image, current, source, ids, matcher, Map.of());
            double after = matcher == null
                    ? PieceReconstructionEvaluator.calculateReconstructionError(image, candidate, source, ids)
                    : PieceReconstructionEvaluator.calculateMaterialConstrainedError(image, candidate, source, ids, matcher, Map.of());
            // Strict improvement even at a zero caller threshold; no additive tolerance near zero.
            if (after < before && before - after >= before * minimumRelativeGain && acceptTemporal.test(current, candidate)) current = candidate;
        }
        return current;
    }

    /** Proposes at most one beneficial fixed-count exchange using the existing cleanup and cut recovery.
     * The shared recovery search has its existing bounded sites per piece; the caller can disable this
     * more expensive operation independently of seam adaptation. No forced compensating cut is accepted.
     * @param image current original-source frame
     * @param original current geometry and explicit protected assignments
     * @param minimumRelativeGain minimum fractional total affected-piece error reduction
     * @param palette fixed eligible palette, null for unrestricted scoring
     * @param temporarilyProtected pieces under temporal cooldown
     * @param candidateLimit maximum eligible cleanup origins, neighbors and recovery regions per search
     * @return unchanged or fully validated fixed-count geometry
     * @throws IllegalArgumentException if source or gain controls are invalid
     * @see <a href="../../../../README.md#geometryrefineradaptexchange">Developer tutorial: fixed-count temporal exchange</a>
     */
    public static PieceGeometry adaptExchange(BufferedImage image, MosaicDesign original, double minimumRelativeGain,
            MaterialCatalog palette, Set<Integer> temporarilyProtected, int candidateLimit) {
        original.sourceTransformation().validateSource(image);
        if (!(minimumRelativeGain >= 0 && minimumRelativeGain <= 1)
                || !(original.geometry() instanceof PieceGeometry geometry)) throw new IllegalArgumentException("Invalid exchange controls");
        var protectedIds = new TreeSet<>(temporarilyProtected);
        original.getAssignments().forEach((id, assignment) -> {
            if (assignment.manualArgb() != null || assignment.material() != null) protectedIds.add(id);
        });
        var matcher = palette == null ? null : new MaterialColorMatcher(palette);
        var source = original.sourceTransformation();
        return PieceCleanup.refineCount(image, source, geometry, geometry.pieceCount(), protectedIds, (before, after) -> {
            if (after.pieceCount() != before.pieceCount()) return false;
            var oldIds = findChangedPieceIds(before, after);
            var newIds = findChangedPieceIds(after, before);
            // Do not alter protected shapes even through a shared junction insertion.
            if (oldIds.stream().anyMatch(protectedIds::contains)) return false;
            double oldLoss = matcher == null ? PieceReconstructionEvaluator.calculateReconstructionError(image, before, source, oldIds)
                    : PieceReconstructionEvaluator.calculateMaterialConstrainedError(image, before, source, oldIds, matcher, Map.of());
            double newLoss = matcher == null ? PieceReconstructionEvaluator.calculateReconstructionError(image, after, source, newIds)
                    : PieceReconstructionEvaluator.calculateMaterialConstrainedError(image, after, source, newIds, matcher, Map.of());
            return newLoss < oldLoss && oldLoss - newLoss >= oldLoss * minimumRelativeGain;
        }, candidateLimit);
    }

    /** Identifies pieces whose paths changed or whose identities disappeared from the comparison.
     * Invoke in both directions to identify newly allocated pieces as well as retired ones.
     * @param before partition containing the queried pieces
     * @param after comparison partition
     * @return stable ID-ordered set of affected pieces
     * @see <a href="../../../../README.md#geometryrefinerfindchangedpieceids">Developer tutorial: GeometryRefiner.findChangedPieceIds</a>
     */
    public static Set<Integer> findChangedPieceIds(PieceGeometry before, PieceGeometry after) {
        var ids = new TreeSet<Integer>();
        before.pieces().keySet().stream().filter(id -> pieceChanged(before, after, id)).forEach(ids::add);
        return Collections.unmodifiableSet(ids);
    }

    /** Executes the approved cleanup, simplification, source-guided fitting and optional junction movement.
     * @param image original source
     * @param source original-source mapping
     * @param geometry validated explicit partition
     * @param options selected refinement style and count controls
     * @param protectedIds existing overridden pieces ineligible for topology changes
     * @param acceptEdit policy for validated candidate geometry
     * @return refined valid geometry
     * @see <a href="../../../../README.md#geometryrefinerrefinegeometry">Developer tutorial: geometry edits</a>
     */
    private static PieceGeometry refineGeometry(BufferedImage image, SourceTransformation source, PieceGeometry geometry,
            RefinementOptions options, Set<Integer> protectedIds, BiPredicate<PieceGeometry, PieceGeometry> acceptEdit) {
        int target = options.targetPieces() == 0 ? geometry.pieceCount() : options.targetPieces();
        if (options.allowPieceCountChanges()) geometry = PieceCleanup.refineCount(image, source, geometry, target, protectedIds, acceptEdit);
        double guideScale = SeamGuide.calculateGuideScale(geometry.domain().geometryWidth() * geometry.domain().geometryHeight() / target);
        geometry = BoundarySimplifier.joinChains(geometry);
        var adjacency = new GeometryAdjacency(geometry);
        var guide = new SeamGuide(image, source, geometry, guideScale);
        List<Boundary> proposals = new ArrayList<>();
        for (Boundary seam : geometry.boundaries().values()) {
            if (adjacency.getIncidentPieceIds(seam.id()).size() != 2) continue;
            Boundary candidate = guide.proposeBoundary(seam, options.style());
            if (!candidate.equals(seam)) proposals.add(candidate);
        }
        PieceGeometry initial = geometry;
        geometry = BoundaryRefiner.applyCandidates(geometry, proposals, acceptEdit);
        // As in historical SharedSeamRefiner, a rejected curve can still admit conservative straight simplification.
        List<Boundary> fallback = new ArrayList<>();
        for (Boundary seam : initial.boundaries().values()) {
            if (adjacency.getIncidentPieceIds(seam.id()).size() != 2 || !geometry.boundaries().get(seam.id()).equals(seam)) continue;
            Boundary candidate = guide.simplifyOriginalBoundary(seam);
            if (!candidate.equals(seam)) fallback.add(candidate);
        }
        geometry = BoundaryRefiner.applyCandidates(geometry, fallback, acceptEdit);
        if (options.style() == RefinementOptions.Style.FLOWING) geometry = JunctionRefinement.refine(geometry, guideScale, guide, acceptEdit);
        return geometry;
    }

    /** Accepts a local fidelity improvement or spends an existing, non-replenishing simplification allowance.
     * @param image original source
     * @param source original-source mapping
     * @param before validated current partition
     * @param after validated candidate partition
     * @param remainingAllowance remaining per-starting-piece loss budget; changed only on acceptance
     * @return true if the edit improves reconstruction or simplifies geometry within its affected-piece budget
     * @see <a href="../../../../README.md#geometryrefineracceptunrestrictededit">Developer tutorial: bounded local edit acceptance</a>
     */
    static boolean acceptUnrestrictedEdit(BufferedImage image, SourceTransformation source, PieceGeometry before,
            PieceGeometry after, Map<Integer, Double> remainingAllowance) {
        Set<Integer> oldIds = findChangedPieceIds(before, after);
        Set<Integer> newIds = findChangedPieceIds(after, before);
        double previous = PieceReconstructionEvaluator.calculateReconstructionError(image, before, source, oldIds);
        double candidate = PieceReconstructionEvaluator.calculateReconstructionError(image, after, source, newIds);
        boolean simpler = isSimpler(before, after);
        if (candidate < previous) return true;
        if (!simpler) return false;
        if (candidate == previous) return true;
        double increase = candidate - previous;
        double remaining = oldIds.stream().mapToDouble(id -> remainingAllowance.getOrDefault(id, 0.0)).sum();
        // No additive tolerance or division by the original loss: an exact zero gives no degradation budget.
        if (increase > remaining || increase > previous * SIMPLIFICATION_LOSS_FRACTION) return false;
        // Positive increases spend the starting budget; improvements do not replenish it. New IDs inherit no credit.
        double fractionLeft = (remaining - increase) / remaining;
        for (int id : oldIds) {
            if (remainingAllowance.containsKey(id)) {
                remainingAllowance.put(id, remainingAllowance.get(id) * fractionLeft);
            }
        }
        return true;
    }

    /** Compares cutting representation complexity lexicographically: fewer segments, then fewer Bézier controls.
     * @param before current partition
     * @param after candidate partition
     * @return true only if the number of unique cutting primitives or, at equal count, controls decreases
     * @see <a href="../../../../README.md#geometryrefinerissimpler">Developer tutorial: defining simpler cuts</a>
     */
    private static boolean isSimpler(PieceGeometry before, PieceGeometry after) {
        long oldSegments = before.boundaries().values().stream().mapToLong(b -> b.segments().size()).sum();
        long newSegments = after.boundaries().values().stream().mapToLong(b -> b.segments().size()).sum();
        if (oldSegments != newSegments) return newSegments < oldSegments;
        return countCurveControls(after) < countCurveControls(before);
    }

    /** Counts the additional control points needed to specify the unique cutting curves.
     * @param geometry validated partition
     * @return control point count (zero for lines, one for quadratics, two for cubics)
     */
    private static long countCurveControls(PieceGeometry geometry) {
        return geometry.boundaries().values().stream().flatMap(b -> b.segments().stream()).mapToLong(segment -> switch (segment) {
            case CurveSegment.Line ignored -> 0;
            case CurveSegment.Quadratic ignored -> 1;
            case CurveSegment.Cubic ignored -> 2;
        }).sum();
    }

    /** Compares both sides of the entire edit using only changed or retired/introduced pieces.
     * The palette stays fixed. Each eligible mean is matched to its nearest swatch under the same protected-color policy.
     * @param image original source
     * @param source mapping
     * @param before current valid partition
     * @param after proposed valid partition
     * @param matcher fixed palette
     * @param fixedColors protected override colors
     * @return true if the computed total affected-piece loss does not increase
     * @see <a href="../../../../README.md#geometryrefineracceptconstrainededit">Developer tutorial: total-cost acceptance</a>
     */
    private static boolean acceptConstrainedEdit(BufferedImage image, SourceTransformation source, PieceGeometry before,
            PieceGeometry after, MaterialColorMatcher matcher, Map<Integer, Integer> fixedColors) {
        Set<Integer> oldIds = findChangedPieceIds(before, after);
        Set<Integer> newIds = findChangedPieceIds(after, before);
        double previous = PieceReconstructionEvaluator.calculateMaterialConstrainedError(image, before, source, oldIds, matcher, fixedColors);
        double candidate = PieceReconstructionEvaluator.calculateMaterialConstrainedError(image, after, source, newIds, matcher, fixedColors);
        return candidate <= previous;
    }

    /** Detects changed piece paths from authoritative references, segment controls and vertex positions.
     * A conservative change indication for an equivalent resegmentation is harmless; it is simply rescored.
     * @param before partition containing the piece
     * @param after comparison partition, possibly lacking that ID
     * @param id piece identity in the first partition
     * @return true if the represented boundary records or endpoint locations changed
     * @see <a href="../../../../README.md#geometryrefinerpiecechanged">Developer tutorial: identifying affected pieces</a>
     */
    private static boolean pieceChanged(PieceGeometry before, PieceGeometry after, int id) {
        Piece piece = before.pieces().get(id);
        if (!piece.equals(after.pieces().get(id))) return true;
        for (var loop : piece.loops()) for (BoundaryReference ref : loop) {
            Boundary boundary = before.boundaries().get(ref.boundaryId());
            if (!boundary.equals(after.boundaries().get(ref.boundaryId()))) return true;
            if (!before.vertices().get(boundary.startVertexId()).equals(after.vertices().get(boundary.startVertexId()))
                    || !before.vertices().get(boundary.endVertexId()).equals(after.vertices().get(boundary.endVertexId()))) return true;
        }
        return false;
    }

    /** Converts implicit tiles only for unrestricted callers requesting refinement; preserves row-major IDs and original tile extents.
     * @param geometry original partition or grid
     * @return ordinary explicit validated geometry
     */
    private static PieceGeometry explicitGeometry(MosaicGeometry geometry) {
        if (geometry instanceof PieceGeometry pieces) return pieces;
        TileGrid grid = (TileGrid) geometry;
        List<Rectangle> rectangles = new ArrayList<>();
        for (int row = 0; row < grid.rows(); row++) for (int col = 0; col < grid.columns(); col++) rectangles.add(grid.tileBounds(row, col));
        return RectangularPartitionBuilder.createGeometry(grid.domain(), rectangles);
    }
}
