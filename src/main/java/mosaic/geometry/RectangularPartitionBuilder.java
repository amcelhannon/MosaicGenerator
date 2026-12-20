package mosaic.geometry;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;
import mosaic.model.*;

/** Converts a known rectangular partition into explicit topology, aligning all shared-edge junctions.
 * The T-junction requirement comes from the supplied legacy rectangular generator; this indexing implementation is new.
 * See the root README.md (mathematical provenance).
 */
public final class RectangularPartitionBuilder {
    /** Utility class. */
    private RectangularPartitionBuilder() {}

    /** Identifies an exact integer pixel-edge corner before coordinate conversion.
     * @param x horizontal integer corner coordinate on the analysis lattice
     * @param y vertical integer corner coordinate on the analysis lattice
     */
    private record Corner(int x, int y) {}

    /** Canonical unordered vertex pair used only during construction.
     * @param low smaller endpoint identity of the canonical pair
     * @param high larger endpoint identity of the canonical pair
     */
    private record EdgeKey(int low, int high) {
        /** Creates a key independent of traversal direction.
         * @param a first endpoint ID
         * @param b second endpoint ID
         * @return canonical endpoint pair independent of traversal order
         */
        static EdgeKey of(int a, int b) { return new EdgeKey(Math.min(a, b), Math.max(a, b)); }
    }

    /** Builds geometry in rectangle-list order; caller must supply a nonoverlapping complete partition.
     * @param domain reference design dimensions and normalized-coordinate convention
     * @param rectangles integer rectangles forming a complete nonoverlapping partition of the lattice
     * @return validated explicit shared-boundary partition in the requested reference domain
     */
    public static PieceGeometry createGeometry(DesignDomain domain, List<Rectangle> rectangles) {
        return createGeometry(domain, domain, rectangles);
    }

    /** Maps an integer analysis partition into the original reference domain without rounding vertices.
     * @param domain reference design dimensions and normalized-coordinate convention
     * @param lattice integer analysis dimensions used for the sampled partition
     * @param rectangles integer rectangles forming a complete nonoverlapping partition of the lattice
     * @return validated explicit shared-boundary partition in the requested reference domain
     */
    public static PieceGeometry createGeometry(DesignDomain domain, DesignDomain lattice, List<Rectangle> rectangles) {
        Map<Integer, NavigableSet<Integer>> horizontal = new HashMap<>(), vertical = new HashMap<>();
        for (Rectangle r : rectangles) {
            if (r.isEmpty() || !new Rectangle(lattice.width(), lattice.height()).contains(r)) {
                throw new IllegalArgumentException("Rectangle outside design domain");
            }
            int right = r.x + r.width, bottom = r.y + r.height;
            addEdge(horizontal, r.y, r.x, right); addEdge(horizontal, bottom, r.x, right);
            addEdge(vertical, r.x, r.y, bottom); addEdge(vertical, right, r.y, bottom);
        }
        Map<Corner, Integer> vertexIds = new HashMap<>();
        Map<EdgeKey, Boundary> edgeIndex = new HashMap<>();
        Map<Integer, Vertex> vertices = new HashMap<>();
        Map<Integer, Boundary> boundaries = new HashMap<>();
        Map<Integer, Piece> pieces = new HashMap<>();
        for (Rectangle r : rectangles) {
            List<Corner> corners = createRing(r, horizontal, vertical);
            List<BoundaryReference> loop = new ArrayList<>();
            for (int i = 0; i < corners.size(); i++) {
                int start = findOrCreateVertex(domain, lattice, corners.get(i), vertexIds, vertices);
                int end = findOrCreateVertex(domain, lattice, corners.get((i + 1) % corners.size()), vertexIds, vertices);
                Boundary boundary = edgeIndex.computeIfAbsent(EdgeKey.of(start, end), ignored -> {
                    Boundary created = Boundary.line(boundaries.size() + 1, start, end);
                    boundaries.put(created.id(), created);
                    return created;
                });
                loop.add(new BoundaryReference(boundary.id(), boundary.startVertexId() != start));
            }
            int id = pieces.size() + 1;
            pieces.put(id, new Piece(id, loop, List.of()));
        }
        return new PieceGeometry(domain, vertices, boundaries, pieces);
    }

    /** Indexes endpoints by the constant coordinate of their horizontal or vertical supporting line.
     * @param index supporting-line coordinate index, updated in place
     * @param line constant coordinate of a supporting line
     * @param start first varying-axis endpoint coordinate
     * @param end last varying-axis endpoint coordinate
     */
    private static void addEdge(Map<Integer, NavigableSet<Integer>> index, int line, int start, int end) {
        NavigableSet<Integer> coordinates = index.computeIfAbsent(line, ignored -> new TreeSet<>());
        coordinates.add(start); coordinates.add(end);
    }

    /** Traces the rectangle clockwise in image coordinates (positive y downward), inserting indexed junctions.
     * @param r integer analysis rectangle whose perimeter is traced
     * @param horizontal map from horizontal supporting-line y coordinates to sorted x coordinates
     * @param vertical map from vertical supporting-line x coordinates to sorted y coordinates
     * @return clockwise ring with indexed intermediate junctions, without repeating the first corner
     */
    private static List<Corner> createRing(Rectangle r, Map<Integer, NavigableSet<Integer>> horizontal,
                                           Map<Integer, NavigableSet<Integer>> vertical) {
        int right = r.x + r.width, bottom = r.y + r.height;
        List<Corner> ring = new ArrayList<>();
        for (int x : horizontal.get(r.y).subSet(r.x, true, right, false)) ring.add(new Corner(x, r.y));
        for (int y : vertical.get(right).subSet(r.y, true, bottom, false)) ring.add(new Corner(right, y));
        for (int x : horizontal.get(bottom).subSet(r.x, false, right, true).descendingSet()) ring.add(new Corner(x, bottom));
        for (int y : vertical.get(r.x).subSet(r.y, false, bottom, true).descendingSet()) ring.add(new Corner(r.x, y));
        return ring;
    }

    /** Interns each exact pixel corner, converting to uniform design coordinates just once.
     * @param domain reference design dimensions and normalized-coordinate convention
     * @param lattice integer analysis dimensions used for the sampled partition
     * @param corner integer analysis-lattice corner to intern
     * @param ids lookup from exact integer corners to allocated vertex IDs
     * @param vertices vertex IDs mapped to immutable endpoint records
     * @return existing or newly allocated vertex ID for the integer corner
     */
    private static int findOrCreateVertex(DesignDomain domain, DesignDomain lattice, Corner corner, Map<Corner, Integer> ids,
                                          Map<Integer, Vertex> vertices) {
        return ids.computeIfAbsent(corner, ignored -> {
            int id = vertices.size() + 1;
            Point point = domain.equals(lattice) ? CoordinateConversion.fromReferencePixels(domain, corner.x(),
                    corner.y())
                    : CoordinateConversion.fromRelativePosition(domain, (double) corner.x() / lattice.width(), (double) corner.y() / lattice.height());
            vertices.put(id, new Vertex(id, point));
            return id;
        });
    }
}
