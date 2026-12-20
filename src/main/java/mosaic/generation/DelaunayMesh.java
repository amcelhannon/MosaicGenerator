package mosaic.generation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mosaic.geometry.CoordinateConversion;
import mosaic.geometry.PointMath;
import mosaic.model.Boundary;
import mosaic.model.BoundaryReference;
import mosaic.model.DesignDomain;
import mosaic.model.Piece;
import mosaic.model.PieceGeometry;
import mosaic.model.Point;
import mosaic.model.Vertex;

/** Package-local construction mesh for a rectangular convex hull. Uses incremental insertion and
 * Lawson edge legalization (see ETH computational geometry notes, Delaunay triangulation chapter:
 * https://ti.inf.ethz.ch/ew/lehre/CG12/lecture/CG%20lecture%20notes.pdf ). Independent implementation;
 * not a second public geometry model. Stable insertion order and no flips on exact cocircularity. */
final class DelaunayMesh {
    /** Undirected edge, with endpoint IDs in ascending order.
     * @param first smaller endpoint ID
     * @param second larger endpoint ID
     */
    private record Edge(int first, int second) {
        /** Canonicalizes the endpoint ordering. */
        private Edge {
            if (first > second) { int swap = first; first = second; second = swap; }
        }
    }

    /** Triangle in positive determinant order (clockwise in image coordinates).
     * @param a first vertex ID
     * @param b second vertex ID
     * @param c third vertex ID
     */
    private record Triangle(int a, int b, int c) {
        /** Returns its three undirected edges in traversal order.
         * @return three edges
         */
        List<Edge> edges() { return List.of(new Edge(a,b), new Edge(b,c), new Edge(c,a)); }

        /** Finds the vertex opposite an incident edge.
         * @param edge one of this triangle's edges
         * @return opposite vertex ID
         */
        int opposite(Edge edge) {
            if (a != edge.first && a != edge.second) return a;
            if (b != edge.first && b != edge.second) return b;
            return c;
        }
    }

    /** Reference domain and exact exterior coordinates. */
    private final DesignDomain domain;
    /** Vertex positions in ascending creation order; ID is index plus one. */
    private final List<Point> points = new ArrayList<>();
    /** Exact duplicate detection on represented coordinates. */
    private final Set<Point> uniquePoints = new HashSet<>();
    /** Stable triangle iteration order independent of hash table traversal. */
    private final Set<Triangle> triangles = new LinkedHashSet<>();
    /** One or two incident triangles per undirected edge. */
    private final Map<Edge,List<Triangle>> incidence = new HashMap<>();

    /** Initializes the four corners and one deterministic rectangle diagonal.
     * @param domain rectangular reference domain
     */
    DelaunayMesh(DesignDomain domain) {
        this.domain = domain;
        addPoint(CoordinateConversion.fromRelativePosition(domain,0,0));
        addPoint(CoordinateConversion.fromRelativePosition(domain,1,0));
        addPoint(CoordinateConversion.fromRelativePosition(domain,1,1));
        addPoint(CoordinateConversion.fromRelativePosition(domain,0,1));
        addTriangle(1,2,3); addTriangle(1,3,4);
    }

    /** Counts current triangular faces.
     * @return triangle count
     */
    int pieceCount() { return triangles.size(); }

    /** Tests membership in a rectangular exterior side.
     * @param site candidate inside the closed domain
     * @return true for an exterior edge or corner
     */
    boolean isExterior(Point site) {
        return site.x() == 0 || site.y() == 0 || site.x() == domain.geometryWidth() || site.y() == domain.geometryHeight();
    }

    /** Allocates one unique vertex identity.
     * @param point finite candidate not already present
     * @return newly allocated ID
     */
    private int addPoint(Point point) {
        points.add(point);
        uniquePoints.add(point); return points.size();
    }

    /** Retrieves a vertex by its one-based identity.
     * @param id existing vertex ID
     * @return represented point
     */
    private Point point(int id) { return points.get(id - 1); }

    /** Inserts a positively oriented triangle and registers its edge incidences.
     * @param a first vertex ID
     * @param b second vertex ID
     * @param c third vertex ID
     * @throws IllegalStateException if a degenerate, duplicate or nonmanifold face would be created
     * @see <a href="../../../../README.md#delaunaymeshaddtriangle">Developer tutorial: addTriangle</a>
     */
    private void addTriangle(int a,int b,int c) {
        int sign = PointMath.orientation(point(a),point(b),point(c));
        if (sign == 0) throw new IllegalStateException("Degenerate construction triangle");
        Triangle t = sign > 0 ? new Triangle(a,b,c) : new Triangle(a,c,b);
        if (!triangles.add(t)) throw new IllegalStateException("Duplicate construction triangle");
        for (Edge edge : t.edges()) {
            List<Triangle> adjacent = incidence.computeIfAbsent(edge, ignored -> new ArrayList<>());
            adjacent.add(t);
            if (adjacent.size() > 2) throw new IllegalStateException("Nonmanifold construction edge");
        }
    }

    /** Removes a face and all of its incident references.
     * @param triangle existing construction face
     * @see <a href="../../../../README.md#delaunaymeshremovetriangle">Developer tutorial: removeTriangle</a>
     */
    private void removeTriangle(Triangle triangle) {
        triangles.remove(triangle);
        for (Edge edge : triangle.edges()) {
            List<Triangle> adjacent = incidence.get(edge);
            adjacent.remove(triangle);
            if (adjacent.isEmpty()) incidence.remove(edge);
        }
    }

    /** Locates a site by exact orientation signs in a positive triangle.
     * @param triangle existing face
     * @param site candidate point
     * @return true for a point inside or on its boundary
     * @see <a href="../../../../README.md#delaunaymeshcontains">Developer tutorial: contains</a>
     */
    private boolean contains(Triangle triangle, Point site) {
        return PointMath.orientation(point(triangle.a),point(triangle.b),site) >= 0
                && PointMath.orientation(point(triangle.b),point(triangle.c),site) >= 0
                && PointMath.orientation(point(triangle.c),point(triangle.a),site) >= 0;
    }

    /** Inserts a unique point, splitting either one face or all faces incident to a containing edge.
     * The local legalization queue contains only edges opposite the new vertex. A duplicate is a no-op.
     * @param site candidate in the rectangular domain
     * @throws IllegalArgumentException if the site lies outside the triangulated domain
     * @see <a href="../../../../README.md#delaunaymeshinsertsite">Developer tutorial: insertSite</a>
     */
    void insertSite(Point site) {
        if (uniquePoints.contains(site)) return;
        Triangle container = triangles.stream().filter(t -> contains(t,site)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Site outside triangulated domain"));
        Edge containingEdge = container.edges().stream()
                .filter(e -> PointMath.orientation(point(e.first),point(e.second),site) == 0).findFirst().orElse(null);
        int id = addPoint(site);
        ArrayDeque<Edge> pending = new ArrayDeque<>();
        if (containingEdge == null) {
            removeTriangle(container);
            for (Edge edge : container.edges()) {
                addTriangle(edge.first,edge.second,id);
                pending.add(edge);
            }
        } else {
            // Split both incident faces before legalization; never leave a hanging vertex on a shared edge.
            List<Triangle> adjacent = List.copyOf(incidence.get(containingEdge));
            for (Triangle triangle : adjacent) removeTriangle(triangle);
            for (Triangle triangle : adjacent) {
                int opposite = triangle.opposite(containingEdge);
                addTriangle(containingEdge.first,id,opposite);
                addTriangle(id,containingEdge.second,opposite);
                pending.add(new Edge(containingEdge.first,opposite));
                pending.add(new Edge(containingEdge.second,opposite));
            }
        }
        legalizeEdges(id,pending);
    }

    /** Legalizes old edges opposite the inserted site. For a strictly illegal convex pair,
     * replace its diagonal and queue the two newly exposed old edges. Stale and exterior edges
     * are harmless. Exact cocircularity retains the existing diagonal.
     * @param site newly inserted vertex ID
     * @param pending potentially illegal edges opposite the site
     * @see <a href="../../../../README.md#delaunaymeshlegalizeedges">Developer tutorial: legalizeEdges</a>
     */
    private void legalizeEdges(int site,ArrayDeque<Edge> pending) {
        while (!pending.isEmpty()) {
            Edge edge = pending.removeFirst();
            List<Triangle> adjacent = incidence.get(edge);
            // Hull edges cannot flip; earlier flips can also retire queued edges.
            if (adjacent == null || adjacent.size() != 2) continue;
            Triangle first = adjacent.get(0), second = adjacent.get(1);
            if (second.opposite(edge) == site) { Triangle swap = first; first = second; second = swap; }
            if (first.opposite(edge) != site) continue;
            int other = second.opposite(edge);
            // A diagonal may be flipped only in a strictly convex quadrilateral.
            if (PointMath.orientation(point(site),point(other),point(edge.first))
                    * PointMath.orientation(point(site),point(other),point(edge.second)) >= 0) continue;
            // Exact cocircularity is legal on either diagonal: keep the existing one for determinism.
            if (PointMath.inCircle(point(first.a),point(first.b),point(first.c),point(other)) <= 0) continue;
            removeTriangle(first); removeTriangle(second);
            addTriangle(site,other,edge.first); addTriangle(site,other,edge.second);
            // Only the two newly exposed edges opposite the inserted site can require another flip.
            pending.addLast(new Edge(other,edge.first)); pending.addLast(new Edge(other,edge.second));
        }
    }

    /** Converts construction faces into the authoritative shared-boundary geometry snapshot.
     * Each undirected edge is published once and referenced in opposite traversal directions by its incident faces.
     * The normal PieceGeometry constructor performs full validation.
     * @return validated ordinary explicit partition
     * @see <a href="../../../../README.md#delaunaymeshcreategeometry">Developer tutorial: createGeometry</a>
     */
    PieceGeometry createGeometry() {
        Map<Integer,Vertex> vertices = new LinkedHashMap<>();
        for (int id = 1; id <= points.size(); id++) vertices.put(id,new Vertex(id,point(id)));
        Map<Edge,Integer> boundaryIds = new LinkedHashMap<>();
        Map<Integer,Boundary> boundaries = new LinkedHashMap<>();
        Map<Integer,Piece> pieces = new LinkedHashMap<>();
        for (Triangle triangle : triangles) {
            int[] loop = {triangle.a,triangle.b,triangle.c};
            List<BoundaryReference> references = new ArrayList<>();
            for (int i = 0; i < loop.length; i++) {
                int from = loop[i], to = loop[(i+1)%loop.length];
                Edge edge = new Edge(from,to);
                Integer boundaryId = boundaryIds.get(edge);
                if (boundaryId == null) {
                    boundaryId = boundaries.size()+1;
                    boundaryIds.put(edge,boundaryId);
                    boundaries.put(boundaryId,Boundary.line(boundaryId,edge.first,edge.second));
                }
                references.add(new BoundaryReference(boundaryId,from != edge.first));
            }
            int id = pieces.size()+1;
            pieces.put(id,new Piece(id,references,List.of()));
        }
        return new PieceGeometry(domain,vertices,boundaries,pieces);
    }
}
