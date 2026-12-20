package mosaic.generation;

import java.util.Arrays;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import mosaic.image.ColorMomentAccumulator;
import mosaic.model.DesignDomain;

/** Transient four-connected lattice agglomeration; no region graph escapes generation. */
final class RegionAgglomeration {
    /** Exterior label and end-of-cell-list marker. Cell labels are nonnegative. */
    private static final int NONE = -1;
    /** Seed lattice dimensions. */
    private final int width, height;
    /** Physical length in normalized design units of one horizontal and vertical cell edge. */
    private final double horizontalLength, verticalLength;
    /** Mean target area measured in lattice cells. */
    private final double targetMeanCellCount;
    /** Relative importance of the increase in squared normalized piece area; empirically selected, see ADAPTIVE_GENERATION_02.md. */
    private static final double ALLOCATION_WEIGHT=0.25;
    /** Contrast-normalized squared loss of one average source piece. */
    private final double lossScale;
    /** Relative importance of seam contrast; empirically selected and documented in ADAPTIVE_GENERATION_02.md. */
    private static final double SEAM_WEIGHT=0.5;
    /** Relative importance of a narrow contact, not a penalty for elongation itself; unit weight retained after sensitivity tests. */
    private static final double NECK_WEIGHT=1;
    /** Current owner label of every cell, and singly linked membership lists. */
    private final int[] labels, nextMemberCell;
    /** Region records indexed by original seed identity; retired records are nulled. */
    private final Region[] regions;
    /** Current adjacent merge candidates and lazily discarded older versions. */
    private final PriorityQueue<Candidate> candidates = new PriorityQueue<>(Comparator
            .comparingDouble(Candidate::score).thenComparingInt(Candidate::combinedSize)
            .thenComparingInt(Candidate::first).thenComparingInt(Candidate::second));
    /** Original grown-region labels, retained only for the combined refinement workflow. */
    private final int[] seedLabels;
    /** Count of active connected regions. */
    private int activeRegionCount;

    /** Active region state; its identity is the original seed index, not a published piece ID. */
    private static final class Region {
        /** Original-source moments for all member cells. */
        private final ColorMomentAccumulator moments;
        /** Exact counts of shared lattice edges per neighbor. */
        private final Map<Integer, Seam> neighbors = new HashMap<>();
        /** Membership list endpoints, cell count, and mutation version for stale candidates. */
        private int head, tail, size, version;

        /** Root of the transient binary merge lineage, or null when not requested. */
        private Lineage history;

        /** Starts a membership list at the first cell encountered in row-major order.
         * The owning seed indexes the region array and can differ from this first member.
         * @param firstMemberCell row-major index of the first member
         * @param moments original-source cell statistics
         */
        private Region(int firstMemberCell, ColorMomentAccumulator moments) {
            head = tail = firstMemberCell; size=1;
            this.moments = moments;
        }
    }

    /** A leaf is an original grown region; an internal node records its two pre-merge children.
     * @param id survivor seed identity
     * @param size cell count
     * @param strength mean normalized contour strength of the removed seam
     * @param loss added original-source reconstruction loss
     * @param left surviving child, null for a leaf
     * @param right retired child, null for a leaf
     */
    private record Lineage(int id,int size,double strength,double loss,Lineage left,Lineage right) {}

    /** Shared-edge counts avoid floating-point accumulation of seam lengths.
     * @param horizontal count of horizontal unit lattice edges
     * @param vertical count of vertical unit lattice edges
     * @param contrastLength normalized contrast integrated along the shared seam
     */
    private record Seam(int horizontal, int vertical, double contrastLength) {
        /** Combines disjoint shared seams after merging two regions.
         * @param other additional seam counts
         * @return summed edge counts
         */
        private Seam add(Seam other) {
            return new Seam(Math.addExact(horizontal, other.horizontal), Math.addExact(vertical, other.vertical), contrastLength+other.contrastLength);
        }
    }

    /** Immutable queue entry with stable sorted IDs and versions.
     * @param first smaller seed identity
     * @param second larger seed identity
     * @param firstVersion first region version at scoring
     * @param secondVersion second region version at scoring
     * @param score dimensionless combined merge cost
     * @param combinedSize total member-cell count, a deterministic balance tie-break
     */
    private record Candidate(int first, int second, int firstVersion, int secondVersion, double score, int combinedSize) {}

    /** Constructs the grown region graph and accumulates shared-edge lengths and contrast.
     * @param domain original reference domain
     * @param lattice seed dimensions
     * @param growth original-source summaries and detail-weighted growth
     * @param target desired final region count
     * @param retainHistory whether a following refinement may recover a removed cut
     * @throws ArithmeticException if the lattice cannot be indexed by an integer array
     * @see <a href="../../../../README.md#regionagglomeration-constructor">Developer tutorial: initial graph</a>
     */
    RegionAgglomeration(DesignDomain domain, DesignDomain lattice, AdaptiveRegionGrowth growth,int target,boolean retainHistory) {
        width=lattice.width();height=lattice.height();int cells=Math.multiplyExact(width,height);
        horizontalLength=domain.geometryWidth()/width;verticalLength=domain.geometryHeight()/height;
        targetMeanCellCount=cells/(double)target;
        lossScale = domain.width()*(double) domain.height()/target*growth.calculateSquaredContrastScale();
        labels = growth.growRegions(target);
        seedLabels = retainHistory?labels.clone():null;
        nextMemberCell = new int[cells];
        regions = new Region[cells];
        Arrays.fill(nextMemberCell, NONE);
        for(int cell=0;cell<cells;cell++) {
            int label = labels[cell];
            Region region = regions[label];
            if(region==null) {
                var moments = new ColorMomentAccumulator();
                moments.add(growth.getCellMoments(cell));
                regions[label] = new Region(cell, moments);
                activeRegionCount++;
            } else {
                nextMemberCell[region.tail] = cell;
                region.tail = cell;
                region.size++;
                region.moments.add(growth.getCellMoments(cell));
            }
        }
        if (retainHistory)
            for (int id = 0; id < regions.length; id++)
                if (regions[id] != null) regions[id].history = new Lineage(id, regions[id].size, 0, 0, null, null);
        for(int cell=0;cell<cells;cell++) {
            if (cell%width+1<width && labels[cell]!=labels[cell+1])
                addSeam(labels[cell], labels[cell+1], new Seam(0, 1,
                        verticalLength*growth.calculateNormalizedContrast(cell, cell+1)));
            if (cell/width+1<height && labels[cell]!=labels[cell+width])
                addSeam(labels[cell], labels[cell+width], new Seam(1, 0,
                        horizontalLength*growth.calculateNormalizedContrast(cell, cell+width)));
        }
        for (int id = 0;id<regions.length;id++)
            if (regions[id]!=null)
                for (var entry:regions[id].neighbors.entrySet())
                    if (id<entry.getKey()) connectRegions(id, entry.getKey(), entry.getValue());
    }

    /** Accumulates one shared contact in both adjacency directions before scoring the initial graph.
     * @param first one region
     * @param second other region
     * @param seam contribution of one cell edge
     */
    private void addSeam(int first,int second,Seam seam) {
        regions[first].neighbors.merge(second,seam,Seam::add);regions[second].neighbors.merge(first,seam,Seam::add);
    }

    /** Creates a symmetric neighbor entry and schedules its current merge score.
     * @param first one active region identity
     * @param second distinct active region identity
     * @param seam exact shared-edge counts
     * @see <a href="../../../../README.md#regionagglomerationconnectregions">Developer tutorial: merge objective</a>
     */
    private void connectRegions(int first, int second, Seam seam) {
        int firstRegionId = Math.min(first, second), secondRegionId = Math.max(first, second);
        Region firstRegion = regions[firstRegionId], secondRegion = regions[secondRegionId];
        firstRegion.neighbors.put(secondRegionId, seam); secondRegion.neighbors.put(firstRegionId, seam);
        double score=calculateMergeCost(firstRegion,secondRegion,seam);
        candidates.add(new Candidate(firstRegionId, secondRegionId, firstRegion.version, secondRegion.version,
                score, firstRegion.size + secondRegion.size));
    }

    /** Measures the local dimensionless merge objective.
     * @param firstRegion first region
     * @param secondRegion second region
     * @param seam contact between them
     * @return added normalized reconstruction, contour, neck and allocation costs
     * @see <a href="../../../../README.md#regionagglomerationcalculatemergecost">Developer tutorial: normalized merge objective</a>
     */
    private double calculateMergeCost(Region firstRegion,Region secondRegion,Seam seam) {
        double length = seam.horizontal * horizontalLength + seam.vertical * verticalLength;
        // The between-population scatter is exactly the extra unrestricted loss in real arithmetic.
        // Least-increase agglomeration precedent: Ward (1963), doi:10.1080/01621459.1963.10500845.
        // Normalized loss, mean contour contrast and narrow-contact cost are our chosen criterion.
        // A seam shorter than the characteristic width of the smaller region can join two lobes through a neck.
        // No penalty is applied solely for the aspect ratio or perimeter of a piece.
        double smallerWidth = Math.sqrt(Math.min(firstRegion.size,
                secondRegion.size)*horizontalLength*verticalLength);
        double neck=Math.max(0,1-length/smallerWidth);
        double score=firstRegion.moments.calculateSplitGain(secondRegion.moments)/lossScale
                +SEAM_WEIGHT*seam.contrastLength/length+NECK_WEIGHT*neck*neck
                +ALLOCATION_WEIGHT*2*(firstRegion.size/targetMeanCellCount)*(secondRegion.size/targetMeanCellCount);
        return score;
    }

    /** Processes candidates in objective order until reaching the target or exhausting legal seams.
     * Invalid contacts are skipped, not converted into self-touching cutting rings.
     * @param target positive piece count
     * @throws IllegalArgumentException if no legal region union remains above the target
     * @see <a href="../../../../README.md#regionagglomerationmergeuntil">Developer tutorial: queue processing</a>
     */
    void mergeUntil(int target) {
        while (activeRegionCount > target && !candidates.isEmpty()) {
            Candidate candidate = candidates.remove();
            Region first = regions[candidate.first], second = regions[candidate.second];
            if (first == null || second == null || first.version != candidate.firstVersion || second.version != candidate.secondVersion) continue;
            int keep = first.size >= second.size ? candidate.first : candidate.second;
            int remove = keep == candidate.first ? candidate.second : candidate.first;
            if (!wouldCreateContact(keep, remove)) mergeRegions(keep, remove);
        }
        // Each merge removes exactly one region; when the initial lattice has enough cells,
        // failure to reach the target is an explicit topology failure, not a silent overshoot.
        if (activeRegionCount > target) throw new IllegalArgumentException(
                "No further simple region unions: " + activeRegionCount + " pieces remain for target " + target);
    }

    /** Checks corners of the smaller member list for a diagonal-only contact in the proposed union.
     * Other corners cannot change from valid to invalid because they do not touch the removed region.
     * @param keep surviving identity
     * @param remove smaller or equally sized region identity
     * @return true if the union would have a self-touching ring or touching hole
     * @see <a href="../../../../README.md#regionagglomerationwouldcreatecontact">Developer tutorial: topology guard</a>
     */
    private boolean wouldCreateContact(int keep, int remove) {
        for (int cell = regions[remove].head; cell != NONE; cell = nextMemberCell[cell]) {
            int x = cell % width, y = cell / width;
            for (int dy = 0; dy <= 1; dy++) for (int dx = 0; dx <= 1; dx++) {
                int cornerX = x + dx, cornerY = y + dy;
                boolean nw = belongs(cornerX - 1, cornerY - 1, keep, remove);
                boolean ne = belongs(cornerX, cornerY - 1, keep, remove);
                boolean sw = belongs(cornerX - 1, cornerY, keep, remove);
                boolean se = belongs(cornerX, cornerY, keep, remove);
                if (nw == se && ne == sw && nw != ne) return true;
            }
        }
        return false;
    }

    /** Determines proposed union occupancy without altering the lattice.
     * @param x cell column
     * @param y cell row
     * @param keep first region
     * @param remove second region
     * @return whether the in-domain cell belongs to either region
     */
    private boolean belongs(int x, int y, int keep, int remove) {
        if (x < 0 || x >= width || y < 0 || y >= height) return false;
        int label = labels[y * width + x];
        return label == keep || label == remove;
    }

    /** Relabels only the smaller region, combines moments and replaces affected adjacency entries.
     * @param keep surviving active identity
     * @param remove retired active identity
     * @see <a href="../../../../README.md#regionagglomerationmergeregions">Developer tutorial: region union</a>
     */
    private void mergeRegions(int keep, int remove) {
        Region survivingRegion = regions[keep], retiredRegion = regions[remove];
        if(seedLabels!=null) {
            Seam seam=survivingRegion.neighbors.get(remove);
            double length=seam.horizontal*horizontalLength+seam.vertical*verticalLength;
            survivingRegion.history = new Lineage(keep, survivingRegion.size+retiredRegion.size,
                    seam.contrastLength/length, survivingRegion.moments.calculateSplitGain(retiredRegion.moments),
                    survivingRegion.history, retiredRegion.history);
        }
        for (int cell = retiredRegion.head; cell != NONE; cell = nextMemberCell[cell]) labels[cell] = keep;
        nextMemberCell[survivingRegion.tail] = retiredRegion.head;
        survivingRegion.tail = retiredRegion.tail;
        survivingRegion.size += retiredRegion.size;
        survivingRegion.moments.add(retiredRegion.moments); survivingRegion.version++;
        survivingRegion.neighbors.remove(remove);
        for (var entry : retiredRegion.neighbors.entrySet()) {
            int neighbor = entry.getKey();
            if (neighbor == keep) continue;
            regions[neighbor].neighbors.remove(remove);
            survivingRegion.neighbors.merge(neighbor, entry.getValue(), Seam::add);
        }
        regions[remove] = null; activeRegionCount--;
        // All previous entries involving the survivor are stale because its mean and perimeter changed.
        for (var entry : survivingRegion.neighbors.entrySet())
            connectRegions(keep, entry.getKey(), entry.getValue());
    }

    /** Recovers a previously removed cut in exchange for a weaker seam of a small region.
     * The two edits are disjoint and preserve count. Each child of the recovered cut must be larger
     * than the removed grain. Recovered contour evidence must be stronger and source reconstruction
     * loss must not increase. This
     * proposes labels only; the caller validates the entire vector partition before publication.
     * @return new candidate labels, or the original labels if no worthwhile exchange is available
     * @see <a href="../../../../README.md#regionagglomerationrecoverusefulcut">Developer tutorial: transient cut recovery</a>
     */
    int[] recoverUsefulCut() {
        if(seedLabels==null)return labels;
        double best=0,bestGain=0;int join=NONE,retire=NONE,split=NONE;
        int[] active=java.util.stream.IntStream.range(0,regions.length).filter(id->regions[id]!=null).toArray();
        for(int small:active) {
            Region grain=regions[small];
            if(grain==null||grain.size>=targetMeanCellCount)continue;
            // Sorted traversal makes exact score ties independent of HashMap iteration order.
            for(int neighbor:new java.util.TreeSet<>(grain.neighbors.keySet())) {
                Region other=regions[neighbor];
                if(other.size<grain.size||other.size==grain.size&&neighbor<small)continue;
                if(wouldCreateContact(neighbor,small))continue;
                Seam seam=grain.neighbors.get(neighbor);
                double joinStrength=seam.contrastLength/(seam.horizontal*horizontalLength+seam.vertical*verticalLength);
                double joinLoss=grain.moments.calculateSplitGain(other.moments);
                for(int id:active) {
                    if(id==small||id==neighbor||regions[id]==null)continue;
                    Lineage root=regions[id].history;
                    if(root.right==null||Math.min(root.left.size,root.right.size)<=grain.size)continue;
                    double benefit=root.strength-joinStrength, gain=root.loss-joinLoss;
                    if(benefit>0&&gain>=0&&(benefit>best||benefit==best&&gain>bestGain)) {
                        best=benefit;bestGain=gain;join=neighbor;retire=small;split=id;
                    }
                }
            }
        }
        if(split==NONE)return labels;
        // Recreate the retired child's seed membership from its tree, without retaining cell arrays per merge.
        Lineage child=regions[split].history.right;
        boolean[] restore=new boolean[regions.length];ArrayDeque<Lineage> pending=new ArrayDeque<>();pending.push(child);
        while(!pending.isEmpty()) {
            Lineage node=pending.pop();
            if(node.right==null)restore[node.id]=true;
            else {pending.push(node.left);pending.push(node.right);}
        }
        int[] result=labels.clone();
        for(int cell=0;cell<result.length;cell++) {
            if(labels[cell]==retire)result[cell]=join;
            else if(labels[cell]==split&&restore[seedLabels[cell]])result[cell]=child.id;
        }
        return result;
    }

    /** Exposes the finished transient labels to the vector builder within the generation operation.
     * @return row-major label array owned by this construction process
     */
    int[] labels() { return labels; }
}
