package mosaic.model;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.IntStream;
import mosaic.geometry.GeometryValidation;

/** Validated immutable explicit topology. Each boundary is stored once and referenced by its incident pieces.
 * The canonical constructor copies collections before checking IDs and partition validity. Validation
 * uses the numerical policy in {@link mosaic.geometry.GeometryValidation}, not an exact curve proof.
 * Contained records and their nested lists are immutable; edits return new snapshots.
 * @param domain reference design dimensions and normalized-coordinate convention
 * @param vertices vertex IDs mapped to immutable endpoint records
 * @param boundaries boundary IDs mapped to their immutable seam records
 * @param pieces piece IDs mapped to immutable piece records
 * @param highestPieceId caller-supplied piece ID high-water mark, at least the largest present ID; editing operations preserve retired IDs
 * @param highestBoundaryId caller-supplied boundary ID high-water mark, at least the largest present ID; editing operations preserve retired IDs
 */
public record PieceGeometry(DesignDomain domain, Map<Integer, Vertex> vertices,
                            Map<Integer, Boundary> boundaries, Map<Integer, Piece> pieces,
                            int highestPieceId, int highestBoundaryId)
        implements MosaicGeometry {
    /** Initializes identity counters from a newly generated partition.
     * @param domain reference design dimensions and normalized-coordinate convention
     * @param vertices vertex IDs mapped to immutable endpoint records
     * @param boundaries boundary IDs mapped to their immutable seam records
     * @param pieces piece IDs mapped to immutable piece records
     */
    public PieceGeometry(DesignDomain domain, Map<Integer, Vertex> vertices,
                         Map<Integer, Boundary> boundaries, Map<Integer, Piece> pieces) {
        this(domain, vertices, boundaries, pieces, highestId(pieces), highestId(boundaries));
    }

    /** Returns the largest allocated key, or zero for an empty map.
     * @param entries identity-keyed entries to inspect
     * @return largest existing identity, or zero for an empty map
     */
    private static int highestId(Map<Integer, ?> entries) {
        return entries.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
    }

    /** Snapshots the identity maps in stable order, checks key/record agreement and ID counters,
     * and validates the detached topology before publication. Historical counter accuracy cannot
     * be reconstructed from the current maps alone. */
    public PieceGeometry {
        Objects.requireNonNull(domain, "domain");
        vertices = Collections.unmodifiableMap(new TreeMap<>(vertices));
        boundaries = Collections.unmodifiableMap(new TreeMap<>(boundaries));
        pieces = Collections.unmodifiableMap(new TreeMap<>(pieces));
        if (highestPieceId < highestId(pieces) || highestBoundaryId < highestId(boundaries)) {
            throw new IllegalArgumentException("Identity counters must cover existing IDs");
        }
        if (pieces.isEmpty()) throw new IllegalArgumentException("Geometry requires at least one piece");
        vertices.forEach((id, vertex) -> { if (id != vertex.id()) throw new IllegalArgumentException("Vertex key mismatch"); });
        boundaries.forEach((id, boundary) -> { if (id != boundary.id()) throw new IllegalArgumentException("Boundary key mismatch"); });
        pieces.forEach((id, piece) -> { if (id != piece.id()) throw new IllegalArgumentException("Piece key mismatch"); });
        GeometryValidation.validatePartition(domain, vertices, boundaries, pieces);
    }

    /** Returns the number of pieces.
     * @return number of pieces in this partition
     */
    @Override public int pieceCount() { return pieces.size(); }

    /** Returns piece IDs in ascending order.
     * @return stream of the existing piece IDs, sorted numerically
     */
    @Override public IntStream pieceIds() { return pieces.keySet().stream().mapToInt(Integer::intValue); }
}
