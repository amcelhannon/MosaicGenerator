package mosaic.geometry;

import java.util.*;
import mosaic.model.*;

/** Consolidates degree-two shared chains without changing their cutting loci or piece identities. */
final class BoundarySimplifier {
    /** Mapping from an old boundary's forward traversal to the replacement chain.
     * @param id replacement boundary identity
     * @param reversed whether original traversal is reversed in the replacement
     */
    private record Replacement(int id, boolean reversed) {}
    /** Utility class. */
    private BoundarySimplifier() {}

    /** Joins consecutive interior boundaries with the same incident pieces. Exterior seams and genuine junctions survive.
     * @param geometry validated source partition
     * @return equivalent validated geometry with redundant degree-two vertices represented by internal joins
     * @see <a href="../../../../README.md#boundarysimplifierjoinchains">Developer tutorial: joining chains</a>
     */
    static PieceGeometry joinChains(PieceGeometry geometry) {
        var adjacency = new GeometryAdjacency(geometry);
        Map<Integer, Boundary> seams = new TreeMap<>();
        Map<Integer, Replacement> replacements = new HashMap<>();
        for (Boundary seed : geometry.boundaries().values()) {
            if (replacements.containsKey(seed.id())) continue;
            var owners = adjacency.getIncidentPieceIds(seed.id());
            Deque<BoundaryReference> chain = new ArrayDeque<>();
            chain.add(new BoundaryReference(seed.id(), false));
            Set<Integer> used = new HashSet<>(); used.add(seed.id());
            if (owners.size() == 2) {
                extendChain(geometry, adjacency, owners, chain, used, true);
                extendChain(geometry, adjacency, owners, chain, used, false);
            }
            List<CurveSegment> segments = new ArrayList<>();
            List<Point> joins = new ArrayList<>();
            int start = 0, end = 0;
            for (BoundaryReference ref : chain) {
                Boundary old = geometry.boundaries().get(ref.boundaryId());
                if (segments.isEmpty()) start = old.directedStartVertexId(ref.reversed());
                else joins.add(geometry.vertices().get(end).point());
                end = old.directedEndVertexId(ref.reversed());
                if (ref.reversed()) {
                    segments.addAll(old.segments().reversed().stream().map(BezierMath::reverseSegment).toList());
                    joins.addAll(old.joins().reversed());
                } else { segments.addAll(old.segments()); joins.addAll(old.joins()); }
                replacements.put(old.id(), new Replacement(seed.id(), ref.reversed()));
            }
            seams.put(seed.id(), new Boundary(seed.id(), start, end, segments, joins));
        }
        return rebuildPartition(geometry, replacements, seams);
    }

    /** Rebuilds all loops and validates the candidate as a single transaction. Any rejected loop or
     * partition leaves the original geometry unchanged.
     * @param geometry original valid partition
     * @param replacements old-to-new direction mapping
     * @param seams candidate shared boundaries
     * @return validated replacement or original geometry on rejection
     */
    private static PieceGeometry rebuildPartition(PieceGeometry geometry, Map<Integer, Replacement> replacements,
                                                   Map<Integer, Boundary> seams) {
        try {
            Map<Integer, Piece> pieces = new TreeMap<>();
            for (Piece piece : geometry.pieces().values()) {
                var loops = piece.loops().stream().map(loop -> replaceLoop(loop, replacements, seams)).toList();
                pieces.put(piece.id(), new Piece(piece.id(), loops.getFirst(), loops.subList(1, loops.size())));
            }
            Map<Integer, Vertex> vertices = new TreeMap<>();
            for (Boundary seam : seams.values()) {
                vertices.put(seam.startVertexId(), geometry.vertices().get(seam.startVertexId()));
                vertices.put(seam.endVertexId(), geometry.vertices().get(seam.endVertexId()));
            }
            return new PieceGeometry(geometry.domain(), vertices, seams, pieces,
                    geometry.highestPieceId(), geometry.highestBoundaryId());
        } catch (IllegalArgumentException rejected) {
            return geometry;
        }
    }

    /** Extends a chain in one direction until a junction, exterior, or closed cycle is encountered.
     * @param geometry source partition
     * @param adjacency derived incidence
     * @param owners common incident piece IDs
     * @param chain directed chain under construction
     * @param used consumed boundary IDs
     * @param forward append at end instead of prepend at start
     * @see <a href="../../../../README.md#boundarysimplifierextendchain">Developer tutorial: chain traversal</a>
     */
    private static void extendChain(PieceGeometry geometry, GeometryAdjacency adjacency, List<Integer> owners,
                               Deque<BoundaryReference> chain, Set<Integer> used, boolean forward) {
        while (true) {
            BoundaryReference ref = forward ? chain.getLast() : chain.getFirst();
            Boundary old = geometry.boundaries().get(ref.boundaryId());
            int vertex = forward ? old.directedEndVertexId(ref.reversed()) : old.directedStartVertexId(ref.reversed());
            var incident = adjacency.getIncidentBoundaryIds(vertex);
            if (incident.size() != 2) return;
            int next = incident.getFirst() == old.id() ? incident.getLast() : incident.getFirst();
            if (used.contains(next) || !adjacency.getIncidentPieceIds(next).equals(owners)) return;
            Boundary boundary = geometry.boundaries().get(next);
            boolean reversed = forward ? boundary.startVertexId() != vertex : boundary.endVertexId() != vertex;
            var addition = new BoundaryReference(next, reversed);
            if (forward) chain.addLast(addition); else chain.addFirst(addition);
            used.add(next);
        }
    }

    /** Reconstructs a loop from replacement references; duplicates arise only from the same directed chain.
     * @param loop old directed loop
     * @param replacements old-to-new direction mapping
     * @param seams replacement boundaries
     * @return one connected replacement loop
     * @throws IllegalArgumentException if reconstruction does not yield exactly one cycle
     * @see <a href="../../../../README.md#boundarysimplifierreplaceloop">Developer tutorial: loop replacement</a>
     */
    private static List<BoundaryReference> replaceLoop(List<BoundaryReference> loop, Map<Integer, Replacement> replacements,
                                                        Map<Integer, Boundary> seams) {
        Set<BoundaryReference> refs = new LinkedHashSet<>();
        for (var ref : loop) {
            var replacement = replacements.get(ref.boundaryId());
            refs.add(new BoundaryReference(replacement.id(), ref.reversed() ^ replacement.reversed()));
        }
        var cycles = BoundaryLoops.reconstructLoops(seams, refs);
        if (cycles.size() != 1) {
            throw new IllegalArgumentException("Replacement must reconstruct exactly one boundary cycle");
        }
        return cycles.getFirst();
    }
}
