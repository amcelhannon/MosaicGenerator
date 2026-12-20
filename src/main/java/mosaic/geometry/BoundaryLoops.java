package mosaic.geometry;

import java.awt.geom.Area;
import java.util.*;
import mosaic.model.*;

/** Shared reconstruction of directed boundary cycles for generation and merging. */
final class BoundaryLoops {
    /** Utility class. */
    private BoundaryLoops() {}

    /** Walks remaining directed edges by their endpoint identities; rejects ambiguous point contacts.
     * @param boundaries authoritative candidate boundary map
     * @param perimeter remaining directed edges after removing shared seams
     * @return ordered directed closed cycles covering the surviving perimeter
     * @throws IllegalArgumentException if the perimeter touches itself or is open
     * @see <a href="../../../../README.md#boundaryloopsreconstructloops">Developer tutorial: directed cycles</a>
     */
    static List<List<BoundaryReference>> reconstructLoops(Map<Integer, Boundary> boundaries, Collection<BoundaryReference> perimeter) {
        Map<Integer, BoundaryReference> outgoing = new TreeMap<>();
        for (BoundaryReference ref : perimeter) {
            Boundary boundary = boundaries.get(ref.boundaryId());
            int start = boundary.directedStartVertexId(ref.reversed());
            if (outgoing.put(start, ref) != null) throw new IllegalArgumentException("Union has ambiguous touching boundaries");
        }
        List<List<BoundaryReference>> loops = new ArrayList<>();
        while (!outgoing.isEmpty()) {
            int start = outgoing.keySet().iterator().next(), current = start;
            List<BoundaryReference> loop = new ArrayList<>();
            do {
                BoundaryReference ref = outgoing.remove(current);
                if (ref == null) throw new IllegalArgumentException("Union has an open loop");
                loop.add(ref);
                Boundary boundary = boundaries.get(ref.boundaryId());
                current = boundary.directedEndVertexId(ref.reversed());
            } while (current != start);
            loops.add(loop);
        }
        return loops;
    }

    /** Finds the first ring whose filled Area contains all remaining rings. Full snapshot validation
     * checks the resulting outer/hole arrangement.
     * @param vertices candidate vertex map
     * @param boundaries candidate boundary map
     * @param loops candidate boundary loops in deterministic iteration order
     * @return index of the first ring containing all remaining rings
     * @throws IllegalArgumentException if no containing ring is found
     * @see <a href="../../../../README.md#boundaryloopsfindouterloop">Developer tutorial: outer and hole loops</a>
     */
    static int findOuterLoop(Map<Integer, Vertex> vertices, Map<Integer, Boundary> boundaries, List<List<BoundaryReference>> loops) {
        if (loops.size() == 1) return 0;
        List<Area> areas = loops.stream().map(loop -> new Area(PiecePathBuilder.createLoopPath(vertices, boundaries, loop))).toList();
        for (int i = 0; i < areas.size(); i++) {
            boolean containsAll = true;
            for (int j = 0; j < areas.size(); j++) {
                if (i == j) continue;
                if (!AreaMath.containsArea(areas.get(i), areas.get(j))) { containsAll = false; break; }
            }
            if (containsAll) return i;
        }
        throw new IllegalArgumentException("Union has no single containing outer loop");
    }
}
