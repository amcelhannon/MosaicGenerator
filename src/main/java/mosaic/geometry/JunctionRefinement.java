package mosaic.geometry;

import java.util.*;
import java.util.function.BiPredicate;
import mosaic.model.*;
import static mosaic.geometry.BoundaryCurveFitter.*;

/** Adapts historical JunctionSeamRefiner's principal-contour continuation to shared endpoint identities. */
final class JunctionRefinement {
    /** Historical selection and ambiguity rules for three-way junctions. */
    private static final double MIN_CONTINUATION=.33, MIN_UNAMBIGUOUS_MARGIN=.045, ALREADY_ALIGNED=.989;
    /** Historical source support weighting and supported-corner protection. */
    private static final double SUPPORT_WEIGHT=.22, CORNER_CONTINUATION=.63, STRONG_SUPPORT=.72;
    /** Historical maximum displacement and conservative fractional arm-length cap. */
    private static final double MAX_MOVE_SCALE=1.10, ARM_MOVE_FRACTION=.15;
    /** Local tangent estimate reaches several guide-scale lengths along an arm. */
    private static final double LOOK_AHEAD_SCALE=5.1;
    /** Principal continuation handle length relative to the first segment's chord. */
    private static final double HANDLE_FRACTION=1.0/3;
    /** Directed arm information; traces run away from the junction.
     * @param boundary authoritative incident boundary
     * @param reversed whether outward traversal reverses storage
     * @param near first outward trace point
     * @param broad farther outward trace point
     */
    private record Arm(Boundary boundary, boolean reversed, Point near, Point broad) {}
    /** Selected pair of arms and continuation priority.
     * @param first first arm index
     * @param second second arm index
     * @param score continuation priority
     */
    private record Pair(int first,int second,double score) {}
    /** Utility class. */
    private JunctionRefinement() {}

    /** Proposes bounded vertex and tangent edits for unambiguous interior three-way junctions.
     * @param geometry current validated geometry
     * @param guideScale characteristic geometric guide scale
     * @param guide original-source contrast probes
     * @param acceptEdit cost policy for fully validated junction candidates
     * @return validated partition, retaining every rejected junction unchanged
     * @see <a href="../../../../README.md#junctionrefinementrefine">Developer tutorial: junction transactions</a>
     */
    static PieceGeometry refine(PieceGeometry geometry,double guideScale,SeamGuide guide,
                                BiPredicate<PieceGeometry, PieceGeometry> acceptEdit) {
        var adjacency=new GeometryAdjacency(geometry);
        for(int id:geometry.vertices().keySet()) {
            Point at=geometry.vertices().get(id).point();
            if(at.x()==0||at.y()==0||at.x()==geometry.domain().geometryWidth()||at.y()==geometry.domain().geometryHeight()) continue;
            List<Integer> incident=adjacency.getIncidentBoundaryIds(id);
            if(incident.size()!=3) continue;
            List<Arm> arms=new ArrayList<>();
            for(int seamId:incident) {
                Boundary seam=geometry.boundaries().get(seamId);
                if(seam.startVertexId()==seam.endVertexId()) break;
                boolean reversed=seam.endVertexId()==id;
                var points=traceBoundary(geometry,seam,guideScale);
                if(reversed) points=points.reversed();
                double walked=0; Point broad=points.getLast();
                for(int i=1;i<points.size();i++) {
                    walked+=PointMath.calculateDistance(points.get(i-1),points.get(i));
                    if(walked>=LOOK_AHEAD_SCALE*guideScale) {broad=points.get(i);break;}
                }
                arms.add(new Arm(seam,reversed,points.get(1),broad));
            }
            if(arms.size()!=3) continue;
            Pair pair=findContinuation(at,arms,guide);
            if(pair==null) continue;
            PieceGeometry candidate = applyJunction(geometry,id,at,arms,pair,guideScale,guide);
            if (candidate != geometry && acceptEdit.test(geometry, candidate)) geometry = candidate;
        }
        return geometry;
    }

    /** Selects a uniquely supported continuation from opposed broad arms; symmetric geometry and support
     * tie, and already aligned pairs are excluded individually.
     * @param at junction position
     * @param arms three incident arms
     * @param guide source contrast probes
     * @return unique useful continuation, or null
     * @see <a href="../../../../README.md#junctionrefinementfindcontinuation">Developer tutorial: principal contour choice</a>
     */
    private static Pair findContinuation(Point at,List<Arm> arms,SeamGuide guide) {
        List<Pair> pairs=new ArrayList<>();
        for(int i=0;i<3;i++) for(int j=i+1;j<3;j++) {
            double broad = -calculateDotProduct(calculateUnitDirection(at, arms.get(i).broad()),
                    calculateUnitDirection(at, arms.get(j).broad()));
            double near = -calculateDotProduct(calculateUnitDirection(at, arms.get(i).near()),
                    calculateUnitDirection(at, arms.get(j).near()));
            double support=(guide.calculateEdgeSupport(arms.get(i).near(),calculateUnitDirection(at,arms.get(
                    i).broad()))
                    +guide.calculateEdgeSupport(arms.get(j).near(), calculateUnitDirection(at, arms.get(
                            j).broad())))/2;
            if(broad<CORNER_CONTINUATION && support>STRONG_SUPPORT) continue;
            if(broad>=MIN_CONTINUATION && near<ALREADY_ALIGNED) pairs.add(new Pair(i,j,broad+SUPPORT_WEIGHT*support));
        }
        pairs.sort(Comparator.comparingDouble(Pair::score).reversed());
        if(pairs.isEmpty()||pairs.size()>1&&pairs.getFirst().score()-pairs.get(1).score()<MIN_UNAMBIGUOUS_MARGIN) return null;
        return pairs.getFirst();
    }

    /** Moves a junction toward its principal chord and refits all three incident endpoints atomically.
     * @param geometry current geometry
     * @param id junction identity
     * @param at old location
     * @param arms three incident seams
     * @param pair chosen contour arms
     * @param guideScale movement scale
     * @param guide source contrast probes
     * @return candidate if fully validated, otherwise prior geometry
     * @see <a href="../../../../README.md#junctionrefinementapplyjunction">Developer tutorial: atomic junction adjustment</a>
     */
    private static PieceGeometry applyJunction(PieceGeometry geometry,int id,Point at,List<Arm> arms,Pair pair,double guideScale,SeamGuide guide) {
        Point a=arms.get(pair.first()).broad(),b=arms.get(pair.second()).broad();
        Point projected=PointMath.findClosestPointOnSegment(at,a,b);
        double move=PointMath.calculateDistance(at,projected), shortest=Double.POSITIVE_INFINITY;
        for(Arm arm:arms) shortest=Math.min(shortest,PointMath.calculateDistance(at,arm.near()));
        double limit=Math.min(MAX_MOVE_SCALE*guideScale,ARM_MOVE_FRACTION*shortest);
        Point next=move>0?PointMath.interpolatePoint(at,projected,Math.min(1,limit/move)):at;
        Point tangent=calculateUnitDirection(a,b);
        if (guide.calculateCrossSeamContrast(next, tangent)<guide.calculateCrossSeamContrast(at, tangent))
            next = at;
        Map<Integer,Vertex> vertices=new TreeMap<>(geometry.vertices()); vertices.put(id,new Vertex(id,next));
        Map<Integer,Boundary> seams=new TreeMap<>(geometry.boundaries());
        for(int i=0;i<arms.size();i++) {
            Arm arm=arms.get(i);
            Point preferred=i==pair.first()?new Point(-tangent.x(),-tangent.y()):i==pair.second()?tangent:null;
            seams.put(arm.boundary().id(),adjustArm(geometry,arm,at,next,preferred));
        }
        try {return new PieceGeometry(geometry.domain(),vertices,seams,geometry.pieces(),geometry.highestPieceId(),geometry.highestBoundaryId());}
        catch(IllegalArgumentException rejected) {return geometry;}
    }

    /** Adjusts the segment adjacent to a moved endpoint, keeping its remote endpoint and controls where possible.
     * @param geometry source geometry
     * @param arm directed outward branch
     * @param old previous junction location
     * @param next proposed junction location
     * @param tangent preferred outward tangent, or null for the side arm
     * @return proposed shared seam in its original stored orientation
     * @see <a href="../../../../README.md#junctionrefinementadjustarm">Developer tutorial: endpoint handle adjustment</a>
     */
    private static Boundary adjustArm(PieceGeometry geometry,Arm arm,Point old,Point next,Point tangent) {
        Boundary seam=arm.boundary(); boolean reversed=arm.reversed();
        int index=reversed?seam.segments().size()-1:0;
        CurveSegment segment=seam.segments().get(index);
        if(reversed) segment=BezierMath.reverseSegment(segment);
        Point end=seam.joins().isEmpty()?geometry.vertices().get(reversed?seam.startVertexId():seam.endVertexId()).point()
                :reversed?seam.joins().getLast():seam.joins().getFirst();
        Point delta=new Point(next.x()-old.x(),next.y()-old.y());
        if(tangent!=null && calculateDotProduct(tangent,calculateUnitDirection(next,end))>0) {
            double handle=PointMath.calculateDistance(next,end)*HANDLE_FRACTION;
            Point remote=switch(segment) {
                case CurveSegment.Line ignored -> PointMath.interpolatePoint(end,old,HANDLE_FRACTION);
                case CurveSegment.Quadratic q -> PointMath.interpolatePoint(end,q.control(),2.0/3);
                case CurveSegment.Cubic c -> c.secondControl();
            };
            segment=new CurveSegment.Cubic(offsetPoint(next,tangent,handle),remote);
        } else if (segment instanceof CurveSegment.Cubic cubic) segment = new CurveSegment.Cubic(offsetPoint(
                cubic.firstControl(), delta, 1), cubic.secondControl());
        else if (segment instanceof CurveSegment.Quadratic quadratic) segment = new CurveSegment.Quadratic(
                offsetPoint(quadratic.control(), delta, .5));
        if(reversed) segment=BezierMath.reverseSegment(segment);
        List<CurveSegment> segments=new ArrayList<>(seam.segments()); segments.set(index,segment);
        return new Boundary(seam.id(),seam.startVertexId(),seam.endVertexId(),segments,seam.joins());
    }
}
