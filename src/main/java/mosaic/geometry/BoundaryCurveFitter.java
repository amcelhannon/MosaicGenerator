package mosaic.geometry;

import java.util.*;
import mosaic.model.*;

/** Shared straight and cubic fitting, adapted from the owner's historical SeamMath and FlowingSeamRefiner.
 * Uses chord-length parameterization, fixed tangent directions and a bounded least-squares solve.
 */
final class BoundaryCurveFitter {
    /** Historical dimensionless regularization favoring chord/3 handles. */
    private static final double REGULARIZATION = .001;
    /** Historical constrained handle fractions. */
    private static final double MIN_HANDLE = .08, MAX_HANDLE = .77;
    /** Samples to check the fitted curve's reverse distance to the guide. */
    private static final int CURVE_CHECK_STEPS = 16;
    /** Utility class. */
    private BoundaryCurveFitter() {}

    /** Traces lines by their endpoints. For each Bézier segment, samples equal parameter
     * intervals using {@code max(2, ceil(controlPolygonLength / step))} subdivisions.
     * The control polygon estimates sampling density. Actual distances between samples vary.
     * @param geometry source geometry
     * @param boundary shared seam
     * @param step positive desired geometric sampling distance
     * @return ordered trace including exact endpoints and original segment joins
     * @see <a href="../../../../README.md#boundarycurvefittertraceboundary">Developer tutorial: curve trace</a>
     */
    static List<Point> traceBoundary(PieceGeometry geometry, Boundary boundary, double step) {
        List<Point> points = new ArrayList<>();
        Point start = geometry.vertices().get(boundary.startVertexId()).point(); points.add(start);
        for (int i = 0; i < boundary.segments().size(); i++) {
            Point end = i < boundary.joins().size() ? boundary.joins().get(i) : geometry.vertices().get(boundary.endVertexId()).point();
            CurveSegment segment = boundary.segments().get(i);
            double length = switch (segment) {
                case CurveSegment.Line ignored -> PointMath.calculateDistance(start, end);
                case CurveSegment.Quadratic q -> PointMath.calculateDistance(start,q.control())+PointMath.calculateDistance(q.control(),end);
                case CurveSegment.Cubic c -> PointMath.calculateDistance(start,c.firstControl())+PointMath.calculateDistance(c.firstControl(),c.secondControl())+PointMath.calculateDistance(c.secondControl(),end);
            };
            int intervals = segment instanceof CurveSegment.Line ? 1 : Math.max(2,(int)Math.ceil(length/step));
            for (int j=1;j<=intervals;j++) points.add(BezierMath.evaluatePoint(start,segment,end,(double)j/intervals));
            start=end;
        }
        return points;
    }

    /** Measures the length of a polyline.
     * @param points ordered trace
     * @return length in design units
     * @see <a href="../../../../README.md#boundarycurvefittercalculatepolylinelength">Developer tutorial: BoundaryCurveFitter.calculatePolylineLength</a>
     */
    static double calculatePolylineLength(List<Point> points) {
        double total=0;
        for(int i=1;i<points.size();i++) total+=PointMath.calculateDistance(points.get(i-1),points.get(i));
        return total;
    }

    /** Resamples at equal arc-length intervals along the input polyline, retaining its endpoints.
     * Straight-line distances can differ across bends. Adapted from historical SeamMath.resample.
     * @param points ordered nondegenerate trace
     * @param step desired maximum spacing
     * @return guide points in order along the trace
     * @see <a href="../../../../README.md#boundarycurvefitterresampletrace">Developer tutorial: arc-length resampling</a>
     */
    static List<Point> resampleTrace(List<Point> points,double step) {
        double total=calculatePolylineLength(points), traversedLength=0;
        int intervals=Math.max(1,(int)Math.ceil(total/step)), edge=1;
        List<Point> result=new ArrayList<>(); result.add(points.getFirst());
        for(int i=1;i<intervals;i++) {
            double targetArcLength=total*i/intervals;
            double edgeLength=PointMath.calculateDistance(points.get(edge-1),points.get(edge));
            while (edge<points.size()-1 && (edgeLength==0 || targetArcLength>traversedLength+edgeLength)) {
                traversedLength+=edgeLength;
                edge++;
                edgeLength = PointMath.calculateDistance(points.get(edge-1), points.get(edge));
            }
            if (edgeLength>0)
                result.add(PointMath.interpolatePoint(points.get(edge-1), points.get(edge),
                        (targetArcLength - traversedLength) / edgeLength));
        }
        result.add(points.getLast()); return result;
    }

    /** Returns the forward unit direction, or zero for coincident points.
     * @param a start
     * @param b end
     * @return unit vector or zero
     * @see <a href="../../../../README.md#boundarycurvefittercalculateunitdirection">Developer tutorial: BoundaryCurveFitter.calculateUnitDirection</a>
     */
    static Point calculateUnitDirection(Point a,Point b) {
        double d=PointMath.calculateDistance(a,b);
        return d==0?new Point(0,0):new Point((b.x()-a.x())/d,(b.y()-a.y())/d);
    }

    /** Returns the dot product of two directions.
     * @param a first vector
     * @param b second vector
     * @return scalar product
     * @see <a href="../../../../README.md#boundarycurvefittercalculatedotproduct">Developer tutorial: BoundaryCurveFitter.calculateDotProduct</a>
     */
    static double calculateDotProduct(Point a,Point b) { return a.x()*b.x()+a.y()*b.y(); }

    /** Displaces a point along a direction.
     * @param p origin
     * @param direction displacement direction
     * @param distance signed scale
     * @return displaced point
     * @see <a href="../../../../README.md#boundarycurvefitteroffsetpoint">Developer tutorial: BoundaryCurveFitter.offsetPoint</a>
     */
    static Point offsetPoint(Point p, Point direction, double distance) {
        return new Point(p.x()+direction.x()*distance, p.y()+direction.y()*distance);
    }

    /** Walks along an original trace from an existing vertex to a geometric probe distance.
     * @param points ordered trace
     * @param index starting vertex index
     * @param direction traversal direction, either -1 or 1
     * @param distance nonnegative desired arc length
     * @return interpolated probe, clamped to the trace endpoint
     * @see <a href="../../../../README.md#boundarycurvefitterfindpointalongtrace">Developer tutorial: arc-length corner probes</a>
     */
    static Point findPointAlongTrace(List<Point> points, int index, int direction, double distance) {
        Point current = points.get(index);
        for (int i = index + direction; i >= 0 && i < points.size(); i += direction) {
            Point next = points.get(i);
            double length = PointMath.calculateDistance(current, next);
            if (length > 0 && distance <= length) {
                return PointMath.interpolatePoint(current, next, distance / length);
            }
            distance -= length;
            current = next;
        }
        return current;
    }

    /** Fits an entire guide, keeping its corner anchors and exact endpoint identities.
     * @param seam original seam defining IDs
     * @param guide source-guided trace
     * @param corners fixed corner flags
     * @param limits per-sample allowed fit deviation in geometry units
     * @param style permitted segment type
     * @return proposed boundary, not yet validated as a partition
     * @see <a href="../../../../README.md#boundarycurvefitterfitboundary">Developer tutorial: anchored fitting</a>
     */
    static Boundary fitBoundary(Boundary seam,List<Point> guide,boolean[] corners,double[] limits,RefinementOptions.Style style) {
        List<CurveSegment> segments=new ArrayList<>(); List<Point> ends=new ArrayList<>();
        int start=0;
        for(int i=1;i<guide.size();i++) if(corners[i]) {
            fitSpan(guide,limits,start,i,start,i,style,segments,ends); start=i;
        }
        ends.removeLast();
        return new Boundary(seam.id(),seam.startVertexId(),seam.endVertexId(),segments,ends);
    }

    /** Fits or recursively divides a corner-bounded span. Internal subdivisions share tangent estimates.
     * @param points guide
     * @param limits per-sample fit allowance
     * @param firstSampleIndex first sample
     * @param lastSampleIndex last sample
     * @param cornerLo first anchor of the parent corner interval
     * @param cornerHi last anchor of the parent corner interval
     * @param style allowed curve family
     * @param segments accumulated output segments
     * @param ends corresponding segment endpoints
     * @see <a href="../../../../README.md#boundarycurvefitterfitspan">Developer tutorial: recursive fitting</a>
     */
    private static void fitSpan(List<Point> points,double[] limits,int firstSampleIndex,int lastSampleIndex,
            int cornerLo,int cornerHi,
                                RefinementOptions.Style style,List<CurveSegment> segments,List<Point> ends) {
        Point start=points.get(firstSampleIndex),end=points.get(lastSampleIndex);
        if (lastSampleIndex==firstSampleIndex+1) { segments.add(new CurveSegment.Line()); ends.add(end); return; }
        int worstSampleIndex=firstSampleIndex+1; double maximumNormalizedError=0;
        for(int i=firstSampleIndex+1;i<lastSampleIndex;i++) {
            double ratio=PointMath.calculateDistance(points.get(i),PointMath.findClosestPointOnSegment(points.get(i),start,end))/limits[i];
            if (ratio>maximumNormalizedError) { maximumNormalizedError = ratio; worstSampleIndex = i; }
        }
        if(!start.equals(end) && maximumNormalizedError<=1) {
            segments.add(new CurveSegment.Line()); ends.add(end); return;
        }
        if(style!=RefinementOptions.Style.STRAIGHT && !start.equals(end)) {
            Point first = calculateUnitDirection(points.get(Math.max(cornerLo, firstSampleIndex-1)), points.get(
                    Math.min(lastSampleIndex, firstSampleIndex+1)));
            Point last = calculateUnitDirection(points.get(Math.max(firstSampleIndex, lastSampleIndex-1)),
                    points.get(Math.min(cornerHi, lastSampleIndex+1)));
            CurveSegment.Cubic cubic = fitCubic(points, firstSampleIndex, lastSampleIndex, first, last);
            if (cubic!=null && meetsFitCriteria(points, limits, firstSampleIndex, lastSampleIndex, cubic)) {
                segments.add(cubic); ends.add(end); return;
            }
        }
        // A balanced fallback prevents pathological recursion on a long almost straight span.
        int quarter=Math.max(1,(lastSampleIndex-firstSampleIndex)/4);
        int split=Math.clamp(worstSampleIndex,firstSampleIndex+quarter,lastSampleIndex-quarter);
        fitSpan(points,limits,firstSampleIndex,split,cornerLo,cornerHi,style,segments,ends);
        fitSpan(points,limits,split,lastSampleIndex,cornerLo,cornerHi,style,segments,ends);
    }

    /** Solves two regularized normal equations for cubic handle lengths with fixed endpoint tangents.
     * Adapted from historical SeamMath.fitCubic; standard cubic Bernstein basis, no new external source.
     * @param points ordered guide
     * @param firstSampleIndex first sample
     * @param lastSampleIndex last sample
     * @param first forward starting unit tangent
     * @param last forward ending unit tangent
     * @return bounded forward cubic or null when the tangents cannot support one
     * @see <a href="../../../../README.md#boundarycurvefitterfitcubic">Developer tutorial: tangent-constrained least squares</a>
     */
    private static CurveSegment.Cubic fitCubic(List<Point> points, int firstSampleIndex, int lastSampleIndex,
            Point first, Point last) {
        Point start = points.get(firstSampleIndex), end = points.get(lastSampleIndex),
                chordDirection = calculateUnitDirection(start, end);
        if (calculateDotProduct(first, chordDirection)<=0 || calculateDotProduct(last, chordDirection)<=0)
            return null;
        double chord = PointMath.calculateDistance(start, end), total = calculatePolylineLength(points.subList(
                firstSampleIndex, lastSampleIndex+1)), traversedLength = 0;
        // aa, ab and bb form the symmetric normal matrix for the two handle lengths.
        // ar and br are the right-hand side, including the chord-based regularization.
        double aa=REGULARIZATION, ab=0, bb=REGULARIZATION, ar=REGULARIZATION*chord/3, br=ar;
        for(int i=firstSampleIndex+1;i<lastSampleIndex;i++) {
            traversedLength+=PointMath.calculateDistance(points.get(i-1), points.get(i));
            double t = traversedLength/total, s = 1-t;
            double a=3*s*s*t,b=-3*s*t*t;
            Point baseline=PointMath.interpolatePoint(start,end,t*t*(3-2*t));
            Point residual=new Point(points.get(i).x()-baseline.x(),points.get(i).y()-baseline.y());
            aa+=a*a; ab+=a*b*calculateDotProduct(first,last); bb+=b*b;
            ar+=a*calculateDotProduct(first,residual); br+=b*calculateDotProduct(last,residual);
        }
        double determinant=aa*bb-ab*ab;
        double startHandleLength = Math.clamp((ar*bb-br*ab)/determinant, MIN_HANDLE*chord, MAX_HANDLE*chord);
        double endHandleLength = Math.clamp((br*aa-ar*ab)/determinant, MIN_HANDLE*chord, MAX_HANDLE*chord);
        Point c1 = offsetPoint(start, first, startHandleLength), c2 = offsetPoint(end, last, -endHandleLength);
        if(calculateDotProduct(calculateUnitDirection(c1,c2),chordDirection)<0) return null;
        return new CurveSegment.Cubic(c1,c2);
    }

    /** Checks both guide-to-curve parameter error and sampled curve-to-guide distance.
     * This is an artistic fit check, not a proof of topology or a certified Hausdorff bound.
     * @param points ordered guide
     * @param limits local allowances
     * @param firstSampleIndex first sample
     * @param lastSampleIndex last sample
     * @param cubic candidate curve
     * @return whether the candidate meets the sampled fit criteria
     * @see <a href="../../../../README.md#boundarycurvefittermeetsfitcriteria">Developer tutorial: fit verification</a>
     */
    private static boolean meetsFitCriteria(List<Point> points, double[] limits, int firstSampleIndex,
            int lastSampleIndex, CurveSegment.Cubic cubic) {
        Point start=points.get(firstSampleIndex),end=points.get(lastSampleIndex);
        double total = calculatePolylineLength(points.subList(firstSampleIndex, lastSampleIndex+1)),
                traversedLength = 0;
        for(int i=firstSampleIndex+1;i<lastSampleIndex;i++) {
            traversedLength+=PointMath.calculateDistance(points.get(i-1),points.get(i));
            if (PointMath.calculateDistance(points.get(i),
                    BezierMath.evaluatePoint(start, cubic, end, traversedLength / total)) > limits[i])
                return false;
        }
        int checks=Math.max(CURVE_CHECK_STEPS,lastSampleIndex-firstSampleIndex);
        for(int j=1;j<checks;j++) {
            Point p=BezierMath.evaluatePoint(start,cubic,end,(double)j/checks);
            double nearest=Double.POSITIVE_INFINITY, allowance=0;
            for(int i=firstSampleIndex+1;i<=lastSampleIndex;i++) {
                double d=PointMath.calculateDistance(p,PointMath.findClosestPointOnSegment(p,points.get(i-1),points.get(i)));
                if(d<nearest) { nearest=d; allowance=Math.min(limits[i-1],limits[i]); }
            }
            if(nearest>allowance) return false;
        }
        return true;
    }
}
