package mosaic.geometry;

import java.awt.image.BufferedImage;
import java.util.*;
import mosaic.model.*;
import mosaic.image.ContourAnalysis;
import static mosaic.geometry.BoundaryCurveFitter.*;

/** Bounded image-guided normal-offset search adapted from historical SharedSeamRefiner and FlowingSeamRefiner. */
final class SeamGuide {
    /** Historical refinement scale: four guide steps across an average square piece (not analysis cells). */
    private static final double GUIDE_STEPS_PER_PIECE = 4;
    /** Historical forward-direction dot limit for a significant broad turn (not a raster-step angle).
     * Adapted from the owner's historical IntarsiaContourRefiner / FlowingSeamRefiner; the new probes use
     * arc length and visible contour support rather than resampled point indices. Not a universal corner test.
     */
    private static final double CORNER_DOT = .28;
    /** Historical resampling spacing, maximum normal displacement, and clearance fraction. */
    private static final double SAMPLE_SCALE=.85, MAX_SHIFT_SCALE=.65, CLEARANCE_FRACTION=.42;
    /** Historical straight/curved/flowing fit scales, in piece-relative guide-scale units. */
    private static final double STRAIGHT_ERROR=.54, CURVED_ERROR=.40, FLOW_QUIET_ERROR=3.15, FLOW_STRONG_ERROR=.58;
    /** Historical normal-search discretization and smoothing. */
    private static final int CHOICES=7, CENTER=CHOICES/2, TANGENT_WINDOW=2;
    /** Oklab adaptation: reward contrast of 0.1 with unit score; penalize offsets and offset jumps. */
    private static final double CONTRAST_SCALE=.1, OFFSET_COST=.06, JUMP_COST=.16, RIDGE_NEARBY_WEIGHT=.80;
    /** Historical smoothing and clearance-limited movement fractions. */
    private static final double SMOOTH_FRACTION=.82, SMOOTH_CLEARANCE=.30, FINAL_SMOOTH=.30;
    /** Positive numerical floor on a fit allowance, expressed relative to the geometric sampling scale. */
    private static final double MIN_FIT_FRACTION=.02;
    /** Radius for probing contrast, in guide-scale units, with a half-original-pixel floor. */
    private static final double PROBE_SCALE=.30, PIXEL_RADIUS=.5;
    /** Shared source contrast probe. */
    private final ContourAnalysis contours;
    /** Characteristic seam scale in normalized geometry units. */
    private final double guideScale;
    /** Current shared traces indexed by seam ID for fitting, fallback and clearance estimation. */
    private final Map<Integer,List<Point>> traces;

    /** Prepares read-only local guiding resources for one snapshot.
     * @param image original source
     * @param source recorded source mapping
     * @param geometry current validated partition
     * @param guideScale positive piece-relative geometric guide scale
     */
    SeamGuide(BufferedImage image,SourceTransformation source,PieceGeometry geometry,double guideScale) {
        this.guideScale=guideScale;
        contours=new ContourAnalysis(image,source);
        traces=new TreeMap<>();
        for (Boundary b:geometry.boundaries().values())
            traces.put(b.id(), traceBoundary(geometry, b, guideScale*SAMPLE_SCALE));
    }

    /** Returns the historical piece-relative guidance length, independent of analysis lattice pitch.
     * @param averagePieceArea requested average piece area in squared geometry units, positive
     * @return one quarter of the side of a square with that area
     * @see <a href="../../../../README.md#seamguidecalculateguidescale">Developer tutorial: characteristic guide scale</a>
     */
    static double calculateGuideScale(double averagePieceArea) {
        return Math.sqrt(averagePieceArea) / GUIDE_STEPS_PER_PIECE;
    }

    /** Builds a smoothed, image-guided trace then fits the selected family of segments.
     * @param seam shared boundary to improve
     * @param style requested treatment
     * @return unvalidated candidate, or original for a short simple seam
     * @see <a href="../../../../README.md#seamguideproposeboundary">Developer tutorial: source-guided seam proposal</a>
     */
    Boundary proposeBoundary(Boundary seam,RefinementOptions.Style style) {
        List<Point> route=traces.get(seam.id());
        if (calculatePolylineLength(route)<2*guideScale || route.size()<=2 && style==RefinementOptions.Style.STRAIGHT)
            return seam;
        Set<Point> anchors = findCorners(route);
        List<Point> points = new ArrayList<>();
        int start = 0;
        // Resample between original anchors, never across one. The original corner remains a fit endpoint.
        for (int i = 1; i < route.size(); i++) {
            if (!anchors.contains(route.get(i))) continue;
            List<Point> span = resampleTrace(route.subList(start, i + 1), guideScale * SAMPLE_SCALE);
            points.addAll(span.subList(0, span.size() - 1));
            start = i;
        }
        points.add(route.getLast());
        if (points.size() < 3) return seam;
        int last = points.size() - 1;
        boolean[] corners = new boolean[points.size()];
        for (int i = 0; i <= last; i++) corners[i] = anchors.contains(points.get(i));
        double[] clearance=new double[points.size()], limits=new double[points.size()];
        List<Point> base=new ArrayList<>(points);
        for(int i=1;i<last;i++) {
            Point p=points.get(i);
            clearance[i]=estimateClearance(p,seam.id());
            if(!corners[i]) {
                Point average=PointMath.interpolatePoint(points.get(i-1),points.get(i+1),.5);
                double distance=PointMath.calculateDistance(p,average);
                if(distance>0) base.set(i,PointMath.interpolatePoint(p,average,Math.min(SMOOTH_FRACTION,SMOOTH_CLEARANCE*clearance[i]/distance)));
            }
        }
        List<Point> guide=chooseOffsets(base,corners,clearance);
        for(int i=1;i<last;i++) {
            Point tangent=calculateUnitDirection(guide.get(i-1),guide.get(i+1));
            double support=calculateEdgeSupport(guide.get(i),tangent);
            double tolerance=switch(style) {
                case STRAIGHT -> STRAIGHT_ERROR;
                case CURVED -> CURVED_ERROR;
                case FLOWING -> FLOW_QUIET_ERROR-(FLOW_QUIET_ERROR-FLOW_STRONG_ERROR)*support;
            };
            limits[i]=Math.max(guideScale*MIN_FIT_FRACTION,Math.min(guideScale*tolerance,CLEARANCE_FRACTION*clearance[i]));
        }
        limits[0]=limits[1]; limits[last]=limits[last-1];
        Boundary candidate=fitBoundary(seam,guide,corners,limits,style);
        // A new guide must simplify or preserve complexity, rather than fragment a formerly simple seam.
        return candidate.segments().size()<=seam.segments().size()?candidate:seam;
    }

    /** Provides the historical conservative fallback for seams unchanged after the guided pass.
     * Simplifies the original polygonal trace without moving its samples, using the same line fitter.
     * @param seam original shared boundary
     * @return less complex line proposal, or unchanged boundary
     * @see <a href="../../../../README.md#seamguidesimplifyoriginalboundary">Developer tutorial: conservative fallback</a>
     */
    Boundary simplifyOriginalBoundary(Boundary seam) {
        List<Point> points=traces.get(seam.id());
        if(points.size()<=2 || seam.segments().stream().anyMatch(s->!(s instanceof CurveSegment.Line))) return seam;
        Set<Point> retained = findCorners(points);
        boolean[] anchors = new boolean[points.size()];
        for (int i = 0; i < points.size(); i++) anchors[i] = retained.contains(points.get(i));
        double[] limits=new double[points.size()];
        for (int i = 1;i<points.size()-1;i++)
            limits[i] = Math.max(guideScale*MIN_FIT_FRACTION, Math.min(STRAIGHT_ERROR*guideScale,
                    CLEARANCE_FRACTION*estimateClearance(points.get(i), seam.id())));
        limits[0]=limits[1]; limits[points.size()-1]=limits[points.size()-2];
        Boundary candidate=fitBoundary(seam,points,anchors,limits,RefinementOptions.Style.STRAIGHT);
        return candidate.segments().size()<seam.segments().size()?candidate:seam;
    }

    /** Locates source-supported turns on the original trace, before regular sampling can remove them.
     * Broad arc-length probes ignore individual alternating raster turns. Both arms must lie on a local
     * contrast ridge; otherwise the turn remains eligible for ordinary source-guided movement.
     * @param route ordered trace retaining original joins
     * @return retained original points, including endpoints and a distinct anchor for a closed seam
     * @see <a href="../../../../README.md#seamguidefindcorners">Developer tutorial: source-supported corner anchors</a>
     */
    private Set<Point> findCorners(List<Point> route) {
        Set<Point> anchors = new HashSet<>();
        anchors.add(route.getFirst());
        anchors.add(route.getLast());
        double span = guideScale * SAMPLE_SCALE;
        double best = CORNER_DOT;
        Point candidate = null;
        for (int i = 1; i < route.size() - 1; i++) {
            Point at = route.get(i);
            Point before = findPointAlongTrace(route, i, -1, span);
            Point after = findPointAlongTrace(route, i, 1, span);
            Point incoming = calculateUnitDirection(before, at), outgoing = calculateUnitDirection(at, after);
            double turn = calculateDotProduct(incoming, outgoing);
            boolean supported = turn < CORNER_DOT
                    && isContourRidge(PointMath.interpolatePoint(before, at, .5), incoming)
                    && isContourRidge(PointMath.interpolatePoint(at, after, .5), outgoing);
            // A run of neighboring corner candidates represents one turn, not several mandatory vertices.
            if (supported) {
                if (candidate != null && PointMath.calculateDistance(candidate, at) >= span) {
                    anchors.add(candidate);
                    candidate = null;
                    best = CORNER_DOT;
                }
                if (turn < best) {
                    best = turn;
                    candidate = at;
                }
            } else if (candidate != null) {
                anchors.add(candidate);
                candidate = null;
                best = CORNER_DOT;
            }
        }
        if (candidate != null) anchors.add(candidate);
        if (route.getFirst().equals(route.getLast()) && anchors.size() == 1) {
            anchors.add(route.get(route.size() / 2));
        }
        return anchors;
    }

    /** Checks whether a trace arm has greater cross-seam contrast than nearby parallel probes.
     * @param point center of the arm probe
     * @param tangent arm direction
     * @return true for a localized visible-color ridge, not merely a broad gradient
     */
    private boolean isContourRidge(Point point, Point tangent) {
        return calculateCrossSeamContrast(point, tangent) > calculateNearbyContrast(point, tangent);
    }

    /** Computes mean contrast at the two existing normal-search limits.
     * @param point center of the seam probe
     * @param tangent local unit direction
     * @return nearby mean cross-seam contrast
     */
    private double calculateNearbyContrast(Point point, Point tangent) {
        Point normal = new Point(-tangent.y(), tangent.x());
        double distance = MAX_SHIFT_SCALE * guideScale;
        return (calculateCrossSeamContrast(offsetPoint(point, normal, distance), tangent)
                + calculateCrossSeamContrast(offsetPoint(point, normal, -distance), tangent)) / 2;
    }

    /** Selects a coherent sequence of normal offsets by dynamic programming, not independent pointwise maximization.
     * @param base smoothed trace with fixed endpoints
     * @param corners anchored significant turns
     * @param clearance distance estimates to other boundaries
     * @return best trace for the declared ridge/displacement/jump score
     * @see <a href="../../../../README.md#seamguidechooseoffsets">Developer tutorial: normal-offset dynamic programming</a>
     */
    private List<Point> chooseOffsets(List<Point> base,boolean[] corners,double[] clearance) {
        int sampleCount=base.size();
        Point[][] positions = new Point[sampleCount][CHOICES];
        double[][] scores = new double[sampleCount][CHOICES];
        int[][] predecessorState = new int[sampleCount][CHOICES];
        for(int i=0;i<sampleCount;i++) Arrays.fill(scores[i],Double.NEGATIVE_INFINITY);
        scores[0][CENTER]=0; positions[0][CENTER]=base.getFirst();
        for(int i=1;i<sampleCount;i++) {
            Point tangent = calculateUnitDirection(base.get(Math.max(0, i-TANGENT_WINDOW)), base.get(Math.min(
                    sampleCount-1, i+TANGENT_WINDOW)));
            Point normal=new Point(-tangent.y(),tangent.x());
            double maxNormalDisplacement = Math.min(MAX_SHIFT_SCALE*guideScale, CLEARANCE_FRACTION*clearance[i]);
            for(int j=0;j<CHOICES;j++) {
                if(corners[i] && j!=CENTER) continue;
                Point candidatePoint = offsetPoint(base.get(i), normal, (j-CENTER)*maxNormalDisplacement/CENTER);
                positions[i][j] = candidatePoint;
                double ridge=calculateCrossSeamContrast(candidatePoint,tangent);
                double nearbyContrast = calculateNearbyContrast(candidatePoint, tangent);
                double reward = Math.max(0, ridge - RIDGE_NEARBY_WEIGHT * nearbyContrast) / CONTRAST_SCALE
                        - OFFSET_COST * Math.abs(j - CENTER);
                for(int k=0;k<CHOICES;k++) {
                    double candidateScore=scores[i-1][k]+reward-JUMP_COST*(j-k)*(j-k);
                    if (candidateScore > scores[i][j]) {
                        scores[i][j] = candidateScore;
                        predecessorState[i][j] = k;
                    }
                }
            }
        }
        List<Point> guide=new ArrayList<>(base); int offsetState=CENTER;
        for (int i = sampleCount-1;i>=0;i--) {
            guide.set(i, positions[i][offsetState]);
            offsetState = predecessorState[i][offsetState];
        }
        List<Point> smoothed=new ArrayList<>(guide);
        for (int i = 1;i<sampleCount-1;i++)
            if (!corners[i]) smoothed.set(i, PointMath.interpolatePoint(guide.get(i),
                PointMath.interpolatePoint(guide.get(i-1),guide.get(i+1),.5),FINAL_SMOOTH));
        return smoothed;
    }

    /** Estimates available room to adjacent traces, capped to the largest useful fit allowance.
     * @param p guide point
     * @param seamId seam whose own trace is excluded
     * @return capped nearest sampled-polyline distance estimate, not a certified curve clearance
     * @see <a href="../../../../README.md#seamguideestimateclearance">Developer tutorial: clearance estimate</a>
     */
    private double estimateClearance(Point p,int seamId) {
        double best=guideScale*FLOW_QUIET_ERROR/CLEARANCE_FRACTION;
        for(var entry:traces.entrySet()) if(entry.getKey()!=seamId) {
            var points=entry.getValue();
            for(int i=1;i<points.size();i++) {
                Point a=points.get(i-1),b=points.get(i);
                if(p.x()<Math.min(a.x(),b.x())-best || p.x()>Math.max(a.x(),b.x())+best
                        ||p.y()<Math.min(a.y(),b.y())-best || p.y()>Math.max(a.y(),b.y())+best) continue;
                best=Math.min(best,PointMath.calculateDistance(p,PointMath.findClosestPointOnSegment(p,a,b)));
            }
        }
        return best;
    }

    /** Measures visible Oklab contrast across a local seam normal. Transparent hidden RGB has no influence.
     * @param p probe center in normalized geometry
     * @param tangent unit forward seam direction
     * @return square root of the existing squared Oklab distance, weighted by jointly visible opacity
     * @see <a href="../../../../README.md#seamguidecalculatecrossseamcontrast">Developer tutorial: source contrast</a>
     */
    double calculateCrossSeamContrast(Point p,Point tangent) {
        Point normal=new Point(-tangent.y(),tangent.x());
        double scale=Math.max(guideScale*PROBE_SCALE,contours.calculateProbeRadius(PIXEL_RADIUS));
        return ContourAnalysis.calculateContrast(contours.sample(offsetPoint(p, normal, -scale)), contours.sample(
                offsetPoint(p, normal, scale)));
    }

    /** Maps local visible contrast to the unit edge-support scale used by the historical fitting heuristics.
     * @param p probe center
     * @param tangent unit seam direction
     * @return bounded support in [0,1]
     * @see <a href="../../../../README.md#seamguidecalculateedgesupport">Developer tutorial: SeamGuide.calculateEdgeSupport</a>
     */
    double calculateEdgeSupport(Point p, Point tangent) {
        return Math.clamp(calculateCrossSeamContrast(p, tangent)/CONTRAST_SCALE, 0, 1);
    }

}
