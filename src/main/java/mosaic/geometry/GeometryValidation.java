package mosaic.geometry;

import java.awt.geom.Area;
import java.math.BigDecimal;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mosaic.model.*;

/** Checks shared topology and approximate geometric partition validity at snapshot construction.
 * IDs and connected loops are exact; native Area Boolean operations use floating-point coordinates.
 * Original cutting primitives are checked for simplicity and allowed contacts by CuttingGeometryValidation.
 * The existing flattened-ring and native filled-area checks are also retained. Numerical tolerances
 * cannot guarantee detection of every near-contact or arbitrarily small gap. A validated partition
 * is not a fabrication certificate. Full validation runs for each new snapshot; ordinary consumers need not repeat it.
 */
public final class GeometryValidation {
    // Provisional curve approximation in design units; not an approved artistic threshold.
    /** Provisional flattening distance in normalized design units; Java iterator subdivision is bounded. */
    public static final double CURVE_FLATNESS = 1e-5;
    /** Ring and piece area threshold in squared normalized units; areas at or below it are rejected. */
    public static final double MINIMUM_RING_AREA = 1e-12;
    /** Maximum accepted approximate overlap, exterior, or uncovered area per check, in squared normalized units. */
    public static final double PARTITION_AREA_TOLERANCE = 1e-9;

    /** Utility class. */
    private GeometryValidation() {}

    /** Explicit diagnostic recheck of an already validated snapshot; not required by normal consumers.
     * @param geometry geometry snapshot defining piece IDs, domain and topology
     */
    public static void validatePartition(PieceGeometry geometry) {
        validatePartition(geometry.domain(), geometry.vertices(), geometry.boundaries(), geometry.pieces());
    }

    /** Checks candidate topology and coverage. The caller must first check map key/record identity consistency,
     * identity counters and non-null entries; this overload alone does not establish all model invariants.
     * @param designDomain reference rectangular domain in uniform geometry units
     * @param vertices vertex IDs mapped to immutable endpoint records
     * @param boundaries boundary IDs mapped to their immutable seam records
     * @param pieces piece IDs mapped to immutable piece records
     */
    public static void validatePartition(DesignDomain designDomain, Map<Integer, Vertex> vertices,
                                         Map<Integer, Boundary> boundaries, Map<Integer, Piece> pieces) {
        for (Boundary boundary : boundaries.values()) validateBoundarySegments(vertices, boundary);
        CuttingGeometryValidation.validate(vertices, boundaries);
        Map<Integer, List<BoundaryReference>> incidence = new HashMap<>();
        Set<Integer> usedVertices = new HashSet<>();
        Area union = new Area();
        for (Piece piece : pieces.values()) {
            Set<Integer> usedBoundaries = new HashSet<>();
            for (List<BoundaryReference> loop : piece.loops()) {
                Path2D.Double path = PiecePathBuilder.createLoopPath(vertices, boundaries, loop);
                validateSimpleRing(path);
                for (BoundaryReference reference : loop) {
                    if (!usedBoundaries.add(reference.boundaryId())) throw new IllegalArgumentException("Repeated boundary in piece " + piece.id());
                    incidence.computeIfAbsent(reference.boundaryId(), ignored -> new ArrayList<>()).add(reference);
                    Boundary boundary = boundaries.get(reference.boundaryId());
                    usedVertices.add(boundary.startVertexId());
                    usedVertices.add(boundary.endVertexId());
                }
            }
            Area area = createValidatedPieceArea(vertices, boundaries, piece);
            Area overlap = new Area(area);
            overlap.intersect(union);
            if (AreaMath.calculateArea(overlap) > PARTITION_AREA_TOLERANCE) throw new IllegalArgumentException("Overlapping piece " + piece.id());
            union.add(area);
        }
        if (!usedVertices.equals(vertices.keySet()) || !incidence.keySet().equals(boundaries.keySet())) {
            throw new IllegalArgumentException("Unused vertices or boundaries");
        }
        validateIncidence(designDomain, vertices, boundaries, incidence);
        Area domain = new Area(new Rectangle2D.Double(0, 0, designDomain.geometryWidth(), designDomain.geometryHeight()));
        domain.exclusiveOr(union);
        if (AreaMath.calculateArea(domain) > PARTITION_AREA_TOLERANCE) throw new IllegalArgumentException("Partition has gaps or extends beyond domain");
    }

    /** Checks flattened-ring contact and requires each hole to lie inside the remaining native Area.
     * No area tolerance is used to excuse an outside hole. Separately rejects negligible remainder
     * area and a disconnected hole-free remainder. Native clipping and flattening are numerical operations.
     * @param vertices vertex IDs mapped to immutable endpoint records
     * @param boundaries boundary IDs mapped to their immutable seam records
     * @param piece piece whose authoritative loop references are used
     * @return native area of outer ring minus its validated holes
     */
    private static Area createValidatedPieceArea(Map<Integer, Vertex> vertices, Map<Integer, Boundary> boundaries, Piece piece) {
        Area outer = new Area(PiecePathBuilder.createLoopPath(vertices, boundaries, piece.outerLoop()));
        Area remaining = new Area(outer);
        List<List<Point>> priorRings = new ArrayList<>();
        priorRings.add(flattenRing(PiecePathBuilder.createLoopPath(vertices, boundaries, piece.outerLoop())));
        for (List<BoundaryReference> loop : piece.innerLoops()) {
            Path2D.Double holePath = PiecePathBuilder.createLoopPath(vertices, boundaries, loop);
            List<Point> holeRing = flattenRing(holePath);
            for (List<Point> prior : priorRings) validateDisjointRings(prior, holeRing);
            priorRings.add(holeRing);
            Area hole = new Area(holePath);
            Area outside = AreaMath.subtractArea(hole, remaining);
            if (!outside.isEmpty()) throw new IllegalArgumentException("Hole outside piece or overlapping another hole");
            remaining.subtract(hole);
        }
        if (AreaMath.calculateArea(remaining) <= MINIMUM_RING_AREA || !remaining.isSingular() && piece.innerLoops().isEmpty()) {
            throw new IllegalArgumentException("Empty or disconnected piece " + piece.id());
        }
        return remaining;
    }

    /** Checks original curve controls before flattening can erase collinear retracing.
     * The subsequent original-primitive contact validator separately addresses noncollinear curves.
     * @param vertices authoritative endpoint records
     * @param boundary seam to validate
     */
    private static void validateBoundarySegments(Map<Integer, Vertex> vertices, Boundary boundary) {
        Vertex firstVertex = vertices.get(boundary.startVertexId());
        Vertex lastVertex = vertices.get(boundary.endVertexId());
        if (firstVertex == null || lastVertex == null) throw new IllegalArgumentException("Unknown boundary endpoint");
        Point start = firstVertex.point();
        for (int index = 0; index < boundary.segments().size(); index++) {
            Point end = index == boundary.segments().size() - 1 ? lastVertex.point() : boundary.joins().get(index);
            switch (boundary.segments().get(index)) {
                case CurveSegment.Line ignored -> {
                    if (start.equals(end)) throw new IllegalArgumentException("Zero-length boundary segment");
                }
                case CurveSegment.Quadratic q -> {
                    if (start.equals(end)) throw new IllegalArgumentException("Closed quadratic retraces its path");
                    if (PointMath.orientation(start, end, q.control()) == 0) {
                        if (hasCollinearReversal(start, end, List.of(q.control()))) throw new IllegalArgumentException("Retracing quadratic boundary");
                    }
                }
                case CurveSegment.Cubic c -> {
                    if (start.equals(end)) {
                        // A noncollinear closed cubic can form a simple enclosed loop; preserve that topology.
                        if (PointMath.orientation(start, c.firstControl(), c.secondControl()) == 0) {
                            throw new IllegalArgumentException("Collinear closed cubic retraces its path");
                        }
                    } else if (PointMath.orientation(start, end, c.firstControl()) == 0
                            && PointMath.orientation(start, end, c.secondControl()) == 0) {
                        if (hasCollinearReversal(start, end, List.of(c.firstControl(), c.secondControl()))) throw new IllegalArgumentException("Retracing cubic boundary");
                    }
                }
            }
            start = end;
        }
    }

    /** Tests scalar Bernstein derivative signs exactly for a collinear quadratic or cubic.
     * Project onto any nonconstant axis of the chord; division by chord length is unnecessary.
     * For a cubic, nonnegative endpoints with a negative middle Bernstein coefficient reverse
     * precisely when the middle coefficient squared exceeds the product of the endpoints.
     * @param start chord start
     * @param end distinct chord end
     * @param controls one or two collinear controls
     * @return whether the parameterized segment reverses
     */
    private static boolean hasCollinearReversal(Point start, Point end, List<Point> controls) {
        boolean useXAxis=start.x()!=end.x();
        BigDecimal startCoordinate = new BigDecimal(useXAxis?start.x():start.y()), endCoordinate = new BigDecimal(
                useXAxis?end.x():end.y());
        int direction=endCoordinate.compareTo(startCoordinate);
        List<BigDecimal> differences=new ArrayList<>();
        BigDecimal previous=startCoordinate;
        List<Point> remainder=new ArrayList<>(controls);remainder.add(end);
        for(Point point:remainder) {
            BigDecimal next=new BigDecimal(useXAxis?point.x():point.y());
            BigDecimal delta=next.subtract(previous);
            differences.add(direction>0?delta:delta.negate());previous=next;
        }
        BigDecimal a=differences.getFirst(),c=differences.getLast();
        if(a.signum()<0||c.signum()<0)return true;
        if(controls.size()==1)return false;
        BigDecimal b=differences.get(1);
        return b.signum()<0 && b.multiply(b).compareTo(a.multiply(c))>0;
    }

    /** Requires opposite directions for interior seams; single-sided seams must be on the domain edge.
     * @param designDomain reference rectangular domain in uniform geometry units
     * @param vertices vertex IDs mapped to immutable endpoint records
     * @param boundaries boundary IDs mapped to their immutable seam records
     * @param incidence boundary ID to directed references collected from incident piece loops
     */
    private static void validateIncidence(DesignDomain designDomain, Map<Integer, Vertex> vertices, Map<Integer, Boundary> boundaries, Map<Integer, List<BoundaryReference>> incidence) {
        for (var entry : incidence.entrySet()) {
            List<BoundaryReference> sides = entry.getValue();
            if (sides.size() == 1) {
                if (!isDomainBoundary(designDomain, vertices, boundaries.get(entry.getKey()))) {
                    throw new IllegalArgumentException("Unshared interior boundary " + entry.getKey());
                }
            } else if (sides.size() != 2 || sides.get(0).reversed() == sides.get(1).reversed()) {
                throw new IllegalArgumentException("Invalid boundary incidence " + entry.getKey());
            }
        }
    }

    /** Checks the outer rectangle edge using all endpoint, join and control positions.
     * @param designDomain reference rectangular domain in uniform geometry units
     * @param vertices vertex IDs mapped to immutable endpoint records
     * @param boundary shared seam under consideration
     * @return true when all endpoints, joins and controls lie on one rectangular domain edge
     */
    private static boolean isDomainBoundary(DesignDomain designDomain, Map<Integer, Vertex> vertices, Boundary boundary) {
        List<Point> points = new ArrayList<>(boundary.joins());
        points.add(vertices.get(boundary.startVertexId()).point());
        points.add(vertices.get(boundary.endVertexId()).point());
        for (CurveSegment segment : boundary.segments()) {
            switch (segment) {
                case CurveSegment.Line ignored -> { }
                case CurveSegment.Quadratic q -> points.add(q.control());
                case CurveSegment.Cubic c -> { points.add(c.firstControl()); points.add(c.secondControl()); }
            }
        }
        double width = designDomain.geometryWidth();
        double height = designDomain.geometryHeight();
        return points.stream().allMatch(p -> p.x() == 0 && p.y() >= 0 && p.y() <= height)
                || points.stream().allMatch(p -> p.x() == width && p.y() >= 0 && p.y() <= height)
                || points.stream().allMatch(p -> p.y() == 0 && p.x() >= 0 && p.x() <= width)
                || points.stream().allMatch(p -> p.y() == height && p.x() >= 0 && p.x() <= width);
    }

    /** Rejects negligible-area rings, zero-length edges and intersections between nonadjacent flattened edges
     * (quadratic pairwise check). This does not prove exact simplicity of arbitrary Bézier curves.
     * @param path closed path in normalized geometry coordinates
     */
    private static void validateSimpleRing(Path2D.Double path) {
        List<Point> ring = flattenRing(path);
        if (ring.size() < 3 || Math.abs(PolygonMath.calculateSignedArea(ring)) <= MINIMUM_RING_AREA) {
            throw new IllegalArgumentException("Degenerate boundary loop");
        }
        for (int i = 0; i < ring.size(); i++) {
            Point a = ring.get(i), b = ring.get((i + 1) % ring.size());
            if (a.equals(b)) throw new IllegalArgumentException("Zero-length edge");
            Point previous = ring.get((i + ring.size() - 1) % ring.size());
            if (PointMath.orientation(previous, a, b) == 0
                    && (previous.x() - a.x()) * (b.x() - a.x()) + (previous.y() - a.y()) * (b.y() - a.y()) > 0) {
                throw new IllegalArgumentException("Backtracking adjacent edges");
            }
            for (int j = i + 2; j < ring.size(); j++) {
                if (i == 0 && j == ring.size() - 1) continue;
                Point c = ring.get(j), d = ring.get((j + 1) % ring.size());
                if (PointMath.segmentsIntersect(a,b,c,d)) {
                    throw new IllegalArgumentException("Self-intersecting boundary loop");
                }
            }
        }
    }

    /** Samples a closed path with Java PathIterator flatness; removes the redundant closing point.
     * @param path closed path in normalized geometry coordinates
     * @return ordered approximating vertices without a duplicate closing point
     */
    private static List<Point> flattenRing(Path2D.Double path) {
        List<Point> ring = new ArrayList<>();
        double[] coordinates = new double[6];
        for (PathIterator iterator = path.getPathIterator(null, CURVE_FLATNESS); !iterator.isDone(); iterator.next()) {
            int type = iterator.currentSegment(coordinates);
            if (type != PathIterator.SEG_CLOSE) ring.add(new Point(coordinates[0], coordinates[1]));
        }
        if (ring.size() > 1 && ring.getFirst().equals(ring.getLast())) ring.removeLast();
        return ring;
    }

    /** Rejects contact between outer and inner rings or between holes using flattened segments.
     * Uses PointMath.segmentsIntersect with robust orientation on represented points;
     * the flattened representation remains approximate for curved paths.
     * @param first first flattened closed ring
     * @param second second flattened closed ring
     */
    private static void validateDisjointRings(List<Point> first, List<Point> second) {
        for (int i = 0; i < first.size(); i++) {
            Point a = first.get(i), b = first.get((i + 1) % first.size());
            for (int j = 0; j < second.size(); j++) {
                Point c = second.get(j), d = second.get((j + 1) % second.size());
                if (PointMath.segmentsIntersect(a,b,c,d)) {
                    throw new IllegalArgumentException("Piece boundary rings touch or cross");
                }
            }
        }
    }

}
