package mosaic.model;

import java.util.List;

/** Immutable loop description of a piece. Intended to describe one connected region with an outer loop
 * and zero or more holes; enclosure, connectivity and partition validity are checked by PieceGeometry.
 * @param id positive piece identity
 * @param outerLoop ordered directed outer boundary references, defensively copied
 * @param innerLoops zero or more enclosed hole loops, defensively copied including nested lists
 */
public record Piece(int id, List<BoundaryReference> outerLoop, List<List<BoundaryReference>> innerLoops) {
    /** Copies loop structure and rejects empty loops; topology is checked with the containing geometry. */
    public Piece {
        if (id <= 0) throw new IllegalArgumentException("Piece ID must be positive");
        outerLoop = List.copyOf(outerLoop);
        innerLoops = innerLoops.stream().map(List::copyOf).toList();
        if (outerLoop.isEmpty() || innerLoops.stream().anyMatch(List::isEmpty)) {
            throw new IllegalArgumentException("Piece boundary loops cannot be empty");
        }
    }

    /** Returns all boundary loops, outer loop first.
     * @return immutable outer-first list of immutable boundary-reference loops
     */
    public List<List<BoundaryReference>> loops() {
        return java.util.stream.Stream.concat(java.util.stream.Stream.of(outerLoop), innerLoops.stream()).toList();
    }
}
