package mosaic.material;

/** Immutable named swatch. Catalog namespace and local ID identify a product; neither its name,
 * product code nor preview color is an identity. Preview alpha is not a physical property.
 * @param catalogId caller-managed stable catalog namespace
 * @param id nonblank local material identifier
 * @param displayName nonblank human-readable name
 * @param productCode original manufacturer code, null if unavailable
 * @param argb packed straight-alpha display swatch
 */
public record MosaicMaterial(String catalogId, String id, String displayName, String productCode, int argb) {
    /** Rejects missing identity/name and blank supplied product codes.
     * @throws IllegalArgumentException if a required field is blank or missing, or a supplied code is blank
     */
    public MosaicMaterial {
        if (catalogId == null || catalogId.isBlank() || id == null || id.isBlank()
                || displayName == null || displayName.isBlank() || productCode != null && productCode.isBlank()) {
            throw new IllegalArgumentException("Material requires a catalog namespace, local ID and display name; optional code must be nonblank");
        }
    }

    /** Tests identity independently of mutable-in-the-world product metadata.
     * @param other material to compare, or null
     * @return true if both catalog namespace and local ID coincide
     */
    public boolean hasSameIdentity(MosaicMaterial other) {
        return other != null && catalogId.equals(other.catalogId) && id.equals(other.id);
    }
}
