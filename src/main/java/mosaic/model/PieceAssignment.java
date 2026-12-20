package mosaic.model;

import java.util.Optional;
import java.util.Objects;
import mosaic.material.MosaicMaterial;

/** Sampled representative and at most one explicit override. An absent sample is not a transparent sample.
 * @param representativeColor original sampled color, null when not sampled or no geometric coverage
 * @param manualArgb explicit straight-alpha color, null when no manual override
 * @param material selected material, null when no material override
 */
public record PieceAssignment(RepresentativeColor representativeColor, Integer manualArgb, MosaicMaterial material) {
    /** Rejects simultaneous manual and material overrides.
     * @throws IllegalArgumentException if both overrides are present
     */
    public PieceAssignment {
        if (manualArgb != null && material != null) throw new IllegalArgumentException("Conflicting color overrides");
    }

    /** Creates an assignment from a sample, with no override.
     * @param representativeColor sampled representative, null when no sample exists
     * @return unrestricted assignment
     */
    public static PieceAssignment sampled(RepresentativeColor representativeColor) {
        return new PieceAssignment(representativeColor, null, null);
    }

    /** Creates a manual assignment without a sampled representative.
     * @param argb caller-selected straight-alpha display color
     * @return manual assignment with absent sample
     */
    public static PieceAssignment manual(int argb) { return sampled(null).withManualColor(argb); }

    /** Replaces any override with a manual color, preserving the sample.
     * @param argb caller-selected straight-alpha color including explicit display alpha
     * @return new assignment
     * @see <a href="../../../../README.md#pieceassignmentwithmanualcolor">Developer tutorial: withManualColor</a>
     */
    public PieceAssignment withManualColor(int argb) { return new PieceAssignment(representativeColor, argb, null); }

    /** Replaces any override with a material, preserving the sample.
     * @param selected non-null caller-selected eligible material
     * @return new assignment
     * @throws NullPointerException if selected is null
     * @see <a href="../../../../README.md#pieceassignmentwithmaterial">Developer tutorial: withMaterial</a>
     */
    public PieceAssignment withMaterial(MosaicMaterial selected) {
        return new PieceAssignment(representativeColor, null, Objects.requireNonNull(selected));
    }

    /** Removes either override without changing the sample.
     * @return unrestricted assignment
     * @see <a href="../../../../README.md#pieceassignmentwithoutoverride">Developer tutorial: withoutOverride</a>
     */
    public PieceAssignment withoutOverride() { return sampled(representativeColor); }

    /** Replaces the sample without changing the explicit override.
     * @param sample new representative, or null for no sample
     * @return assignment with updated sample and existing override
     * @see <a href="../../../../README.md#pieceassignmentwithrepresentativecolor">Developer tutorial: withRepresentativeColor</a>
     */
    public PieceAssignment withRepresentativeColor(RepresentativeColor sample) {
        return new PieceAssignment(sample, manualArgb, material);
    }

    /** Returns whether a material override exists.
     * @return true for a selected material
     */
    public boolean hasMaterial() { return material != null; }

    /** Returns the selected material if one exists.
     * @return optional material
     */
    public Optional<MosaicMaterial> assignedMaterial() { return Optional.ofNullable(material); }

    /** Returns the manual color, material swatch, or encoded sample, in that order.
     * The override's own display alpha is authoritative; sampled opacity is not a physical material property.
     * An absent sample with no override has no visible preview, just like a transparent sample.
     * @return packed straight-alpha preview color
     * @see <a href="../../../../README.md#pieceassignmentdisplayargb">Developer tutorial: displayArgb</a>
     */
    public int displayArgb() {
        if (manualArgb != null) return manualArgb;
        if (material != null) return material.argb();
        return representativeColor == null ? 0 : representativeColor.displayArgb();
    }
}
