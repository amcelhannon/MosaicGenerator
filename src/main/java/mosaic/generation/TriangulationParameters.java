package mosaic.generation;

/** Requested upper bound for the number of triangular pieces.
 * @param targetPieces desired piece count, at least two to cover the rectangular domain
 */
public record TriangulationParameters(int targetPieces) {
    /** Rejects targets too small to triangulate the entire rectangular domain. */
    public TriangulationParameters {
        if (targetPieces < 2) throw new IllegalArgumentException("Triangulation requires at least two pieces");
    }
}
