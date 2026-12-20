package mosaic.geometry;

import java.awt.geom.Area;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import mosaic.image.*;
import mosaic.model.*;

/** Optional piece-count cleanup and recovery using the existing validated split and merge operations. */
final class PieceCleanup {
    /** Historical grain-area limit, relative to requested mean area. */
    private static final double GRAIN_FRACTION=.31;
    /** Historical cross-color and compact-grain area caps. */
    private static final double CROSS_COLOR_GRAIN_FRACTION=.16, COMPACT_GRAIN_FRACTION=.19;
    /** Historical normalized compactness 1.65 times square perimeter-squared/area (16). */
    private static final double COMPACT_GRAIN_LIMIT=1.65*16;
    /** Dimensionless perimeter-squared / area limit for especially elongated pieces. */
    private static final double SLIVER_COMPACTNESS=64;
    /** Oklab adaptation: near-identical colors versus materially visible color differences, not physical catalog equivalence. */
    private static final double NEAR_COLOR_CONTRAST=.02, DETAIL_CONTRAST=.10;
    /** Empirical absolute opacity-difference gate, distinct from the Oklab distance threshold. */
    private static final double MAX_OPACITY_DIFFERENCE=.10;
    /** Edge support above which a source-aligned shared cut is protected. */
    private static final double STRONG_EDGE_SUPPORT=.40;
    /** Minimum split-child area relative to requested average, preventing immediate sliver recreation. */
    private static final double MIN_CHILD_FRACTION=.25;
    /** Historical recovery requires sustained source contrast and limits squared perimeter / area to 7.5*16. */
    private static final double MIN_RECOVERY_SUPPORT=.17, MAX_RECOVERED_COMPACTNESS=7.5*16;
    /** Historical rank blend between mean boundary support and coherent support run. */
    private static final double RECOVERY_MEAN_WEIGHT=.55;
    /** Historical minimum number of consecutive supported probes. */
    private static final int MIN_RECOVERY_RUN=2;
    /** Short loops receive extra midpoint candidates, permitting crosswise rather than only diagonal cuts. */
    private static final int MIN_RECOVERY_VERTICES=6;
    /** Number of approximately evenly spaced existing outer vertices to test for recovery. */
    private static final int RECOVERY_SITES=8;
    /** Existing empirical perimeter probe density relative to the square root of piece area. */
    private static final double PERIMETER_PROBE_DIVISOR = 16;
    /** Existing empirical coarser trace spacing used only to rank seams for recovery. */
    private static final double RECOVERY_TRACE_SPACING_FACTOR = 10;
    /** Piece shape and moments for cleanup scoring.
     * @param id piece identity
     * @param area geometric area
     * @param perimeter estimated perimeter including holes
     * @param moments original-source color statistics
     */
    private record Grain(int id,double area,double perimeter,ColorMomentAccumulator moments) {}
    /** Minimum contact relative to grain scale and maximum grain/neighbor ratio, adapted from historical cleanup. */
    private static final double CONTACT_FRACTION=.85, NEIGHBOR_RATIO=.48;
    /** Candidate local cut ranked by stable between-child scatter.
     * @param candidate locally planned split
     * @param gain support-weighted estimated reconstruction improvement
     */
    private record Cut(PieceSplitter.SplitCandidate candidate,double gain) {}
    /** Ranked merge neighbor.
     * @param id neighbor piece identity
     * @param score added scatter per removed seam length
     */
    private record Neighbor(int id,double score) {}
    /** Utility class. */
    private PieceCleanup() {}

    /** Removes weak grains above the count goal; at the goal a removal requires a useful replacement.
     * @param image source
     * @param source original mapping
     * @param geometry initial partition
     * @param target desired count
     * @param protectedIds pieces ineligible for removal or splitting
     * @param acceptEdit policy evaluating the complete proposed edit
     * @return valid geometry; may differ from target if no acceptable edit exists
     * @see <a href="../../../../README.md#piececleanuprefinecount">Developer tutorial: cleanup and recovery</a>
     */
    static PieceGeometry refineCount(BufferedImage image,SourceTransformation source,PieceGeometry geometry,int target,Set<Integer> protectedIds,
                                    BiPredicate<PieceGeometry, PieceGeometry> acceptEdit) {
        return refineCount(image, source, geometry, target, protectedIds, acceptEdit, Integer.MAX_VALUE);
    }

    /** Runs the same count cleanup with an optional cap on eligible merge origins, neighbors and
     * recovery regions. The video caller requests a fixed count and returns after one exchange.
     * At the target count, an unsuccessful recovery after the first valid merge terminates the search;
     * other potential exchanges may remain untested.
     * @param image original source
     * @param source original-source mapping
     * @param geometry validated starting partition
     * @param target desired count
     * @param protectedIds ineligible piece identities
     * @param acceptEdit total-edit acceptance policy
     * @param candidateLimit maximum eligible origins, neighbors per origin and recovery regions per search
     * @return validated result, unchanged if no acceptable candidate is found
     * @see <a href="../../../../README.md#piececleanuprefinecount">Developer tutorial: shared cleanup and bounded recovery</a>
     */
    static PieceGeometry refineCount(BufferedImage image, SourceTransformation source, PieceGeometry geometry, int target,
            Set<Integer> protectedIds, BiPredicate<PieceGeometry, PieceGeometry> acceptEdit, int candidateLimit) {
        if (candidateLimit < 1) throw new IllegalArgumentException("Positive cleanup candidate limit required");
        double average=geometry.domain().geometryWidth()*geometry.domain().geometryHeight()/target;
        var grains=measureGrains(image,source,geometry);
        double guideScale=SeamGuide.calculateGuideScale(average);
        var guide=new SeamGuide(image,source,geometry,guideScale);
        List<Integer> order=grains.values().stream().sorted(Comparator.comparingDouble(Grain::area).thenComparingInt(Grain::id)).map(Grain::id).toList();
        // Visit starting grains once. A newly merged piece does not immediately become another cleanup target.
        int originsExamined = 0;
        for(int id:order) {
            if(geometry.pieceCount()<target)break; // Below the goal, skip removals and attempt recovery.
            if(!geometry.pieces().containsKey(id)||protectedIds.contains(id)) continue;
            Grain grain=grains.get(id);
            boolean small=grain.area()<GRAIN_FRACTION*average;
            boolean sliver=grain.perimeter()*grain.perimeter()/grain.area()>SLIVER_COMPACTNESS;
            boolean countExcess=geometry.pieceCount()>target;
            // At the target, protect large or relatively compact grains; count excess bypasses this gate.
            if(!countExcess && (!small || grain.area()>COMPACT_GRAIN_FRACTION*average
                    && grain.perimeter()*grain.perimeter()/grain.area()<COMPACT_GRAIN_LIMIT)) continue;
            if (originsExamined++ >= candidateLimit) break;
            var adjacency=new GeometryAdjacency(geometry);
            List<Neighbor> choices=new ArrayList<>();
            for(int neighbor:adjacency.getNeighborPieceIds(id)) {
                if(protectedIds.contains(neighbor)) continue;
                Grain other=grains.get(neighbor);
                double contrast=grain.moments().mean().squaredDistance(other.moments().mean());
                boolean bothVisible = grain.moments().visibleArea()>0 && other.moments().visibleArea()>0;
                if(bothVisible && contrast>DETAIL_CONTRAST*DETAIL_CONTRAST) continue;
                if(!countExcess && bothVisible && contrast>NEAR_COLOR_CONTRAST*NEAR_COLOR_CONTRAST
                        && grain.area()>CROSS_COLOR_GRAIN_FRACTION*average) continue;
                // Rank admissible cleanup neighbors by loss per removed seam length.
                double opacity=grain.moments().visibleArea()/grain.moments().coverage();
                double otherOpacity=other.moments().visibleArea()/other.moments().coverage();
                if(Math.abs(opacity-otherOpacity)>MAX_OPACITY_DIFFERENCE) continue;
                double seamLength=0, support=0;
                for(var loop:geometry.pieces().get(id).loops()) for(var ref:loop)
                    if(adjacency.getIncidentPieceIds(ref.boundaryId()).contains(neighbor)) {
                        var trace = BoundaryCurveFitter.resampleTrace(BoundaryCurveFitter.traceBoundary(geometry,
                                geometry.boundaries().get(ref.boundaryId()), guideScale), guideScale);
                        for(int i=1;i<trace.size();i++) {
                            Point a=trace.get(i-1), b=trace.get(i);
                            double length=PointMath.calculateDistance(a,b); seamLength+=length;
                            support+=length*guide.calculateEdgeSupport(PointMath.interpolatePoint(a, b, .5),
                                    BoundaryCurveFitter.calculateUnitDirection(a, b));
                        }
                    }
                if(seamLength>0 && support/seamLength>STRONG_EDGE_SUPPORT) continue;
                if(!countExcess && (grain.area()>other.area()*NEIGHBOR_RATIO || seamLength<CONTACT_FRACTION*Math.sqrt(grain.area()))) continue;
                double unionPerimeter=grain.perimeter()+other.perimeter()-2*seamLength;
                double unionCompactness=unionPerimeter*unionPerimeter/(grain.area()+other.area());
                if(sliver && unionCompactness>=grain.perimeter()*grain.perimeter()/grain.area()) continue;
                if(seamLength>0) choices.add(new Neighbor(neighbor,grain.moments().calculateSplitGain(other.moments())/seamLength));
            }
            choices.sort(Comparator.comparingDouble(Neighbor::score).thenComparingInt(Neighbor::id));
            for(Neighbor choice:choices.stream().limit(candidateLimit).toList()) {
                try {
                    PieceGeometry merged=PieceMerger.mergePieces(geometry,id,choice.id());
                    if(geometry.pieceCount()<=target) {
                        // At the requested count, a removal and a useful replacement are one transaction.
                        PieceGeometry before = geometry;
                        PieceGeometry recovered=recoverCut(image,source,merged,average,protectedIds,
                                candidate -> acceptEdit.test(before, candidate), candidateLimit);
                        if(recovered==merged) return geometry;
                        return recovered; // Do not repeatedly churn a valid fixed-count partition.
                    }
                    if (!acceptEdit.test(geometry, merged)) continue;
                    geometry=merged;
                    grains.remove(id); grains.remove(choice.id());
                    int newId=geometry.highestPieceId(); grains.put(newId,measureGrain(image,source,geometry,newId));
                    break;
                } catch(IllegalArgumentException rejected) { /* Try another compatible neighbor. */ }
            }
        }
        while(geometry.pieceCount()<target) {
            PieceGeometry before = geometry;
            PieceGeometry recovered=recoverCut(image,source,geometry,average,protectedIds,
                    candidate -> acceptEdit.test(before, candidate), candidateLimit);
            if(recovered==geometry) break;
            geometry=recovered;
        }
        return geometry;
    }

    /** Measures source moments and geometric shape for all current pieces.
     * @param image original raster
     * @param source source mapping
     * @param geometry partition
     * @return mutable ID-ordered grain measurements
     */
    private static Map<Integer,Grain> measureGrains(BufferedImage image,SourceTransformation source,PieceGeometry geometry) {
        Map<Integer,Grain> result=new TreeMap<>();
        for(int id:geometry.pieces().keySet()) result.put(id,measureGrain(image,source,geometry,id));
        return result;
    }

    /** Measures one piece, including hole perimeters.
     * @param image original raster
     * @param source mapping
     * @param geometry partition
     * @param id existing piece identity
     * @return actual area, approximate perimeter and authoritative color moments
     */
    private static Grain measureGrain(BufferedImage image,SourceTransformation source,PieceGeometry geometry,int id) {
        Piece piece=geometry.pieces().get(id);
        double area=AreaMath.calculateArea(new Area(PiecePathBuilder.createPiecePath(geometry,piece)));
        double perimeter=measurePerimeter(geometry,geometry.boundaries(),piece,Math.sqrt(area)/PERIMETER_PROBE_DIVISOR);
        return new Grain(id,area,perimeter,ImageSampling.collectPieceStatistics(image,geometry,source,id));
    }

    /** Searches straight cuts between outer junctions (including newly inserted sites) on high-error eligible pieces.
     * This recovers the historical budget-reallocation principle without retaining raster merge lineage.
     * @param image source raster
     * @param source mapping
     * @param geometry current partition
     * @param average requested average geometric piece area
     * @param protectedIds ineligible pieces
     * @param acceptEdit acceptance policy for the complete recovery transaction
     * @param candidateLimit maximum ranked recovery regions examined
     * @return highest estimated positive-gain validated candidate for the first splittable high-error piece, or original
     * @see <a href="../../../../README.md#piececleanuprecovercut">Developer tutorial: useful cut recovery</a>
     */
    private static PieceGeometry recoverCut(BufferedImage image,SourceTransformation source,PieceGeometry geometry,double average,Set<Integer> protectedIds,
                                            Predicate<PieceGeometry> acceptEdit, int candidateLimit) {
        double guideScale=SeamGuide.calculateGuideScale(average);
        var guide=new SeamGuide(image,source,geometry,guideScale);
        var order=measureGrains(image,source,geometry).values().stream().filter(g->!protectedIds.contains(g.id())&&g.area()>=2*MIN_CHILD_FRACTION*average)
                .sorted(Comparator.<Grain>comparingDouble(g->g.moments().colorError()).reversed().thenComparingInt(
                        Grain::id))
                .limit(candidateLimit).toList();
        for(Grain grain:order) {
            if(grain.moments().colorError()==0) break;
            PieceGeometry candidateBase=prepareRecoverySites(geometry,grain.id());
            var loop=candidateBase.pieces().get(grain.id()).outerLoop();
            List<Integer> sites=new ArrayList<>();
            int count=Math.min(RECOVERY_SITES,loop.size());
            for(int i=0;i<count;i++) {var ref=loop.get(i*loop.size()/count); sites.add(candidateBase.boundaries().get(ref.boundaryId()).directedStartVertexId(ref.reversed()));}
            List<Cut> cuts=new ArrayList<>();
            Area originalArea=new Area(PiecePathBuilder.createPiecePath(candidateBase,candidateBase.pieces().get(grain.id())));
            for(int i=0;i<sites.size();i++) for(int j=i+1;j<sites.size();j++) {
                try {
                    var candidate=PieceSplitter.planSplit(candidateBase,grain.id(),sites.get(i),sites.get(j),List.of(new CurveSegment.Line()),List.of());
                    var a=PiecePathBuilder.createPiecePath(candidateBase.vertices(),candidate.boundaries(),candidate.first());
                    var b=PiecePathBuilder.createPiecePath(candidateBase.vertices(),candidate.boundaries(),candidate.second());
                    Area aa=new Area(a),bb=new Area(b);
                    double areaA=AreaMath.calculateArea(aa),areaB=AreaMath.calculateArea(bb);
                    if(Math.min(areaA,areaB)<MIN_CHILD_FRACTION*average) continue;
                    double perimeterA=measurePerimeter(candidateBase,candidate.boundaries(),candidate.first(),guideScale);
                    double perimeterB=measurePerimeter(candidateBase,candidate.boundaries(),candidate.second(),guideScale);
                    // Cap child compactness using the sliver threshold, parent shape and recovery ceiling.
                    double parentCompactness=grain.perimeter()*grain.perimeter()/grain.area();
                    double limit=Math.min(MAX_RECOVERED_COMPACTNESS,Math.max(SLIVER_COMPACTNESS,parentCompactness));
                    if(perimeterA*perimeterA/areaA>limit || perimeterB*perimeterB/areaB>limit) continue;
                    Point start=candidateBase.vertices().get(sites.get(i)).point(),end=candidateBase.vertices().get(sites.get(j)).point();
                    double support=scoreCutSupport(guide,start,end,guideScale);
                    if(support==0) continue;
                    if(!AreaMath.containsArea(originalArea,aa)||!AreaMath.containsArea(originalArea,bb)) continue;
                    Area intersection=new Area(aa); intersection.intersect(bb);
                    if(AreaMath.calculateArea(intersection)>GeometryValidation.PARTITION_AREA_TOLERANCE) continue;
                    a.transform(CoordinateConversion.createSourceTransform(source)); b.transform(CoordinateConversion.createSourceTransform(source));
                    var first=ImageSampling.collectColorStatistics(image,a); var second=ImageSampling.collectColorStatistics(image,b);
                    double gain=first.calculateSplitGain(second);
                    if(gain>0) cuts.add(new Cut(candidate,gain*support));
                } catch(IllegalArgumentException rejected) { /* Invalid local cut or hole assignment. */ }
            }
            // Only the ranked promising cuts incur global topology validation; local scoring is not a validity claim.
            cuts.sort(Comparator.comparingDouble(Cut::gain).reversed());
            for(Cut cut:cuts) {
                try {
                    PieceGeometry published = cut.candidate().createValidatedPartition(candidateBase, grain.id());
                    if (acceptEdit.test(published)) return published;
                }
                catch(IllegalArgumentException rejected) { /* Try the next ranked candidate. */ }
            }
        }
        return geometry;
    }
    /** Measures a candidate's perimeter using the same curve trace as existing geometry.
     * @param geometry endpoint records
     * @param boundaries current or candidate seam map
     * @param piece piece to measure
     * @param step curve trace spacing
     * @return approximate perimeter, including holes
     */
    private static double measurePerimeter(PieceGeometry geometry,Map<Integer,Boundary> boundaries,Piece piece,double step) {
        double perimeter=0;
        for (var loop:piece.loops())
            for (var ref:loop)
                perimeter+=BoundaryCurveFitter.calculatePolylineLength(BoundaryCurveFitter.traceBoundary(geometry,
                        boundaries.get(ref.boundaryId()), step));
        return perimeter;
    }

    /** Scores a prospective cut using the historical sustained-contour principle, adapted to Oklab.
     * @param guide original-source contrast probes
     * @param start cut start
     * @param end cut end
     * @param guideScale characteristic geometric sample spacing
     * @return zero for insufficient evidence, otherwise weighted mean and longest coherent support run
     * @see <a href="../../../../README.md#piececleanupscorecutsupport">Developer tutorial: contour-supported recovery</a>
     */
    private static double scoreCutSupport(SeamGuide guide,Point start,Point end,double guideScale) {
        Point direction=BoundaryCurveFitter.calculateUnitDirection(start,end);
        int count=Math.max(MIN_RECOVERY_RUN,(int)Math.ceil(PointMath.calculateDistance(start,end)/guideScale));
        double sum=0; int run=0,best=0;
        for(int i=0;i<count;i++) {
            Point p=PointMath.interpolatePoint(start,end,(i+.5)/count);
            double support=guide.calculateEdgeSupport(p,direction); sum+=support;
            run=support>=MIN_RECOVERY_SUPPORT?run+1:0; best=Math.max(best,run);
        }
        double mean=sum/count;
        if(mean<MIN_RECOVERY_SUPPORT || best<MIN_RECOVERY_RUN) return 0;
        return RECOVERY_MEAN_WEIGHT*mean+(1-RECOVERY_MEAN_WEIGHT)*best/count;
    }

    /** Adds existing-join or straight-edge midpoint sites to permit non-edge and crosswise cuts on short loops.
     * This candidate geometry is discarded if no useful split succeeds.
     * @param geometry current partition
     * @param pieceId eligible piece identity
     * @return validated geometry with optional additional junctions
     * @see <a href="../../../../README.md#piececleanuppreparerecoverysites">Developer tutorial: recovery sites</a>
     */
    private static PieceGeometry prepareRecoverySites(PieceGeometry geometry,int pieceId) {
        while(geometry.pieces().get(pieceId).outerLoop().size()<MIN_RECOVERY_VERTICES) {
            PieceGeometry before=geometry;
            List<Boundary> seams=new ArrayList<>();
            for(var ref:geometry.pieces().get(pieceId).outerLoop()) seams.add(geometry.boundaries().get(ref.boundaryId()));
            PieceGeometry snapshot=geometry;
            seams.sort(Comparator.<Boundary>comparingDouble(b->BoundaryCurveFitter.calculatePolylineLength(
                    BoundaryCurveFitter.traceBoundary(snapshot,b,
                    GeometryValidation.CURVE_FLATNESS*RECOVERY_TRACE_SPACING_FACTOR))).reversed().thenComparingInt(
                    Boundary::id));
            for(Boundary seam:seams) {
                try {geometry=BoundaryRefiner.insertJunction(geometry,seam.id()); break;}
                catch(IllegalArgumentException rejected) { /* No safe insertion at this seam. */ }
            }
            if(geometry==before) break;
        }
        return geometry;
    }
}
