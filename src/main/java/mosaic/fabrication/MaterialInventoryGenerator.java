package mosaic.fabrication;

import java.util.*;
import mosaic.material.MosaicMaterial;

/** Aggregates physical piece identities and areas by namespaced material; unresolved pieces are separate.
 * Net cutting area is not a purchasing estimate; stock sheet accounting is derived from actual layouts.
 */
public final class MaterialInventoryGenerator {
    /** One material group (null material identifies unresolved physical assignments).
     * @param material exact material definition or null
     * @param pieceIds stable included identities, sorted
     * @param nominalAreaMm2 total nominal area
     * @param netCutAreaMm2 total derived cutting area, even for diagnostic invalid pieces
     */
    public record Entry(MosaicMaterial material, List<Integer> pieceIds, double nominalAreaMm2, double netCutAreaMm2) {
        /** Copies the list for a detached result. */
        public Entry { pieceIds = List.copyOf(pieceIds); }
        /** Returns the count of pieces in this group.
         * @return count of pieces in this group
         */
        public int pieceCount() { return pieceIds.size(); }
    }
    /** Utility class. */
    private MaterialInventoryGenerator() {}

    /** Generates the inventory for every included physical piece, including unresolved materials.
     * @param geometry physical snapshot; omitted IDs are available separately on the snapshot
     * @return immutable entries ordered by first piece identity
     */
    public static List<Entry> generateInventory(FabricationGeometry geometry) {
        return generateInventory(geometry, geometry.pieces().keySet());
    }

    /** Groups a specified subset of the shared physical snapshot (used by assembly blocks).
     * @param geometry physical snapshot
     * @param ids included piece identities
     * @return immutable material-grouped count and area entries
     * @see <a href="../../../../README.md#materialinventorygeneratorgenerateinventory">Developer tutorial: material inventory</a>
     */
    static List<Entry> generateInventory(FabricationGeometry geometry, Collection<Integer> ids) {
        Map<MosaicMaterial, List<Integer>> groups = new LinkedHashMap<>();
        for (int id : new TreeSet<>(ids)) {
            var piece = geometry.pieces().get(id);
            if (piece == null) throw new IllegalArgumentException("Unknown included piece " + id);
            groups.computeIfAbsent(piece.material(), key -> new ArrayList<>()).add(id);
        }
        List<Entry> entries = new ArrayList<>();
        for (var group : groups.entrySet()) {
            double nominal = 0, net = 0;
            for (int id : group.getValue()) {
                var piece = geometry.pieces().get(id);
                nominal += piece.nominalAreaMm2();
                net += piece.netCutAreaMm2();
            }
            entries.add(new Entry(group.getKey(), group.getValue(), nominal, net));
        }
        return List.copyOf(entries);
    }
}
