package mosaic.geometry;

import java.util.*;
import mosaic.model.*;

/** Removes shared seams and reconstructs the directed exterior and hole loops of two adjacent pieces. */
public final class PieceMerger {
    /** Utility class. */
    private PieceMerger() {}

    /** Returns a validated union candidate with a fresh piece ID in this edit lineage; surviving boundaries
     * retain their original segment and control-point representations.
     * @param geometry source partition
     * @param firstPieceId first piece
     * @param secondPieceId adjacent piece
     * @return revised geometry without color assignments
     * @throws IllegalArgumentException for nonadjacent pieces or a non-simple union
     */
    public static PieceGeometry mergePieces(PieceGeometry geometry, int firstPieceId, int secondPieceId) {
        Piece first = geometry.pieces().get(firstPieceId), second = geometry.pieces().get(secondPieceId);
        if (first == null || second == null || firstPieceId == secondPieceId) throw new IllegalArgumentException("Two distinct known pieces required");
        Map<Integer, BoundaryReference> perimeter = new TreeMap<>();
        for (var loop : first.loops()) for (var ref : loop) perimeter.put(ref.boundaryId(), ref);
        Set<Integer> removed = new HashSet<>();
        for (var loop : second.loops()) for (var ref : loop) {
            BoundaryReference other = perimeter.remove(ref.boundaryId());
            if (other == null) perimeter.put(ref.boundaryId(), ref);
            else {
                if (other.reversed() == ref.reversed()) throw new IllegalArgumentException("Shared seam must have opposite traversal");
                removed.add(ref.boundaryId());
            }
        }
        if (removed.isEmpty()) throw new IllegalArgumentException("Pieces do not share a boundary");
        List<List<BoundaryReference>> loops = BoundaryLoops.reconstructLoops(geometry.boundaries(), perimeter.values());
        int outerIndex = BoundaryLoops.findOuterLoop(geometry.vertices(), geometry.boundaries(), loops);
        List<BoundaryReference> outer = loops.remove(outerIndex);
        int newId = Math.incrementExact(geometry.highestPieceId());
        Map<Integer, Piece> pieces = new TreeMap<>(geometry.pieces());
        pieces.remove(firstPieceId); pieces.remove(secondPieceId);
        pieces.put(newId, new Piece(newId, outer, loops));
        Map<Integer, Boundary> boundaries = new TreeMap<>(geometry.boundaries());
        removed.forEach(boundaries::remove);
        Set<Integer> usedVertices = new HashSet<>();
        for (Boundary boundary : boundaries.values()) {
            usedVertices.add(boundary.startVertexId()); usedVertices.add(boundary.endVertexId());
        }
        Map<Integer, Vertex> vertices = new TreeMap<>(geometry.vertices());
        vertices.keySet().retainAll(usedVertices);
        PieceGeometry result = new PieceGeometry(geometry.domain(), vertices, boundaries, pieces, newId, geometry.highestBoundaryId());
        return result;
    }

}
