package mosaic.geometry;

import java.util.*;
import java.util.function.BiPredicate;
import mosaic.model.*;

/** Validated replacement of a shared interior boundary without changing its endpoint identities. */
public final class BoundaryRefiner {
    /** Utility class. */
    private BoundaryRefiner() {}

    /** Creates a new partition snapshot with a replacement seam; both incident pieces reference the same change.
     * The supplied endpoint identities and all unaffected topology records are preserved.
     * @param geometry source partition
     * @param boundaryId interior boundary to reshape
     * @param segments replacement segments in the boundary's existing forward direction
     * @param joins internal segment junctions
     * @return validated candidate geometry without color assignments
     * @throws IllegalArgumentException if the seam is not interior or the new snapshot fails validation
     */
    public static PieceGeometry reshapeBoundary(PieceGeometry geometry, int boundaryId, List<CurveSegment> segments, List<Point> joins) {
        Boundary old = geometry.boundaries().get(boundaryId);
        if (old == null || new GeometryAdjacency(geometry).getIncidentPieceIds(boundaryId).size() != 2) {
            throw new IllegalArgumentException("Only shared interior boundaries may be reshaped");
        }
        Map<Integer, Boundary> boundaries = new TreeMap<>(geometry.boundaries());
        boundaries.put(boundaryId, new Boundary(boundaryId, old.startVertexId(), old.endVertexId(), segments, joins));
        PieceGeometry result = new PieceGeometry(geometry.domain(), geometry.vertices(), boundaries, geometry.pieces(),
                geometry.highestPieceId(), geometry.highestBoundaryId());
        return result;
    }
    /** Validates and scores one seam at a time so an improvement on one seam cannot conceal damage on another.
     * @param geometry validated current geometry
     * @param candidates ordered replacements of existing interior boundaries
     * @param acceptEdit policy evaluating one validated seam replacement
     * @return validated geometry incorporating the successful replacements
     * @see <a href="../../../../README.md#boundaryrefinerapplycandidates">Developer tutorial: isolated seam editing</a>
     */
    static PieceGeometry applyCandidates(PieceGeometry geometry, List<Boundary> candidates,
                                         BiPredicate<PieceGeometry, PieceGeometry> acceptEdit) {
        for (Boundary replacement : candidates) {
            Map<Integer, Boundary> boundaries = new TreeMap<>(geometry.boundaries());
            boundaries.put(replacement.id(), replacement);
            PieceGeometry candidate;
            try {
                candidate = new PieceGeometry(geometry.domain(), geometry.vertices(), boundaries, geometry.pieces(),
                        geometry.highestPieceId(), geometry.highestBoundaryId());
            } catch (IllegalArgumentException rejected) {
                continue;
            }
            if (acceptEdit.test(geometry, candidate)) geometry = candidate;
        }
        return geometry;
    }
    /** Inserts a junction at an existing interior segment join, or at a single straight segment's midpoint.
     * All incident loops are rewritten together; both sides keep the same cutting locus to represented precision.
     * @param geometry current partition
     * @param boundaryId seam to subdivide
     * @return validated partition with one more shared boundary and vertex
     * @throws IllegalArgumentException for an unsupported primitive or an invalid candidate
     * @see <a href="../../../../README.md#boundaryrefinerinsertjunction">Developer tutorial: shared junction insertion</a>
     */
    static PieceGeometry insertJunction(PieceGeometry geometry,int boundaryId) {
        Boundary old=geometry.boundaries().get(boundaryId);
        if(old==null) throw new IllegalArgumentException("Unknown boundary");
        Point point; List<CurveSegment> firstSegments,secondSegments; List<Point> firstJoins,secondJoins;
        if(!old.joins().isEmpty()) {
            int split=old.joins().size()/2;
            point=old.joins().get(split);
            firstSegments=old.segments().subList(0,split+1); secondSegments=old.segments().subList(split+1,old.segments().size());
            firstJoins=old.joins().subList(0,split); secondJoins=old.joins().subList(split+1,old.joins().size());
        } else if(old.segments().getFirst() instanceof CurveSegment.Line) {
            point=PointMath.interpolatePoint(geometry.vertices().get(old.startVertexId()).point(),geometry.vertices().get(old.endVertexId()).point(),.5);
            firstSegments=secondSegments=List.of(new CurveSegment.Line()); firstJoins=secondJoins=List.of();
        } else throw new IllegalArgumentException("Junction insertion requires a line or existing segment join");
        int vertexId=Math.incrementExact(Collections.max(geometry.vertices().keySet()));
        int seamId=Math.incrementExact(geometry.highestBoundaryId());
        Map<Integer,Vertex> vertices=new TreeMap<>(geometry.vertices()); vertices.put(vertexId,new Vertex(vertexId,point));
        Map<Integer,Boundary> seams=new TreeMap<>(geometry.boundaries());
        seams.put(boundaryId,new Boundary(boundaryId,old.startVertexId(),vertexId,firstSegments,firstJoins));
        seams.put(seamId,new Boundary(seamId,vertexId,old.endVertexId(),secondSegments,secondJoins));
        Map<Integer,Piece> pieces=new TreeMap<>();
        for(Piece piece:geometry.pieces().values()) {
            var loops=piece.loops().stream().map(loop->splitReference(loop,boundaryId,seamId)).toList();
            pieces.put(piece.id(),new Piece(piece.id(),loops.getFirst(),loops.subList(1,loops.size())));
        }
        return new PieceGeometry(geometry.domain(),vertices,seams,pieces,geometry.highestPieceId(),seamId);
    }

    /** Replaces one directed reference by two in the correct traversal order.
     * @param loop source directed loop
     * @param first original seam identity retained for its first half
     * @param second new seam identity for its second half
     * @return rewritten loop
     */
    private static List<BoundaryReference> splitReference(List<BoundaryReference> loop,int first,int second) {
        List<BoundaryReference> result=new ArrayList<>();
        for(var ref:loop) {
            if(ref.boundaryId()!=first) result.add(ref);
            else if(ref.reversed()) {result.add(new BoundaryReference(second,true)); result.add(ref);}
            else {result.add(ref); result.add(new BoundaryReference(second,false));}
        }
        return result;
    }
}
