package mosaic.geometry;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import mosaic.model.*;

/** Checks contacts of original cutting primitives before filled-area operations can erase them.
 * Straight-line orientation uses PointMath. Curves use exact dyadic de Casteljau subdivision and
 * separating control-hull lines. Failure to establish separation or simplicity rejects the candidate.
 */
final class CuttingGeometryValidation {
    /** Maximum subdivision depth: approximately binary64 parameter precision; a resource limit,
     * not a promise to accept every simple curve or a physical manufacturing tolerance. */
    private static final int MAX_DEPTH = 52;
    /** Exact dyadic subdivision divisor. */
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    /** Utility class. */
    private CuttingGeometryValidation() {}

    /** Primitive endpoint identity; a vertex or a specific internal join of a boundary.
     * @param boundary boundary ID, zero for authoritative vertices
     * @param index vertex ID or join index
     */
    private record Junction(int boundary, int index) {}

    /** Original primitive and its control bounds.
     * @param controls ordered start, controls and end
     * @param start endpoint identity
     * @param end endpoint identity
     * @param left minimum control x
     * @param top minimum control y
     * @param right maximum control x
     * @param bottom maximum control y
     */
    private record Primitive(List<Point> controls, Junction start, Junction end, double left, double top, double right, double bottom) {
        /** Constructs a primitive with conservative control bounds.
         * @param points ordered control polygon
         * @param start start junction
         * @param end end junction
         */
        private Primitive(List<Point> points, Junction start, Junction end) {
            this(points, start, end, points.stream().mapToDouble(Point::x).min().orElseThrow(),
                    points.stream().mapToDouble(Point::y).min().orElseThrow(),
                    points.stream().mapToDouble(Point::x).max().orElseThrow(), points.stream().mapToDouble(Point::y).max().orElseThrow());
        }
    }

    /** Builds the authoritative primitive list and checks simplicity and pairwise contacts.
     * @param vertices authoritative junction records
     * @param boundaries authoritative unique cutting seams; collinear reversal has already been checked
     * @see <a href="../../../../README.md#cuttinggeometryvalidationvalidate">Developer tutorial: validate</a>
     */
    static void validate(Map<Integer, Vertex> vertices, Map<Integer, Boundary> boundaries) {
        Set<Point> locations = new HashSet<>();
        for (Vertex vertex : vertices.values()) if (!locations.add(vertex.point())) throw new IllegalArgumentException("Coincident vertices with different identities");
        List<Primitive> primitives = new ArrayList<>();
        for (Boundary boundary : boundaries.values()) {
            Point start = vertices.get(boundary.startVertexId()).point();
            Junction junction = new Junction(0,boundary.startVertexId());
            for (int i=0;i<boundary.segments().size();i++) {
                boolean last = i==boundary.segments().size()-1;
                Point end = last ? vertices.get(boundary.endVertexId()).point() : boundary.joins().get(i);
                Junction next = last ? new Junction(0,boundary.endVertexId()) : new Junction(boundary.id(),i);
                List<Point> points = switch (boundary.segments().get(i)) {
                    case CurveSegment.Line ignored -> List.of(start,end);
                    case CurveSegment.Quadratic q -> List.of(start,q.control(),end);
                    case CurveSegment.Cubic c -> List.of(start,c.firstControl(),c.secondControl(),end);
                };
                // Previously validated monotone collinear curves have exactly the line's locus.
                Point a=start,b=end;
                if (!a.equals(b) && points.stream().allMatch(p -> PointMath.orientation(a,b,p)==0)) points=List.of(a,b);
                if (points.size()>2) validateSimple(toExact(points),0);
                primitives.add(new Primitive(points,junction,next));
                start=end; junction=next;
            }
        }
        primitives.sort(Comparator.comparingDouble(Primitive::left));
        for (int i=0;i<primitives.size();i++) {
            Primitive a=primitives.get(i);
            for (int j=i+1;j<primitives.size();j++) {
                Primitive b=primitives.get(j);
                if (b.left()>a.right()) break;
                if (a.bottom()<b.top() || b.bottom()<a.top()) continue;
                validatePair(a,b);
            }
        }
    }

    /** Tests two original primitives, allowing only matching authoritative endpoint identities.
     * @param a first primitive
     * @param b second primitive
     */
    private static void validatePair(Primitive a, Primitive b) {
        Set<Point> shared = new HashSet<>();
        if (a.start().equals(b.start()) || a.start().equals(b.end())) shared.add(a.controls().getFirst());
        if (a.end().equals(b.start()) || a.end().equals(b.end())) shared.add(a.controls().getLast());
        if (a.controls().size()==2 && b.controls().size()==2) {
            Point p=a.controls().getFirst(), q=a.controls().getLast(), r=b.controls().getFirst(), s=b.controls().getLast();
            if (!PointMath.segmentsIntersect(p,q,r,s)) return;
            if (shared.size()!=1) throw new IllegalArgumentException("Nonincident or overlapping straight boundaries");
            Point common=shared.iterator().next(), u=p.equals(common)?q:p, v=r.equals(common)?s:r;
            if (PointMath.orientation(common,u,v)==0 && (PointMath.withinSegmentBounds(common,u,v) || PointMath.withinSegmentBounds(common,v,u))) {
                throw new IllegalArgumentException("Overlapping straight boundaries at junction");
            }
            return;
        }
        Set<ExactPoint> allowed = new HashSet<>();
        for (Point p : shared) allowed.add(new ExactPoint(p));
        requireSeparated(toExact(a.controls()),toExact(b.controls()),allowed,0);
    }

    /** Exact decimal representation of a binary coordinate; midpoint arithmetic stays exact.
     * @param x horizontal coordinate
     * @param y vertical coordinate
     */
    private record ExactPoint(BigDecimal x, BigDecimal y) {
        /** Converts actual binary-double values, not rounded decimal strings.
         * @param point represented input point
         */
        private ExactPoint(Point point) { this(new BigDecimal(point.x()),new BigDecimal(point.y())); }
        /** Canonicalizes scales for exact equality and hashing. */
        private ExactPoint { x=x.stripTrailingZeros(); y=y.stripTrailingZeros(); }
        /** Returns an exact midpoint for dyadic subdivision.
         * @param other adjacent control
         * @return midpoint
         */
        private ExactPoint midpoint(ExactPoint other) { return new ExactPoint(x.add(other.x).divide(TWO),y.add(other.y).divide(TWO)); }
    }

    /** Converts a control polygon exactly.
     * @param points finite represented controls
     * @return exact-coordinate control polygon
     */
    private static List<ExactPoint> toExact(List<Point> points) { return points.stream().map(ExactPoint::new).toList(); }

    /** Proves injectivity via monotone coordinate or recursively separated subarcs.
     * For a closed curve, the original coincident endpoints may also meet.
     * @param curve exact control polygon
     * @param depth subdivision depth
     * @see <a href="../../../../README.md#cuttinggeometryvalidationvalidatesimple">Developer tutorial: validateSimple</a>
     */
    private static void validateSimple(List<ExactPoint> curve, int depth) {
        if (depth>0 && curve.getFirst().equals(curve.getLast())) throw new IllegalArgumentException("Closed proper subarc of Bézier boundary");
        if (monotone(curve,true) || monotone(curve,false)) return;
        if (depth>=MAX_DEPTH) throw new IllegalArgumentException("Cannot establish Bézier simplicity at subdivision limit");
        var halves=subdivide(curve);
        validateSimple(halves.getFirst(),depth+1); validateSimple(halves.getLast(),depth+1);
        Set<ExactPoint> allowed=new HashSet<>(); allowed.add(halves.getFirst().getLast());
        if (curve.getFirst().equals(curve.getLast())) allowed.add(curve.getFirst());
        requireSeparated(halves.getFirst(),halves.getLast(),allowed,0);
    }

    /** Tests whether all control differences share a nonzero monotone coordinate direction.
     * Bernstein basis positivity then gives strict monotonicity on the curve interior.
     * @param curve exact control polygon
     * @param x true for horizontal coordinate
     * @return whether monotonicity certifies injectivity
     */
    private static boolean monotone(List<ExactPoint> curve, boolean x) {
        boolean positive=false,negative=false;
        for (int i=1;i<curve.size();i++) {
            int sign=x?curve.get(i).x().compareTo(curve.get(i-1).x()):curve.get(i).y().compareTo(curve.get(i-1).y());
            positive|=sign>0; negative|=sign<0;
        }
        return positive!=negative;
    }

    /** Splits a control polygon at one half using exact de Casteljau interpolation.
     * @param curve exact control polygon
     * @return left and right control polygons
     * @see <a href="../../../../README.md#cuttinggeometryvalidationsubdivide">Developer tutorial: subdivide</a>
     */
    private static List<List<ExactPoint>> subdivide(List<ExactPoint> curve) {
        List<ExactPoint> work=new ArrayList<>(curve), left=new ArrayList<>(),right=new ArrayList<>();
        left.add(work.getFirst()); right.add(work.getLast());
        while (work.size()>1) {
            List<ExactPoint> next=new ArrayList<>();
            for (int i=1;i<work.size();i++) next.add(work.get(i-1).midpoint(work.get(i)));
            left.add(next.getFirst()); right.addFirst(next.getLast()); work=next;
        }
        return List.of(left,right);
    }

    /** Establishes disjointness except approved endpoint contacts by control-hull separation.
     * Subdivision cannot erase a curve crossing because all arithmetic here is exact.
     * @param a first exact control polygon
     * @param b second exact control polygon
     * @param allowed authorized shared endpoints
     * @param depth total pair subdivision depth
     * @see <a href="../../../../README.md#cuttinggeometryvalidationrequireseparated">Developer tutorial: requireSeparated</a>
     */
    private static void requireSeparated(List<ExactPoint> a,List<ExactPoint> b,Set<ExactPoint> allowed,int depth) {
        if (separated(a,b,allowed)) return;
        if (depth>=MAX_DEPTH) throw new IllegalArgumentException("Intersecting or unresolved Bézier boundaries at subdivision limit");
        if (diameter(a).compareTo(diameter(b))>=0) {
            for (var half:subdivide(a)) requireSeparated(half,b,allowed,depth+1);
        } else {
            for (var half:subdivide(b)) requireSeparated(a,half,allowed,depth+1);
        }
    }

    /** Returns maximum axis extent of a control polygon.
     * @param curve exact polygon
     * @return maximum axis extent
     */
    private static BigDecimal diameter(List<ExactPoint> curve) {
        BigDecimal minX=curve.getFirst().x(),maxX=minX,minY=curve.getFirst().y(),maxY=minY;
        for (var p:curve) { minX=minX.min(p.x());maxX=maxX.max(p.x());minY=minY.min(p.y());maxY=maxY.max(p.y()); }
        return maxX.subtract(minX).max(maxY.subtract(minY));
    }

    /** Tests axis bounds and candidate separating hull lines through pairs of controls.
     * A curve with a control strictly off a supporting line has its entire open parameter interval
     * strictly off that line (positive Bernstein weights). Only endpoints can then contact the line.
     * @param a first exact polygon
     * @param b second exact polygon
     * @param allowed authorized endpoint contacts
     * @return true only when separation is established
     * @see <a href="../../../../README.md#cuttinggeometryvalidationseparated">Developer tutorial: separated</a>
     */
    private static boolean separated(List<ExactPoint> a,List<ExactPoint> b,Set<ExactPoint> allowed) {
        for (boolean x:new boolean[]{true,false}) {
            var ac=a.stream().map(p->x?p.x():p.y()).toList(); var bc=b.stream().map(p->x?p.x():p.y()).toList();
            if (java.util.Collections.max(ac).compareTo(java.util.Collections.min(bc))<0
                    || java.util.Collections.max(bc).compareTo(java.util.Collections.min(ac))<0) return true;
        }
        List<ExactPoint> all=new ArrayList<>(a);all.addAll(b);
        for (int i=0;i<all.size();i++) for(int j=i+1;j<all.size();j++) {
            var p=all.get(i);var q=all.get(j);if(p.equals(q))continue;
            int[] sa=sideRange(a,p,q),sb=sideRange(b,p,q);
            if (sa[1]<=0 && sb[0]>=0 || sb[1]<=0 && sa[0]>=0) {
                if (sa[1]<0 || sa[0]>0 || sb[1]<0 || sb[0]>0) return true;
                boolean aOn=sa[0]==0&&sa[1]==0,bOn=sb[0]==0&&sb[1]==0;
                if (aOn&&bOn) continue;
                if (!aOn && endpointsAuthorized(a,p,q,allowed) || !bOn && endpointsAuthorized(b,p,q,allowed)) return true;
            }
        }
        return false;
    }

    /** Checks that every endpoint on a supporting line is an authorized contact.
     * @param curve noncollinear-to-line polygon
     * @param p line start
     * @param q line end
     * @param allowed authorized points
     * @return true if no unauthorized endpoint can contact the supporting line
     */
    private static boolean endpointsAuthorized(List<ExactPoint> curve,ExactPoint p,ExactPoint q,Set<ExactPoint> allowed) {
        return (side(p,q,curve.getFirst())!=0||allowed.contains(curve.getFirst()))
                && (side(p,q,curve.getLast())!=0||allowed.contains(curve.getLast()));
    }

    /** Determines the range of exact orientation signs across a control hull.
     * @param curve control polygon
     * @param p line start
     * @param q line end
     * @return minimum and maximum sign
     */
    private static int[] sideRange(List<ExactPoint> curve,ExactPoint p,ExactPoint q) {
        int min=1,max=-1;for(var c:curve){int s=side(p,q,c);min=Math.min(min,s);max=Math.max(max,s);}return new int[]{min,max};
    }

    /** Exact orientation determinant of subdivided controls.
     * @param a first point
     * @param b second point
     * @param c third point
     * @return exact sign
     */
    private static int side(ExactPoint a,ExactPoint b,ExactPoint c) {
        return PointMath.orientation(a.x(), a.y(), b.x(), b.y(), c.x(), c.y());
    }
}
