package mosaic.model;

/** Identified junction; boundaries refer to this point rather than storing duplicate endpoints.
 * @param id positive vertex identity
 * @param point finite point in uniformly scaled geometry coordinates
 */
public record Vertex(int id, Point point) {
    /** Validates the vertex identity and point. */
    public Vertex {
        if (id <= 0) throw new IllegalArgumentException("Vertex ID must be positive");
        java.util.Objects.requireNonNull(point, "point");
    }
}
