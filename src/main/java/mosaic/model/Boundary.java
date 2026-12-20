package mosaic.model;

import java.util.List;

/** Shared boundary with authoritative endpoint vertex IDs and optional internal joins.
 * @param id positive boundary identity
 * @param startVertexId identity of the forward seam start
 * @param endVertexId identity of the forward seam endpoint
 * @param segments ordered curve segments in forward traversal order
 * @param joins ordered interior segment junctions, one fewer than segment count
 */
public record Boundary(int id, int startVertexId, int endVertexId,
                       List<CurveSegment> segments, List<Point> joins) {
    /** Copies segment and join lists and checks IDs and segment count. Adjacent segments share the
     * corresponding join by representation; endpoint existence and seam validity are checked
     * by the enclosing PieceGeometry. */
    public Boundary {
        if (id <= 0 || startVertexId <= 0 || endVertexId <= 0) {
            throw new IllegalArgumentException("Boundary and vertex IDs must be positive");
        }
        segments = List.copyOf(segments);
        joins = List.copyOf(joins);
        if (segments.isEmpty() || joins.size() != segments.size() - 1) {
            throw new IllegalArgumentException("Boundary must have one join between each pair of segments");
        }
    }

    /** Returns the start vertex in the requested traversal direction.
     * @param reversed true to traverse the boundary from its stored end to its stored start
     * @return stored start ID for forward traversal, otherwise stored end ID
     */
    public int directedStartVertexId(boolean reversed) { return reversed ? endVertexId : startVertexId; }

    /** Returns the end vertex in the requested traversal direction.
     * @param reversed true to traverse the boundary from its stored end to its stored start
     * @return stored end ID for forward traversal, otherwise stored start ID
     */
    public int directedEndVertexId(boolean reversed) { return reversed ? startVertexId : endVertexId; }

    /** Creates one straight boundary between two identified vertices.
     * @param id positive boundary identity
     * @param startVertexId identity of the forward seam start
     * @param endVertexId identity of the forward seam endpoint
     * @return single-segment shared line boundary
     */
    public static Boundary line(int id, int startVertexId, int endVertexId) {
        return new Boundary(id, startVertexId, endVertexId, List.of(new CurveSegment.Line()), List.of());
    }
}
