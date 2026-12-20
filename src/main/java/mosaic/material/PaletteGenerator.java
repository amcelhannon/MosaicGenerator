package mosaic.material;

import java.awt.geom.Area;
import java.util.*;
import mosaic.color.Oklab;
import mosaic.geometry.AreaMath;
import mosaic.geometry.CoordinateConversion;
import mosaic.geometry.PiecePathBuilder;
import mosaic.model.*;

/** Deterministic weighted facility selection over eligible swatches; geometry and samples are never mutated.
 * Greedy palette reduction is informed by the supplied historical PaletteReducer, but this implementation
 * evaluates original unquantized means directly and adds an independently designed single-swap sweep.
 * See the root README.md (mathematical provenance) for the exact loss derivation and attribution. */
public final class PaletteGenerator {
    /** One original unquantized sample and its visible original-source area.
     * @param mean original perceptual representative
     * @param weight geometric area times sampled opacity, in original pixel units
     */
    private record WeightedSample(Oklab mean, double weight) {}
    /** Utility class. */
    private PaletteGenerator() {}

    /** Selects up to the requested number of existing products by greedy weighted loss reduction,
     * followed by one deterministic single-swap improvement sweep. The result is a heuristic subset,
     * not a proof of a globally optimal palette. Manual and invisible/absent samples are excluded.
     * @param design sampled mosaic
     * @param catalog candidate products
     * @param maximumSize positive palette limit
     * @return immutable subset retaining original catalog identity; empty when no eligible samples exist
     * @throws IllegalArgumentException for a nonpositive limit or empty catalog with eligible samples
     * @see <a href="../../../../README.md#palettegeneratorselectpalette">Developer tutorial: selectPalette</a>
     */
    public static MaterialCatalog selectPalette(MosaicDesign design, MaterialCatalog catalog, int maximumSize) {
        if (maximumSize <= 0) throw new IllegalArgumentException("Palette limit must be positive");
        Objects.requireNonNull(catalog, "catalog");
        List<WeightedSample> samples = collectSamples(design);
        if (samples.isEmpty()) return new MaterialCatalog(catalog.id(), List.of());
        var matcher = new MaterialColorMatcher(catalog);
        int candidateCount = catalog.materials().size();
        List<Integer> selected = new ArrayList<>();
        boolean[] selectedCandidates = new boolean[candidateCount];
        double[] nearestSquaredDistances = new double[samples.size()];
        Arrays.fill(nearestSquaredDistances, Double.POSITIVE_INFINITY);
        double loss = Double.POSITIVE_INFINITY;
        // Each accepted addition decreases nearest-swatches loss. Strict comparison keeps the earliest ID on ties.
        while (selected.size() < Math.min(maximumSize, candidateCount)) {
            int bestCandidateIndex = -1;
            double bestLoss = loss;
            for (int candidate = 0; candidate < candidateCount; candidate++) {
                if (selectedCandidates[candidate]) continue;
                double candidateLoss = calculateCandidateLoss(samples, nearestSquaredDistances, matcher.colorAt(
                        candidate));
                if (candidateLoss < bestLoss) {
                    bestCandidateIndex = candidate;
                    bestLoss = candidateLoss;
                }
            }
            if (bestCandidateIndex < 0) break;
            selected.add(bestCandidateIndex);
            selectedCandidates[bestCandidateIndex] = true;
            updateNearest(samples, nearestSquaredDistances, matcher.colorAt(bestCandidateIndex));
            loss = bestLoss;
        }
        improveBySwaps(samples, matcher, selected, selectedCandidates, loss);
        return new MaterialCatalog(catalog.id(), selected.stream().map(catalog.materials()::get).toList());
    }

    /** Generates candidate virtual swatches from distinct opaque display encodings of original means,
     * then uses the same catalog-subset selector. Conversion does not modify the scored representatives.
     * @param design sampled mosaic
     * @param catalogId stable caller-managed namespace for this generated palette
     * @param maximumSize positive palette limit
     * @return virtual (not commercial) material palette
     * @throws IllegalArgumentException for invalid namespace or nonpositive limit
     * @see <a href="../../../../README.md#palettegeneratorgeneratepalette">Developer tutorial: generatePalette</a>
     */
    public static MaterialCatalog generatePalette(MosaicDesign design, String catalogId, int maximumSize) {
        Map<String, MosaicMaterial> candidates = new TreeMap<>();
        for (PieceAssignment assignment : design.getAssignments().values()) {
            if (!MaterialToPieceAssigner.isEligible(assignment)) continue;
            int argb = assignment.representativeColor().color().toArgb(1);
            String id = String.format(Locale.ROOT, "%08X", argb);
            candidates.putIfAbsent(id, new MosaicMaterial(catalogId, id, "Virtual " + id, null, argb));
        }
        return selectPalette(design, new MaterialCatalog(catalogId, List.copyOf(candidates.values())), maximumSize);
    }

    /** Calculates assignment-dependent excess loss for hypothetical nearest eligible palette assignments.
     * This excludes unrestricted within-piece scatter and preserved manual/invisible overrides.
     * @param design sampled mosaic
     * @param palette eligible material colors
     * @return sum of visible original-source areas times squared mean-to-nearest-swatch distance
     * @throws IllegalArgumentException for an empty palette with eligible samples
     * @see <a href="../../../../README.md#palettegeneratorcalculatepaletteloss">Developer tutorial: palette excess loss</a>
     */
    public static double calculatePaletteLoss(MosaicDesign design, MaterialCatalog palette) {
        List<WeightedSample> samples = collectSamples(design);
        Objects.requireNonNull(palette, "palette");
        if (samples.isEmpty()) return 0;
        var matcher = new MaterialColorMatcher(palette);
        double loss = 0;
        for (WeightedSample sample : samples) loss += sample.weight() * sample.mean().squaredDistance(matcher.findNearestColor(sample.mean()));
        return loss;
    }

    /** Measures original-source areas without resampling or converting means to encoded RGB.
     * @param design complete assignments and geometry
     * @return eligible weighted means in piece-ID order
     * @see <a href="../../../../README.md#palettegeneratorcollectsamples">Developer tutorial: collectSamples</a>
     */
    private static List<WeightedSample> collectSamples(MosaicDesign design) {
        var source = design.sourceTransformation();
        var geometry = design.geometry();
        var transform = CoordinateConversion.createSourceTransform(source);
        List<WeightedSample> samples = new ArrayList<>();
        for (var entry : design.getAssignments().entrySet()) {
            PieceAssignment assignment = entry.getValue();
            if (!MaterialToPieceAssigner.isEligible(assignment)) continue;
            int id = entry.getKey();
            double area = switch (geometry) {
                case TileGrid grid -> {
                    int index = id - 1;
                    var bounds = source.toSourceBounds(grid.tileBounds(index / grid.columns(), index % grid.columns()));
                    yield bounds.getWidth() * bounds.getHeight();
                }
                case PieceGeometry pieces -> {
                    var path = PiecePathBuilder.createPiecePath(pieces, pieces.pieces().get(id));
                    path.transform(transform);
                    yield AreaMath.calculateArea(new Area(path));
                }
            };
            RepresentativeColor sample = assignment.representativeColor();
            samples.add(new WeightedSample(sample.color(), area * sample.opacity()));
        }
        return samples;
    }

    /** Evaluates a single added swatch against current nearest distances, without a dense distance table.
     * @param samples weighted original means
     * @param nearestSquaredDistances current per-sample minimum squared distance
     * @param color proposed swatch
     * @return resulting assignment-dependent loss
     * @see <a href="../../../../README.md#palettegeneratorcalculatecandidateloss">Developer tutorial: calculateCandidateLoss</a>
     */
    private static double calculateCandidateLoss(List<WeightedSample> samples, double[] nearestSquaredDistances,
            Oklab color) {
        double loss = 0;
        for (int i = 0; i < samples.size(); i++) {
            WeightedSample sample = samples.get(i);
            loss += sample.weight() * Math.min(nearestSquaredDistances[i], sample.mean().squaredDistance(color));
        }
        return loss;
    }

    /** Incorporates one selected swatch into the current nearest distances.
     * @param samples weighted original means
     * @param nearestSquaredDistances mutable per-sample nearest distances
     * @param color selected swatch
     */
    private static void updateNearest(List<WeightedSample> samples, double[] nearestSquaredDistances, Oklab color) {
        for (int i = 0; i < samples.size(); i++)
            nearestSquaredDistances[i] = Math.min(nearestSquaredDistances[i], samples.get(i).mean().squaredDistance(
                    color));
    }

    /** Visits each selected slot once in greedy selection order. Recomputes nearest distances without
     * that slot and accepts the best strictly improving unused replacement, retaining the lowest ID on ties.
     * A single sweep is a bounded improvement pass, not convergence to a local or global optimum.
     * @param samples weighted means
     * @param matcher prepared candidate colors
     * @param selected mutable selected indices in insertion order
     * @param selectedCandidates membership flags, updated with selected indices
     * @param loss current nearest-palette loss
     * @see <a href="../../../../README.md#palettegeneratorimprovebyswaps">Developer tutorial: improveBySwaps</a>
     */
    private static void improveBySwaps(List<WeightedSample> samples, MaterialColorMatcher matcher,
                                       List<Integer> selected, boolean[] selectedCandidates, double loss) {
        double[] nearestSquaredDistances = new double[samples.size()];
        for (int slot = 0; slot < selected.size(); slot++) {
            Arrays.fill(nearestSquaredDistances, Double.POSITIVE_INFINITY);
            for (int i = 0; i < selected.size(); i++) {
                if (i != slot) updateNearest(samples, nearestSquaredDistances, matcher.colorAt(selected.get(i)));
            }
            int bestCandidateIndex = -1;
            double bestLoss = loss;
            for (int candidate = 0; candidate < selectedCandidates.length; candidate++) {
                if (selectedCandidates[candidate]) continue;
                double candidateLoss = calculateCandidateLoss(samples, nearestSquaredDistances, matcher.colorAt(
                        candidate));
                if (candidateLoss < bestLoss) {
                    bestCandidateIndex = candidate;
                    bestLoss = candidateLoss;
                }
            }
            if (bestCandidateIndex >= 0) {
                selectedCandidates[selected.set(slot, bestCandidateIndex)] = false;
                selectedCandidates[bestCandidateIndex] = true;
                loss = bestLoss;
            }
        }
    }
}
