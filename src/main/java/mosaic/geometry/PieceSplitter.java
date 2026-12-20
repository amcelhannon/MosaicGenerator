package mosaic.geometry;

import java.awt.geom.Area;
import java.util.*;
import mosaic.model.*;

/** Splits a piece by a supplied seam between two existing outer-loop junctions. */
public final class PieceSplitter {
    /** Utility class. */
    private PieceSplitter() {}

    /** Returns a validated candidate partition with two fresh piece IDs in this edit lineage; leaves the source unchanged.
     * The seam must be inside the piece except at its endpoints and must not cross or touch a hole.
     * Acceptance uses the full snapshot validator and its numerical tolerances, not an exact curve proof.
     * Existing vertices are required. Internal refinement can insert junctions through BoundaryRefiner;
     * this public operation does not insert them.
     * @param geometry source partition
     * @param pieceId piece to split
     * @param startVertexId first existing outer-loop junction
     * @param endVertexId second existing outer-loop junction
     * @param segments new seam segments in forward order
     * @param joins internal segment junctions
     * @return candidate geometry, without color assignments
     * @throws IllegalArgumentException if the requested split is invalid
     */
    public static PieceGeometry splitPiece(PieceGeometry geometry, int pieceId, int startVertexId,
                                            int endVertexId, List<CurveSegment> segments, List<Point> joins) {
        return planSplit(geometry, pieceId, startVertexId, endVertexId, segments, joins).createValidatedPartition(
                geometry, pieceId);
    }

    /** Transient, unvalidated split plan for local path scoring; never a public geometry model.
     * @param boundaries candidate authoritative seam map
     * @param first first candidate child
     * @param second second candidate child
     * @param seamId new cut identity
     */
    record SplitCandidate(Map<Integer,Boundary> boundaries, Piece first, Piece second, int seamId) {
        /** Replaces the original piece with both candidate children in a new, fully validated snapshot.
         * @param geometry source snapshot
         * @param replaced original piece identity
         * @return validated partition
         * @see <a href="../../../../README.md#piecesplittersplitcandidatecreatevalidatedpartition">Developer tutorial: PieceSplitter.SplitCandidate.createValidatedPartition</a>
         */
        PieceGeometry createValidatedPartition(PieceGeometry geometry,int replaced) {
            Map<Integer,Piece> pieces=new TreeMap<>(geometry.pieces());
            pieces.remove(replaced); pieces.put(first.id(),first); pieces.put(second.id(),second);
            return new PieceGeometry(geometry.domain(),geometry.vertices(),boundaries,pieces,second.id(),seamId);
        }
    }

    /** Constructs local loops for a potential split before global validation. Reuses the same plan for manual and automatic splitting.
     * @param geometry source partition
     * @param pieceId piece to split
     * @param startVertexId first existing outer vertex
     * @param endVertexId second existing outer vertex
     * @param segments candidate seam primitives
     * @param joins internal joins
     * @return local split plan, not yet a valid partition
     * @throws IllegalArgumentException if endpoints or hole assignment are invalid
     * @see <a href="../../../../README.md#piecesplitterplansplit">Developer tutorial: split planning</a>
     */
    static SplitCandidate planSplit(PieceGeometry geometry,int pieceId,int startVertexId,int endVertexId,
                                    List<CurveSegment> segments,List<Point> joins) {
        Piece piece = geometry.pieces().get(pieceId);
        if (piece == null || startVertexId == endVertexId) throw new IllegalArgumentException("Invalid split endpoints or piece");
        int start = findLoopStartVertexIndex(geometry, piece.outerLoop(), startVertexId);
        int end = findLoopStartVertexIndex(geometry, piece.outerLoop(), endVertexId);
        int seamId = Math.incrementExact(geometry.highestBoundaryId());
        int firstId = Math.incrementExact(geometry.highestPieceId());
        int secondId = Math.incrementExact(firstId);
        Boundary seam = new Boundary(seamId, startVertexId, endVertexId, segments, joins);
        Map<Integer, Boundary> boundaries = new TreeMap<>(geometry.boundaries());
        boundaries.put(seamId, seam);
        List<BoundaryReference> firstLoop = copyLoopArc(piece.outerLoop(), start, end);
        List<BoundaryReference> secondLoop = copyLoopArc(piece.outerLoop(), end, start);
        firstLoop.add(new BoundaryReference(seamId, true));
        secondLoop.add(new BoundaryReference(seamId, false));
        // Build candidate loops directly; no unvalidated partition is exposed.
        Area firstArea = new Area(PiecePathBuilder.createLoopPath(geometry.vertices(), boundaries, firstLoop));
        Area secondArea = new Area(PiecePathBuilder.createLoopPath(geometry.vertices(), boundaries, secondLoop));
        List<List<BoundaryReference>> firstHoles = new ArrayList<>(), secondHoles = new ArrayList<>();
        for (var hole : piece.innerLoops()) {
            Area holeArea = new Area(PiecePathBuilder.createLoopPath(geometry, hole));
            boolean inFirst = AreaMath.containsArea(firstArea, holeArea), inSecond = AreaMath.containsArea(secondArea, holeArea);
            if (inFirst == inSecond) throw new IllegalArgumentException("Split crosses or ambiguously assigns a hole");
            (inFirst ? firstHoles : secondHoles).add(hole);
        }
        return new SplitCandidate(boundaries,new Piece(firstId,firstLoop,firstHoles),new Piece(secondId,secondLoop,secondHoles),seamId);
    }

    /** Locates the directed start vertex of an outer-loop boundary.
     * @param geometry geometry snapshot defining piece IDs, domain and topology
     * @param loop ordered directed boundary references forming a closed loop
     * @param vertexId identity of an existing topology junction
     * @return first index whose directed boundary starts at the requested vertex
     * @throws IllegalArgumentException if no such outer-loop junction exists
     */
    private static int findLoopStartVertexIndex(PieceGeometry geometry, List<BoundaryReference> loop, int vertexId) {
        for (int i = 0; i < loop.size(); i++) {
            BoundaryReference ref = loop.get(i);
            Boundary boundary = geometry.boundaries().get(ref.boundaryId());
            if ((boundary.directedStartVertexId(ref.reversed())) == vertexId) return i;
        }
        throw new IllegalArgumentException("Split endpoint is not an outer-loop junction: " + vertexId);
    }

    /** Copies the forward cyclic arc from start up to, but not including, end.
     * @param loop ordered directed boundary references forming a closed loop
     * @param start inclusive start index in the cyclic loop
     * @param end exclusive end index in the cyclic loop
     * @return mutable forward arc from the start index up to but excluding end, wrapping if needed
     */
    private static List<BoundaryReference> copyLoopArc(List<BoundaryReference> loop, int start, int end) {
        List<BoundaryReference> arc = new ArrayList<>();
        for (int i = start; i != end; i = (i + 1) % loop.size()) arc.add(loop.get(i));
        return arc;
    }

}
