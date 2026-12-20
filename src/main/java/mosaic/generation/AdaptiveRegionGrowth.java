package mosaic.generation;

import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;
import mosaic.image.ColorMomentAccumulator;
import mosaic.image.ContourAnalysis;
import mosaic.image.RectangularRegionStatistics;
import mosaic.model.DesignDomain;
import mosaic.model.RepresentativeColor;

/** Transient detail-weighted subdivision and contour-aware connected growth, adapted from historical AdaptiveRegionSegmenter. */
final class AdaptiveRegionGrowth {
    /** Initial oversampling: approximately three candidate regions for every final piece. Historical precedent 2.65. */
    private static final int SEEDS_PER_PIECE=3;
    /** Minimum seed neighborhood for meaningful spatial growth: four-by-four analysis cells. */
    private static final int MIN_GROWTH_CELLS_PER_SEED=16;
    /** Detail weight relative to unit uniform density. Empirically retained unit weight; see ADAPTIVE_GENERATION_02.md. */
    private static final double DETAIL_WEIGHT=1;
    /** Relative path cost of local and site-color contrasts in RMS units. Selected from the half/unit/double comparison in ADAPTIVE_GENERATION_02.md. */
    private static final double COLOR_GUIDANCE_WEIGHT=2;
    /** Fine neighborhood radius as one quarter of the target mean piece width. */
    private static final int FINE_RADIUS_DIVISOR=4;
    /** Coarse detail radius spans twice the fine neighborhood. */
    private static final int COARSE_RADIUS_FACTOR=2;
    /** Unclaimed cell identity. */
    private static final int UNCLAIMED=-1;
    /** Analysis dimensions. */
    private final int width,height;
    /** Original-source cell summaries. */
    private final ColorMomentAccumulator[] moments;
    /** Unquantized local colors. */
    private final RepresentativeColor[] colors;
    /** Root mean square neighbor contrast, used for dimensionless scoring. */
    private final double contrastScale;
    /** Summed area of nonnegative detail density, used only for seed placement. */
    private final double[] density;
    /** Geometry of one seed allocation tile and its integrated density.
     * @param x left cell
     * @param y top cell
     * @param width horizontal cell count
     * @param height vertical cell count
     * @param weight integrated detail density
     */
    private record Tile(int x,int y,int width,int height,double weight) {}
    /** One frontier entry with accumulated path cost and stable site identity.
     * @param cell candidate cell
     * @param owner index of the seed cell that owns this frontier entry
     * @param cost accumulated path cost
     */
    private record Frontier(int cell,int owner,double cost) {}

    /** Prepares original-source summaries and a two-scale detail density.
     * @param lattice analysis domain
     * @param statistics authoritative prepared color statistics
     * @param target final requested piece count
     * @see <a href="../../../../README.md#adaptiveregiongrowth-constructor">Developer tutorial: detail preparation</a>
     */
    AdaptiveRegionGrowth(DesignDomain lattice,RectangularRegionStatistics statistics,int target) {
        width=lattice.width(); height=lattice.height();
        int cellCount=Math.multiplyExact(width,height);
        moments = new ColorMomentAccumulator[cellCount]; colors = new RepresentativeColor[cellCount];
        for(int i=0;i<cellCount;i++) {
            moments[i]=statistics.collectStatistics(new Rectangle(i%width,i/width,1,1));
            colors[i]=moments[i].calculateRepresentativeColor();
        }
        double[] maximumNeighborContrast = new double[cellCount];
        double sumSquaredNeighborContrast = 0;
        long neighborPairCount = 0;
        for(int i=0;i<cellCount;i++) {
            if (i%width+1<width) {
                double neighborContrast = calculateCellContrast(i, i+1);
                sumSquaredNeighborContrast+=neighborContrast*neighborContrast;
                neighborPairCount++;
                maximumNeighborContrast[i] = Math.max(maximumNeighborContrast[i], neighborContrast);
                maximumNeighborContrast[i+1] = Math.max(maximumNeighborContrast[i+1], neighborContrast);
            }
            if (i/width+1<height) {
                double neighborContrast = calculateCellContrast(i, i+width);
                sumSquaredNeighborContrast+=neighborContrast*neighborContrast;
                neighborPairCount++;
                maximumNeighborContrast[i] = Math.max(maximumNeighborContrast[i], neighborContrast);
                maximumNeighborContrast[i+width] = Math.max(maximumNeighborContrast[i+width], neighborContrast);
            }
        }
        contrastScale = sumSquaredNeighborContrast == 0 ? 1 : Math.sqrt(sumSquaredNeighborContrast / neighborPairCount);
        // Average contrast over two neighborhoods scaled to the intended piece width. This retains
        // broad features without allocating seeds solely to isolated one-cell variations.
        double[] contrastIntegral = createIntegralTable(maximumNeighborContrast);
        double[] weights = new double[cellCount];
        int radius = Math.max(1, (int) Math.round(Math.sqrt(cellCount/(double) target)/FINE_RADIUS_DIVISOR));
        for(int i=0;i<cellCount;i++) {
            double detail = (calculateLocalAverage(contrastIntegral, i, radius)+calculateLocalAverage(
                    contrastIntegral, i, COARSE_RADIUS_FACTOR*radius))/2/contrastScale;
            weights[i]=1+DETAIL_WEIGHT*detail*detail;
        }
        density=createIntegralTable(weights);
    }

    /** Returns the original-source summary for a lattice cell; caller must not mutate it.
     * @param cell row-major cell index
     * @return prepared summary
     * @see <a href="../../../../README.md#adaptiveregiongrowthgetcellmoments">Developer tutorial: AdaptiveRegionGrowth.getCellMoments</a>
     */
    ColorMomentAccumulator getCellMoments(int cell) {return moments[cell];}

    /** Measures contrast in units of the characteristic source contrast.
     * @param first one cell
     * @param second other cell
     * @return dimensionless jointly visible contrast
     * @see <a href="../../../../README.md#adaptiveregiongrowthcalculatenormalizedcontrast">Developer tutorial: AdaptiveRegionGrowth.calculateNormalizedContrast</a>
     */
    double calculateNormalizedContrast(int first, int second) {
        return calculateCellContrast(first, second)/contrastScale;
    }

    /** Squares the RMS contrast of horizontal and vertical neighbor pairs for reconstruction scoring.
     * The scale defaults to one when the squared contrasts sum to zero. No mean is subtracted.
     * @return positive squared scale
     * @see <a href="../../../../README.md#adaptiveregiongrowthcalculatesquaredcontrastscale">Developer tutorial: AdaptiveRegionGrowth.calculateSquaredContrastScale</a>
     */
    double calculateSquaredContrastScale() {return contrastScale*contrastScale;}

    /** Delegates the shared visible-color contrast calculation.
     * @param first first cell
     * @param second second cell
     * @return visible Oklab distance
     * @see <a href="../../../../README.md#adaptiveregiongrowthcalculatecellcontrast">Developer tutorial: AdaptiveRegionGrowth.calculateCellContrast</a>
     */
    private double calculateCellContrast(int first, int second) {
        return ContourAnalysis.calculateContrast(colors[first], colors[second]);
    }

    /** Builds a padded summed-area table of cell contrasts or seed allocation weights.
     * @param values row-major nonnegative values
     * @return padded scalar integral table
     * @see <a href="../../../../README.md#adaptiveregiongrowthcreateintegraltable">Developer tutorial: contrast and seed weight tables</a>
     */
    private double[] createIntegralTable(double[] values) {
        int stride=width+1; double[] result=new double[Math.multiplyExact(stride,height+1)];
        for(int y=1;y<=height;y++) {double row=0;for(int x=1;x<=width;x++) {
            row+=values[(y-1)*width+x-1];result[y*stride+x]=result[(y-1)*stride+x]+row;
        }}
        return result;
    }

    /** Sums contrast values or seed allocation weights over a half-open rectangle.
     * @param integral padded integral table
     * @param x left edge
     * @param y upper edge
     * @param w width
     * @param h height
     * @return sum of the selected scalar field in the rectangle
     * @see <a href="../../../../README.md#adaptiveregiongrowthsumrectangle">Developer tutorial: rectangular scalar queries</a>
     */
    private double sumRectangle(double[] integral,int x,int y,int w,int h) {
        int stride=width+1;
        return integral[(y+h)*stride+x+w]-integral[y*stride+x+w]-integral[(y+h)*stride+x]+integral[y*stride+x];
    }

    /** Measures average detail in a clipped neighborhood.
     * @param integral contrast integral table
     * @param cell center cell
     * @param radius neighborhood radius
     * @return local mean contrast
     * @see <a href="../../../../README.md#adaptiveregiongrowthcalculatelocalaverage">Developer tutorial: local contrast neighborhood</a>
     */
    private double calculateLocalAverage(double[] integral,int cell,int radius) {
        int x=cell%width,y=cell/width,l=Math.max(0,x-radius),t=Math.max(0,y-radius);
        int w=Math.min(width,x+radius+1)-l,h=Math.min(height,y+radius+1)-t;
        return sumRectangle(integral,l,t,w,h)/(w*(double)h);
    }

    /** Allocates sites by repeatedly bisecting the heaviest spatial tile near its weighted median.
     * Subdivision boundaries only allocate sites; they do not become cuts.
     * @param target desired final piece count
     * @return sorted unique seed cells
     * @see <a href="../../../../README.md#adaptiveregiongrowthplaceseeds">Developer tutorial: detail-weighted seeds</a>
     */
    private int[] placeSeeds(int target) {
        int desiredSeedCount=(int)Math.min(moments.length,(long)target*SEEDS_PER_PIECE);
        if (moments.length/(double) desiredSeedCount<MIN_GROWTH_CELLS_PER_SEED) desiredSeedCount = moments.length;
        if (desiredSeedCount==moments.length)
            return java.util.stream.IntStream.range(0, desiredSeedCount).toArray();
        PriorityQueue<Tile> tiles = new PriorityQueue<>(Comparator.comparingDouble(Tile::weight).reversed()
                .thenComparingInt(Tile::y).thenComparingInt(Tile::x));
        tiles.add(createWeightedTile(0, 0, width, height));
        int[] sites = new int[desiredSeedCount];
        int placedSeedCount = 0;
        while(tiles.size()+placedSeedCount<desiredSeedCount) {
            Tile allocationTile=tiles.remove();
            if (allocationTile.width==1&&allocationTile.height==1) {
                sites[placedSeedCount++] = allocationTile.y * width + allocationTile.x;
                continue;
            }
            boolean splitVertically = allocationTile.width >= allocationTile.height
                    && allocationTile.width > 1 || allocationTile.height == 1;
            int extent = splitVertically?allocationTile.width:allocationTile.height, bestCutOffset = 1;
            double minimumWeightError = Double.POSITIVE_INFINITY;
            for(int k=1;k<extent;k++) {
                double error = Math.abs(sumRectangle(density, allocationTile.x, allocationTile.y,
                        splitVertically?k:allocationTile.width,
                        splitVertically?allocationTile.height:k)-allocationTile.weight/2);
                if (error < minimumWeightError) {
                    minimumWeightError = error;
                    bestCutOffset = k;
                }
            }
            if (splitVertically) {
                tiles.add(createWeightedTile(allocationTile.x, allocationTile.y, bestCutOffset,
                        allocationTile.height));
                tiles.add(createWeightedTile(allocationTile.x+bestCutOffset, allocationTile.y,
                        allocationTile.width-bestCutOffset, allocationTile.height));
            } else {
                tiles.add(createWeightedTile(allocationTile.x, allocationTile.y, allocationTile.width,
                        bestCutOffset));
                tiles.add(createWeightedTile(allocationTile.x, allocationTile.y+bestCutOffset, allocationTile.width,
                        allocationTile.height-bestCutOffset));
            }
        }
        for (Tile allocationTile:tiles)
            sites[placedSeedCount++] = (allocationTile.y+allocationTile.height/2)*width+allocationTile.x
                    +allocationTile.width/2;
        Arrays.sort(sites);return sites;
    }

    /** Constructs a weighted allocation tile.
     * @param x left
     * @param y top
     * @param w width
     * @param h height
     * @return allocation tile
     * @see <a href="../../../../README.md#adaptiveregiongrowthcreateweightedtile">Developer tutorial: AdaptiveRegionGrowth.createWeightedTile</a>
     */
    private Tile createWeightedTile(int x, int y, int w, int h) {
        return new Tile(x, y, w, h, sumRectangle(density, x, y, w, h));
    }

    /** Grows competing sites across weak contours using a deterministic minimum-cost frontier.
     * Each accepted cell attaches to an already owned four-neighbor. A diagonal-only contact is rejected;
     * if all frontiers become blocked, the first uncovered cell starts a new region instead of invalid geometry.
     * @param target final desired region count
     * @return connected, non-self-touching region labels (identities are seed cell indices)
     * @see <a href="../../../../README.md#adaptiveregiongrowthgrowregions">Developer tutorial: contour-guided growth</a>
     */
    int[] growRegions(int target) {
        int[] labels=new int[moments.length];Arrays.fill(labels,UNCLAIMED);
        PriorityQueue<Frontier> pending = new PriorityQueue<>(Comparator.comparingDouble(Frontier::cost)
                .thenComparingInt(Frontier::owner).thenComparingInt(Frontier::cell));
        for(int site:placeSeeds(target)) {labels[site]=site;offerNeighbors(pending,labels,site,site,0);}
        int unclaimedCursor=0;
        while(true) {
            while(!pending.isEmpty()) {
                Frontier frontier=pending.remove();
                if (labels[frontier.cell]!=UNCLAIMED||wouldCreateDiagonalContact(labels, frontier.cell, frontier.owner))
                    continue;
                labels[frontier.cell] = frontier.owner;
                offerNeighbors(pending, labels, frontier.cell, frontier.owner, frontier.cost);
            }
            while (unclaimedCursor<labels.length&&labels[unclaimedCursor]!=UNCLAIMED) unclaimedCursor++;
            if(unclaimedCursor==labels.length)return labels;
            labels[unclaimedCursor] = unclaimedCursor;
            offerNeighbors(pending, labels, unclaimedCursor, unclaimedCursor, 0);
        }
    }

    /** Offers unclaimed four-neighbors of an accepted cell.
     * @param pending priority frontier
     * @param labels current ownership
     * @param cell accepted cell
     * @param seedCellId row-major index of the original seed cell
     * @param cost accumulated path cost
     */
    private void offerNeighbors(PriorityQueue<Frontier> pending, int[] labels, int cell, int seedCellId,
            double cost) {
        if(cell%width>0)offerNeighborCell(pending,labels,cell,cell-1,seedCellId,cost);
        if(cell%width+1<width)offerNeighborCell(pending,labels,cell,cell+1,seedCellId,cost);
        if(cell/width>0)offerNeighborCell(pending,labels,cell,cell-width,seedCellId,cost);
        if (cell/width+1<height) offerNeighborCell(pending, labels, cell, cell+width, seedCellId, cost);
    }

    /** Adds one candidate step, using local contrast and distance from the site color.
     * @param pending priority frontier
     * @param labels ownership
     * @param from already connected cell
     * @param to next cell
     * @param seedCellId row-major index of the original seed cell
     * @param cost previous accumulated cost
     * @see <a href="../../../../README.md#adaptiveregiongrowthofferneighborcell">Developer tutorial: growth path cost</a>
     */
    private void offerNeighborCell(PriorityQueue<Frontier> pending, int[] labels, int from, int to, int seedCellId,
            double cost) {
        if (labels[to]==UNCLAIMED)
            pending.add(new Frontier(to, seedCellId, cost + 1 + COLOR_GUIDANCE_WEIGHT
                    * (calculateNormalizedContrast(from, to) + calculateNormalizedContrast(seedCellId, to))));
    }

    /** Detects diagonal-only occupancy at corners changed by one cell addition.
     * @param labels existing partition
     * @param cell proposed cell
     * @param seedCellId row-major index of the original seed cell
     * @return true if the addition would create a touching ring
     * @see <a href="../../../../README.md#adaptiveregiongrowthwouldcreatediagonalcontact">Developer tutorial: safe cell growth</a>
     */
    private boolean wouldCreateDiagonalContact(int[] labels,int cell,int seedCellId) {
        int x=cell%width,y=cell/width;
        for(int dy=0;dy<=1;dy++)for(int dx=0;dx<=1;dx++) {
            int cx=x+dx,cy=y+dy;
            boolean nw = belongs(labels, cx-1, cy-1, cell, seedCellId), ne = belongs(labels, cx, cy-1, cell,
                    seedCellId);
            boolean sw = belongs(labels, cx-1, cy, cell, seedCellId), se = belongs(labels, cx, cy, cell, seedCellId);
            if(nw==se&&ne==sw&&nw!=ne)return true;
        }
        return false;
    }

    /** Tests proposed ownership, including exterior and the new cell.
     * @param labels ownership
     * @param x column
     * @param y row
     * @param cell proposed cell
     * @param seedCellId row-major index of the original seed cell
     * @return proposed occupancy
     */
    private boolean belongs(int[] labels,int x,int y,int cell,int seedCellId) {
        return x>=0&&x<width&&y>=0&&y<height&&(y*width+x==cell||labels[y*width+x]==seedCellId);
    }
}
