package mosaic.material;

import java.util.*;

/** Immutable catalog or palette subset. Reuse a namespace only for the same catalog identity;
 * distinct products may have identical colors, codes or names. A subset retains its namespace.
 * @param id stable caller-managed namespace, unique among unrelated catalogs
 * @param materials immutable local-ID-ordered swatches, possibly empty
 */
public record MaterialCatalog(String id, List<MosaicMaterial> materials) {
    /** Validates ownership and unique local IDs, then copies and orders the swatches.
     * @throws IllegalArgumentException if the namespace is blank, a swatch belongs elsewhere or an ID repeats
     * @throws NullPointerException for null lists or members
     */
    public MaterialCatalog {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Catalog namespace must be nonblank");
        var ordered = new TreeMap<String, MosaicMaterial>();
        for (MosaicMaterial material : materials) {
            if (!id.equals(material.catalogId())) throw new IllegalArgumentException("Material belongs to another catalog");
            if (ordered.putIfAbsent(material.id(), material) != null) {
                throw new IllegalArgumentException("Duplicate material ID: " + material.id());
            }
        }
        materials = List.copyOf(ordered.values());
    }

    /** Rejects conflicting definitions of a shared identity across combined catalog/assignment data.
     * Identical definitions may occur repeatedly, for example when many pieces use one product.
     * @param materials material definitions from any namespaces
     * @throws IllegalArgumentException if identical identities have different definitions
     * @throws NullPointerException if the collection or a member is null
     * @see <a href="../../../../README.md#materialcatalogvalidatedefinitions">Developer tutorial: material identity and conflicts</a>
     */
    public static void validateDefinitions(Collection<MosaicMaterial> materials) {
        Map<String, Map<String, MosaicMaterial>> namespaces = new HashMap<>();
        for (MosaicMaterial material : materials) {
            var definitions = namespaces.computeIfAbsent(material.catalogId(), ignored -> new HashMap<>());
            MosaicMaterial previous = definitions.putIfAbsent(material.id(), material);
            if (previous != null && !previous.equals(material)) {
                throw new IllegalArgumentException("Conflicting material definition: " + material.catalogId() + "/" + material.id());
            }
        }
    }
}
