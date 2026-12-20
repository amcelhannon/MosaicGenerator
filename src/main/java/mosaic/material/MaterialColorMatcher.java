package mosaic.material;

import java.util.List;
import java.util.Objects;
import mosaic.color.Oklab;
import mosaic.model.RepresentativeColor;

/** Operation-local prepared swatches for squared Oklab matching. Alpha does not enter color distance;
 * eligibility and physical/display opacity are separate policies. */
public final class MaterialColorMatcher {
    /** Catalog ordered by local ID, used for deterministic ties. */
    private final MaterialCatalog catalog;
    /** Decoded swatches in matching catalog order. */
    private final List<Oklab> colors;

    /** Prepares the immutable catalog once, without changing its authoritative encoded swatches.
     * @param catalog nonempty eligible catalog or palette
     * @throws IllegalArgumentException for an empty catalog
     * @throws NullPointerException for a null catalog
     */
    public MaterialColorMatcher(MaterialCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
        if (catalog.materials().isEmpty()) throw new IllegalArgumentException("Empty material catalog");
        colors = catalog.materials().stream().map(material -> Oklab.fromArgb(material.argb())).toList();
    }

    /** Finds the closest swatch to a visible original mean; exact ties retain the first local ID.
     * @param representative sampled color with positive visible weight
     * @return nearest catalog material
     * @throws IllegalArgumentException for an absent or invisible representative
     * @see <a href="../../../../README.md#materialcolormatcherfindnearestmaterial">Developer tutorial: findNearestMaterial</a>
     */
    public MosaicMaterial findNearestMaterial(RepresentativeColor representative) {
        if (representative == null || representative.color() == null) throw new IllegalArgumentException("No visible sample to match");
        return catalog.materials().get(findNearestIndex(representative.color()));
    }

    /** Returns the nearest decoded swatch for constrained loss calculations.
     * @param mean unquantized visible Oklab mean
     * @return decoded catalog swatch
     * @throws NullPointerException for a null mean
     */
    public Oklab findNearestColor(Oklab mean) {
        return colors.get(findNearestIndex(mean));
    }

    /** Finds the least squared distance using the authoritative Oklab distance operation.
     * @param mean original unquantized mean
     * @return index in ID order
     */
    private int findNearestIndex(Oklab mean) {
        int best = 0;
        double distance = mean.squaredDistance(colors.getFirst());
        for (int i = 1; i < colors.size(); i++) {
            double candidate = mean.squaredDistance(colors.get(i));
            if (candidate < distance) {
                best = i;
                distance = candidate;
            }
        }
        return best;
    }

    /** Gives the palette selector access to a prepared swatch, not a second conversion framework.
     * @param index catalog-order index
     * @return decoded Oklab swatch
     */
    Oklab colorAt(int index) { return colors.get(index); }
}
