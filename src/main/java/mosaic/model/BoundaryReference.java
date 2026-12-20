package mosaic.model;

/** References one shared boundary, optionally traversing it in reverse.
 * @param boundaryId positive identity of a shared seam
 * @param reversed true to traverse the boundary from its stored end to its stored start
 */
public record BoundaryReference(int boundaryId, boolean reversed) {
    /** Validates the boundary identifier. */
    public BoundaryReference {
        if (boundaryId <= 0) throw new IllegalArgumentException("Boundary ID must be positive");
    }
}
