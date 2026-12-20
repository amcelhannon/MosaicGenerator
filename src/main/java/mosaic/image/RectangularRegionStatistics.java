package mosaic.image;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import mosaic.model.DesignDomain;

/** Prepared original-source central moments per analysis cell and per short strip in both axes.
 * No prefix subtraction or quantized intermediate raster. Preparation owns only primitive summaries.
 */
public final class RectangularRegionStatistics {
    /** Internal strip length selected provisionally from Foundation 01 benchmarks. */
    private static final int STRIP_LENGTH = 16;
    /** Maximum supported array length, leaving the conventional JVM header margin. */
    private static final long MAX_ARRAY_LENGTH = Integer.MAX_VALUE - 8L;
    /** Default retained primitive payload budget (not a total heap guarantee). */
    public static final long DEFAULT_TABLE_BUDGET_BYTES = 1024L * 1024 * 1024;
    /** Original source width used to prepare these summaries. */
    private final int sourceWidth;
    /** Original source height used to prepare these summaries. */
    private final int sourceHeight;
    /** Lattice width. */
    private final int width;
    /** Lattice height. */
    private final int height;
    /** Number of complete horizontal strips per row. */
    private final int horizontalCount;
    /** Number of complete vertical strips per column. */
    private final int verticalCount;
    /** Whether the lattice consists of individual full source pixels. */
    private final boolean fullResolution;
    /** Number of doubles per stored cell; full pixels have known coverage and scatter. */
    private final int cellSize;
    /** Original-source cell statistics, including within-cell variation. */
    private final double[] cells;
    /** Horizontal summaries ordered by row, then strip. */
    private final double[] horizontal;
    /** Vertical summaries ordered by column, then strip. */
    private final double[] vertical;

    /** Prepares full-resolution summaries under the default budget.
     * @param image original raster, not retained
     */
    public RectangularRegionStatistics(BufferedImage image) { this(image, DEFAULT_TABLE_BUDGET_BYTES); }

    /** Prepares full-resolution summaries under a supplied budget.
     * @param image original raster, not retained
     * @param tableBudgetBytes maximum retained primitive payload
     */
    public RectangularRegionStatistics(BufferedImage image, long tableBudgetBytes) {
        this(image, new DesignDomain(image.getWidth(), image.getHeight()), tableBudgetBytes);
    }

    /** Prepares cells by fractional source overlap, then merges aligned strips.
     * @param image original source, read-only during preparation
     * @param lattice requested analysis dimensions, no larger than source
     * @param tableBudgetBytes maximum retained primitive payload
     */
    public RectangularRegionStatistics(BufferedImage image, DesignDomain lattice, long tableBudgetBytes) {
        sourceWidth=image.getWidth();sourceHeight=image.getHeight();
        width = lattice.width(); height = lattice.height();
        if (width > image.getWidth() || height > image.getHeight()) throw new IllegalArgumentException("Analysis cannot enlarge source");
        fullResolution=width==sourceWidth && height==sourceHeight;
        cellSize=fullResolution?ColorMomentAccumulator.PIXEL_SUMMARY_SIZE:ColorMomentAccumulator.SUMMARY_SIZE;
        validateTableBudget(width,height,tableBudgetBytes,fullResolution);
        horizontalCount = width / STRIP_LENGTH; verticalCount = height / STRIP_LENGTH;
        cells = new double[Math.toIntExact((long)width*height*cellSize)];
        horizontal = new double[arrayLength((long) horizontalCount * height)];
        vertical = new double[arrayLength((long) verticalCount * width)];
        populateCells(image, lattice);
        populateStrips(true); populateStrips(false);
    }

    /** Computes the number of doubles required by one buffer.
     * @param entries number of summaries
     * @return array length in doubles
     */
    private static int arrayLength(long entries) { return Math.toIntExact(entries * ColorMomentAccumulator.SUMMARY_SIZE); }

    /** Estimates retained primitive storage, excluding images and transient query objects.
     * @param width positive lattice width
     * @param height positive lattice height
     * @return bytes of full-resolution cell and complete strip payload
     */
    public static long estimateTableBytes(int width, int height) { return estimateTableBytes(width,height,true); }

    /** Estimates payload for either full-source or reduced lattice storage.
     * @param width positive lattice width
     * @param height positive lattice height
     * @param fullResolution true if every cell represents one original pixel
     * @return retained primitive payload bytes
     */
    public static long estimateTableBytes(int width,int height,boolean fullResolution) {
        if (width<=0||height<=0) throw new IllegalArgumentException("Invalid table dimensions");
        int doublesPerCell = fullResolution?ColorMomentAccumulator.PIXEL_SUMMARY_SIZE:ColorMomentAccumulator.SUMMARY_SIZE;
        long cellPayloadBytes = Math.multiplyExact((long) width*height, doublesPerCell*Double.BYTES);
        long stripPayloadBytes = Math.multiplyExact(
                (long) (width / STRIP_LENGTH) * height + (long) (height / STRIP_LENGTH) * width,
                ColorMomentAccumulator.SUMMARY_SIZE * Double.BYTES);
        return Math.addExact(cellPayloadBytes,stripPayloadBytes);
    }

    /** Rejects unsupported array lengths and budgets before allocating any summary arrays.
     * @param width positive lattice width
     * @param height positive lattice height
     * @param tableBudgetBytes positive retained payload budget
     */
    public static void validateTableBudget(int width,int height,long tableBudgetBytes) { validateTableBudget(width,height,tableBudgetBytes,true); }

    /** Validates the actual selected cell storage layout.
     * @param width positive lattice width
     * @param height positive lattice height
     * @param tableBudgetBytes maximum retained primitive payload
     * @param fullResolution true for individual original pixels
     */
    private static void validateTableBudget(int width,int height,long tableBudgetBytes,boolean fullResolution) {
        if (width <= 0 || height <= 0 || tableBudgetBytes <= 0) throw new IllegalArgumentException("Invalid table budget or dimensions");
        long bytes;
        try { bytes = estimateTableBytes(width, height,fullResolution); }
        catch (ArithmeticException e) { throw new IllegalArgumentException("Statistics payload exceeds long capacity", e); }
        if (bytes > tableBudgetBytes || (long) width * height > MAX_ARRAY_LENGTH / (fullResolution?ColorMomentAccumulator.PIXEL_SUMMARY_SIZE:ColorMomentAccumulator.SUMMARY_SIZE)) {
            throw new IllegalArgumentException("Rectangular analysis requires " + bytes + " bytes; permitted payload: " + tableBudgetBytes + " bytes; array capacity also applies");
        }
    }

    /** Prepares each original-source cell without converting its mean to display RGB.
     * @param image original raster
     * @param lattice selected dimensions
     * @see <a href="../../../../README.md#rectangularregionstatisticspopulatecells">Developer tutorial: populateCells</a>
     */
    private void populateCells(BufferedImage image, DesignDomain lattice) {
        LatticePixelCoverage mapping = new LatticePixelCoverage(image, lattice);
        ColorMomentAccumulator cell=new ColorMomentAccumulator();
        for (int y=0;y<height;y++) for(int x=0;x<width;x++) {
            cell.clear();
            if(fullResolution) {
                cell.addPixel(image.getRGB(x,y));
                cell.writePixelTo(cells,calculateCellOffset(x,y));
            } else {
                mapping.forEachPixel(image,new Rectangle(x,y,1,1),(argb,numerator)->cell.addPixel(argb,numerator/(double)mapping.denominator()));
                cell.writeSummaryTo(cells,calculateCellOffset(x,y));
            }
        }
    }

    /** Returns the storage offset of a cell.
     * @param x column
     * @param y row
     * @return first double of summary
     * @see <a href="../../../../README.md#rectangularregionstatisticscalculatecelloffset">Developer tutorial: RectangularRegionStatistics.calculateCellOffset</a>
     */
    private int calculateCellOffset(int x, int y) { return (y * width + x) * cellSize; }

    /** Merges the selected cell storage layout into the same central-moment accumulator.
     * @param target destination summary
     * @param offset first stored double of the cell
     * @see <a href="../../../../README.md#rectangularregionstatisticsaddstoredcellsummary">Developer tutorial: RectangularRegionStatistics.addStoredCellSummary</a>
     */
    private void addStoredCellSummary(ColorMomentAccumulator target,int offset) {
        if (fullResolution) target.addPixelFrom(cells, offset);
        else target.addStoredSummary(cells, offset);
    }

    /** Builds one orientation of disjoint aligned strips from existing cell moments.
     * @param acrossRows true for horizontal strips, false for vertical strips
     * @see <a href="../../../../README.md#rectangularregionstatisticspopulatestrips">Developer tutorial: populateStrips</a>
     */
    private void populateStrips(boolean acrossRows) {
        int lines = acrossRows ? height : width;
        int count = acrossRows ? horizontalCount : verticalCount;
        double[] destination = acrossRows ? horizontal : vertical;
        ColorMomentAccumulator summary = new ColorMomentAccumulator();
        for (int line = 0; line < lines; line++) for (int strip = 0; strip < count; strip++) {
            summary.clear();
            for (int i = strip * STRIP_LENGTH; i < (strip + 1) * STRIP_LENGTH; i++) {
                addStoredCellSummary(summary, acrossRows ? calculateCellOffset(i, line)
                        : calculateCellOffset(line, i));
            }
            summary.writeSummaryTo(destination, (line * count + strip) * ColorMomentAccumulator.SUMMARY_SIZE);
        }
    }

    /** Summarizes an individual row or column using whole aligned strips and partial end cells.
     * @param acrossRows true for a horizontal scan
     * @param line fixed row or column index
     * @param start first included coordinate along the line
     * @param end exclusive final coordinate along the line
     * @return merged central moments
     * @see <a href="../../../../README.md#rectangularregionstatisticscollectline">Developer tutorial: collectLine</a>
     */
    private ColorMomentAccumulator collectLine(boolean acrossRows, int line, int start, int end) {
        ColorMomentAccumulator result = new ColorMomentAccumulator();
        int count = acrossRows ? horizontalCount : verticalCount;
        double[] strips = acrossRows ? horizontal : vertical;
        for (int i = start; i < end;) {
            if (i % STRIP_LENGTH == 0 && end - i >= STRIP_LENGTH) {
                result.addStoredSummary(strips,
                        (line * count + i / STRIP_LENGTH) * ColorMomentAccumulator.SUMMARY_SIZE);
                i += STRIP_LENGTH;
            } else {
                addStoredCellSummary(result, acrossRows ? calculateCellOffset(i, line)
                        : calculateCellOffset(line, i));
                i++;
            }
        }
        return result;
    }

    /** Validates an integer analysis rectangle.
     * @param region nonempty lattice rectangle
     */
    private void validateRegion(Rectangle region) {
        if (region.isEmpty() || !new Rectangle(width, height).contains(region)) throw new IllegalArgumentException("Statistics rectangle outside lattice");
    }

    /** Collects a rectangle's original-source moments without subtraction.
     * @param region integer analysis rectangle
     * @return merged source statistics
     */
    public ColorMomentAccumulator collectStatistics(Rectangle region) {
        validateRegion(region);
        ColorMomentAccumulator result = new ColorMomentAccumulator();
        for (int y = region.y; y < region.y + region.height; y++) result.add(collectLine(true, y, region.x, region.x + region.width));
        return result;
    }

    /** Calculates unrestricted reconstruction error in original-source units.
     * @param region integer lattice rectangle
     * @return weighted central scatter
     */
    public double calculateColorError(Rectangle region) { return collectStatistics(region).colorError(); }

    /** Computes every internal split's stable gain in one strip traversal and two summary scans.
     * Prefix and suffix merges are additive; no raw prefix differences are used.
     * @param region integer lattice rectangle
     * @param verticalCut true to consider cuts at fixed x
     * @return array indexed by cut offset from region start; offset zero is unused
     * @see <a href="../../../../README.md#rectangularregionstatisticscalculatesplitgains">Developer tutorial: calculateSplitGains</a>
     */
    private double[] calculateSplitGains(Rectangle region, boolean verticalCut) {
        validateRegion(region);
        int length = verticalCut ? region.width : region.height;
        int start = verticalCut ? region.x : region.y;
        int crossStart = verticalCut ? region.y : region.x;
        int crossEnd = crossStart + (verticalCut ? region.height : region.width);
        ColorMomentAccumulator[] lines = new ColorMomentAccumulator[length];
        for (int i = 0; i < length; i++) lines[i] = collectLine(!verticalCut, start + i, crossStart, crossEnd);
        ColorMomentAccumulator[] suffix = new ColorMomentAccumulator[length];
        suffix[length-1] = lines[length-1];
        for (int i = length-2; i >= 0; i--) {
            suffix[i] = new ColorMomentAccumulator(); suffix[i].add(lines[i]); suffix[i].add(suffix[i+1]);
        }
        ColorMomentAccumulator prefix = new ColorMomentAccumulator();
        double[] gains = new double[length];
        for (int i = 1; i < length; i++) { prefix.add(lines[i-1]); gains[i] = prefix.calculateSplitGain(suffix[i]); }
        return gains;
    }
    /** Calculates gains in both axes and verifies ambiguous near-zero decisions against exact source first moments.
     * The supplied source must be the unchanged raster used during preparation. This operation does
     * not retain it. Exact fallback resolves zero and small positive gains, not every near tie.
     * @param source original unchanged raster used to prepare this instance
     * @param region integer analysis rectangle
     * @param minimumWidth positive minimum child width on the lattice
     * @param minimumHeight positive minimum child height on the lattice
     * @return vertical gains at index 0 and horizontal gains at index 1, indexed by cut offset
     */
    public double[][] calculateEligibleSplitGains(BufferedImage source, Rectangle region, int minimumWidth, int minimumHeight) {
        validateRegion(region);
        if (minimumWidth<=0 || minimumHeight<=0 || source.getWidth()!=sourceWidth || source.getHeight()!=sourceHeight) {
            throw new IllegalArgumentException("Invalid split search settings");
        }
        boolean vertical=minimumWidth<=region.width-minimumWidth, horizontal=minimumHeight<=region.height-minimumHeight;
        // Exact constant-color summaries have zero scatter even under differing alpha and coverage.
        if ((!vertical && !horizontal) || collectStatistics(region).colorError()==0) {
            return new double[][]{new double[region.width],new double[region.height]};
        }
        double[][] gains={vertical ? calculateSplitGains(region,true) : new double[region.width],
                horizontal ? calculateSplitGains(region,false) : new double[region.height]};
        double best=0;
        for(int axis=0;axis<2;axis++) {
            int minimum=axis==0?minimumWidth:minimumHeight;
            for(int i=0;i<gains[axis].length;i++) {
                if(i<minimum||i>gains[axis].length-minimum) gains[axis][i]=0;
                else best=Math.max(best,gains[axis][i]);
            }
        }
        DesignDomain lattice=new DesignDomain(width,height);
        if(SplitGainVerification.isAmbiguous(source,lattice,region,STRIP_LENGTH,best)) {
            if(vertical)gains[0]=SplitGainVerification.calculateGains(source,lattice,region,true,minimumWidth);
            if(horizontal)gains[1]=SplitGainVerification.calculateGains(source,lattice,region,false,minimumHeight);
        }
        return gains;
    }
}
