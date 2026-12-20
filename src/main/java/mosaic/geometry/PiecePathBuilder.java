package mosaic.geometry;

import java.awt.geom.Path2D;
import java.util.List;
import java.util.Map;
import mosaic.model.*;

/** Converts authoritative shared boundaries to native Java paths without flattening curves. Path construction
 * checks loop connectivity but does not replace full partition validation. */
public final class PiecePathBuilder {
    /** Utility class. */
    private PiecePathBuilder() {}

    /** Builds a piece path, including holes, using even-odd filling.
     * @param geometry geometry snapshot defining piece IDs, domain and topology
     * @param piece piece whose loop references resolve against the supplied geometry
     * @return new mutable closed-contour path in normalized geometry units using the even-odd winding rule
     */
    public static Path2D.Double createPiecePath(PieceGeometry geometry, Piece piece) {
        return createPiecePath(geometry.vertices(), geometry.boundaries(), piece);
    }

    /** Builds a filled path from candidate maps, without claiming they form a valid partition.
     * @param vertices endpoint records
     * @param boundaries candidate seams
     * @param piece candidate piece
     * @return even-odd filled path
     */
    static Path2D.Double createPiecePath(Map<Integer,Vertex> vertices, Map<Integer,Boundary> boundaries, Piece piece) {
        Path2D.Double path = new Path2D.Double(Path2D.WIND_EVEN_ODD);
        for (List<BoundaryReference> loop : piece.loops()) path.append(createLoopPath(vertices,boundaries,loop), false);
        return path;
    }

    /** Creates the native forward path of one authoritative seam, without closing open seams.
     * @param geometry validated geometry containing the boundary
     * @param boundaryId existing shared boundary identity
     * @return detached native path, closed only for a seam with coincident endpoint identity
     * @throws IllegalArgumentException if the identity is unknown
     * @see <a href="../../../../README.md#piecepathbuildercreateboundarypath">Developer tutorial: authoritative seam paths</a>
     */
    public static Path2D.Double createBoundaryPath(PieceGeometry geometry, int boundaryId) {
        Boundary boundary = geometry.boundaries().get(boundaryId);
        if (boundary == null) throw new IllegalArgumentException("Unknown boundary " + boundaryId);
        Point start = getVertexPoint(geometry.vertices(), boundary.startVertexId());
        Path2D.Double path = new Path2D.Double();
        path.moveTo(start.x(), start.y());
        appendBoundary(path, geometry.vertices(), boundary, false);
        if (boundary.startVertexId() == boundary.endVertexId()) path.closePath();
        return path;
    }

    /** Builds one closed loop and rejects missing references or disconnected junctions.
     * @param geometry geometry snapshot defining piece IDs, domain and topology
     * @param loop ordered directed boundary references forming a closed loop
     * @return new connected closed path in normalized geometry units
     */
    public static Path2D.Double createLoopPath(PieceGeometry geometry, List<BoundaryReference> loop) {
        return createLoopPath(geometry.vertices(), geometry.boundaries(), loop);
    }

    /** Builds a connected closed loop from candidate topology maps, without publishing a partition.
     * @param vertices vertex IDs mapped to immutable endpoint records
     * @param boundaries boundary IDs mapped to their immutable seam records
     * @param loop ordered directed boundary references forming a closed loop
     * @return new connected closed path in normalized geometry units
     */
    static Path2D.Double createLoopPath(Map<Integer, Vertex> vertices, Map<Integer, Boundary> boundaries,
                                        List<BoundaryReference> loop) {
        if (loop.isEmpty()) throw new IllegalArgumentException("Empty boundary loop");
        Path2D.Double path = new Path2D.Double();
        int firstVertexId = 0;
        int previousVertexId = 0;
        for (BoundaryReference reference : loop) {
            Boundary boundary = boundaries.get(reference.boundaryId());
            if (boundary == null) throw new IllegalArgumentException("Unknown boundary " + reference.boundaryId());
            int startVertexId = boundary.directedStartVertexId(reference.reversed());
            int endVertexId = boundary.directedEndVertexId(reference.reversed());
            if (firstVertexId == 0) {
                firstVertexId = startVertexId;
                Point point = getVertexPoint(vertices, startVertexId);
                path.moveTo(point.x(), point.y());
            } else if (previousVertexId != startVertexId) {
                throw new IllegalArgumentException("Disconnected boundary loop at " + boundary.id());
            }
            appendBoundary(path, vertices, boundary, reference.reversed());
            previousVertexId = endVertexId;
        }
        if (previousVertexId != firstVertexId) throw new IllegalArgumentException("Open boundary loop");
        path.closePath();
        return path;
    }

    /** Appends a boundary whose starting point already matches the path's current point.
     * @param path destination path whose current point is the directed start
     * @param vertices vertex IDs mapped to immutable endpoint records
     * @param boundary shared seam under consideration
     * @param reversed true to traverse the boundary from its stored end to its stored start
     */
    private static void appendBoundary(Path2D.Double path, Map<Integer, Vertex> vertices, Boundary boundary, boolean reversed) {
        int count = boundary.segments().size();
        for (int step = 0; step < count; step++) {
            int index = reversed ? count - 1 - step : step;
            CurveSegment segment = boundary.segments().get(index);
            Point end;
            if (reversed) {
                end = index == 0 ? getVertexPoint(vertices, boundary.startVertexId())
                        : boundary.joins().get(index - 1);
                segment = BezierMath.reverseSegment(segment);
            } else {
                end = index == count - 1 ? getVertexPoint(vertices, boundary.endVertexId())
                        : boundary.joins().get(index);
            }
            appendSegment(path, segment, end);
        }
    }

    /** Appends the native line, quadratic or cubic primitive without curve flattening.
     * @param path destination path whose current point is the directed start
     * @param segment line, quadratic or cubic segment without duplicated endpoints
     * @param end end point of the segment
     */
    private static void appendSegment(Path2D.Double path, CurveSegment segment, Point end) {
        switch (segment) {
            case CurveSegment.Line ignored -> path.lineTo(end.x(), end.y());
            case CurveSegment.Quadratic quadratic -> path.quadTo(quadratic.control().x(), quadratic.control().y(), end.x(), end.y());
            case CurveSegment.Cubic cubic -> path.curveTo(cubic.firstControl().x(), cubic.firstControl().y(),
                    cubic.secondControl().x(), cubic.secondControl().y(), end.x(), end.y());
        }
    }

    /** Retrieves an endpoint, rejecting a dangling vertex reference.
     * @param vertices vertex IDs mapped to immutable endpoint records
     * @param id positive identity of the requested model element
     * @return immutable point of the specified existing vertex
     * @see <a href="../../../../README.md#piecepathbuildergetvertexpoint">Developer tutorial: PiecePathBuilder.getVertexPoint</a>
     */
    private static Point getVertexPoint(Map<Integer, Vertex> vertices, int id) {
        Vertex vertex = vertices.get(id);
        if (vertex == null) throw new IllegalArgumentException("Unknown vertex " + id);
        return vertex.point();
    }
}
