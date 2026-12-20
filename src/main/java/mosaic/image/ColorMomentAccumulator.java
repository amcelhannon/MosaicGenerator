package mosaic.image;

import mosaic.color.ARGB;
import mosaic.color.Oklab;
import mosaic.color.ColorMath;
import mosaic.model.RepresentativeColor;

/** Mergeable weighted central moments; invisible pixels affect coverage but not color.
 * The merge identity follows from expanding squared deviations about the combined mean.
 * No subtractive raw second-moment residual is used. */
public final class ColorMomentAccumulator {
    /** Number of doubles in a prepared summary: coverage, visible weight, three means, scatter. */
    static final int SUMMARY_SIZE = 6;
    /** Full-pixel summaries omit known unit coverage and zero within-pixel scatter. */
    static final int PIXEL_SUMMARY_SIZE = 4;
    /** Last decoded RGB code; negative denotes no cached color. */
    private int lastRgb = -1;
    /** One-entry operation-local conversion cache; never a statistical approximation. */
    private Oklab lastColor;
    /** Geometric area in original pixel units. */
    private double coverage;
    /** Opacity-weighted area in original pixel units. */
    private double visibleArea;
    /** Unquantized Oklab lightness mean. */
    private double lightness;
    /** Unquantized Oklab first opponent mean. */
    private double a;
    /** Unquantized Oklab second opponent mean. */
    private double b;
    /** Weighted squared distance about the current mean. */
    private double scatter;

    /** Starts an empty accumulator. */
    public ColorMomentAccumulator() {}

    /** Adds a full source pixel.
     * @param argb encoded straight-alpha source pixel
     * @see <a href="../../../../README.md#colormomentaccumulatoraddpixel">Developer tutorial: addPixel</a>
     */
    public void addPixel(int argb) { addPixel(argb, 1); }

    /** Adds a fraction of one original pixel.
     * @param argb encoded straight-alpha source pixel
     * @param geometricWeight covered fraction of its unit square
     * @see <a href="../../../../README.md#colormomentaccumulatoraddpixel">Developer tutorial: addPixel</a>
     */
    public void addPixel(int argb, double geometricWeight) {
        if (!(geometricWeight >= 0 && geometricWeight <= 1)) throw new IllegalArgumentException("Invalid coverage weight");
        double weight = geometricWeight * ARGB.alpha(argb) / ARGB.MAX_CHANNEL;
        if (weight == 0) { coverage += geometricWeight; return; }
        int rgb = ARGB.rgb(argb);
        if (rgb != lastRgb) { lastColor = Oklab.fromArgb(rgb); lastRgb = rgb; }
        merge(geometricWeight, weight, lastColor.lightness(), lastColor.a(), lastColor.b(), 0);
    }

    /** Clears statistical values for reuse, retaining only the last exact RGB conversion. */
    public void clear() { coverage=visibleArea=lightness=a=b=scatter=0; }

    /** Merges a disjoint summary without subtracting large raw moments.
     * @param other source summary, not mutated
     */
    public void add(ColorMomentAccumulator other) {
        merge(other.coverage, other.visibleArea, other.lightness, other.a, other.b, other.scatter);
    }

    /** Combines two weighted populations. Delta-based mean updates preserve identical means exactly.
     * Inputs must be finite valid summaries of disjoint populations; {@code 0 <= weight <= area} and {@code addedScatter >= 0}.
     * @param area geometric area of the added population
     * @param weight visible weight of the added population
     * @param addedMeanLightness added mean lightness
     * @param addedMeanA added mean first opponent coordinate
     * @param addedMeanB added mean second opponent coordinate
     * @param addedScatter added population's weighted central scatter
     * @see <a href="../../../../README.md#colormomentaccumulatormerge">Developer tutorial: merge</a>
     */
    private void merge(double area, double weight, double addedMeanLightness, double addedMeanA, double addedMeanB,
            double addedScatter) {
        // Invisible coverage changes opacity but contributes neither a color mean nor a residual.
        coverage += area;
        if (weight == 0) return;
        if (visibleArea == 0) {
            visibleArea = weight;
            lightness = addedMeanLightness;
            a = addedMeanA;
            b = addedMeanB;
            scatter = addedScatter;
            return;
        }
        double combinedVisibleArea = visibleArea + weight;
        double dl = addedMeanLightness-lightness, da = addedMeanA-a, db = addedMeanB-b;
        double addedWeightFraction = weight / combinedVisibleArea;
        // Centering both populations about the new mean adds only the between-population scatter.
        scatter += addedScatter + visibleArea * addedWeightFraction * ColorMath.squaredDistance(dl, da, db);
        lightness += addedWeightFraction * dl; a += addedWeightFraction * da; b += addedWeightFraction * db;
        visibleArea = combinedVisibleArea;
    }

    /** Writes the summary to a trusted internal primitive storage buffer.
     * @param destination prepared storage
     * @param offset starting index of six consecutive doubles
     * @see <a href="../../../../README.md#colormomentaccumulatorwritesummaryto">Developer tutorial: ColorMomentAccumulator.writeSummaryTo</a>
     */
    void writeSummaryTo(double[] destination, int offset) {
        destination[offset] = coverage; destination[offset+1] = visibleArea; destination[offset+2] = lightness;
        destination[offset+3] = a; destination[offset+4] = b; destination[offset+5] = scatter;
    }

    /** Merges a disjoint population from the six-double layout produced by
     * {@link #writeSummaryTo(double[], int)} on any accumulator instance.
     * @param source trusted prepared storage
     * @param offset starting index of six consecutive doubles
     * @see <a href="../../../../README.md#colormomentaccumulatoraddstoredsummary">Developer tutorial: ColorMomentAccumulator.addStoredSummary</a>
     */
    void addStoredSummary(double[] source, int offset) {
        merge(source[offset], source[offset+1], source[offset+2], source[offset+3], source[offset+4], source[offset+5]);
    }

    /** Writes the compact representation of exactly one whole source pixel.
     * The caller must supply a summary with unit coverage and zero within-pixel scatter.
     * @param destination trusted internal buffer
     * @param offset first of four consecutive doubles
     */
    void writePixelTo(double[] destination,int offset) {
        if(coverage!=1||scatter!=0)throw new IllegalStateException("Not a whole source pixel");
        destination[offset] = visibleArea;
        destination[offset+1] = lightness;
        destination[offset+2] = a;
        destination[offset+3] = b;
    }

    /** Merges a compact full-pixel summary; its coverage and within-pixel scatter are known.
     * @param source trusted buffer written by writePixelTo
     * @param offset first of four consecutive doubles
     */
    void addPixelFrom(double[] source,int offset) { merge(1,source[offset],source[offset+1],source[offset+2],source[offset+3],0); }

    /** Returns total geometric coverage.
     * @return original pixel-square area
     */
    public double coverage() { return coverage; }

    /** Returns visible area.
     * @return opacity-weighted original pixel-square area
     * @see <a href="../../../../README.md#colormomentaccumulatorvisiblearea">Developer tutorial: ColorMomentAccumulator.visibleArea</a>
     */
    public double visibleArea() { return visibleArea; }

    /** Returns unquantized mean; absent visible color is represented by zero coordinates.
     * @return Oklab mean, meaningful only for positive visible weight
     */
    public Oklab mean() { return new Oklab(lightness, a, b); }

    /** Returns the accumulated scatter about the unquantized visible mean.
     * @return weighted squared Oklab scatter
     * @see <a href="../../../../README.md#colormomentaccumulatorcolorerror">Developer tutorial: ColorMomentAccumulator.colorError</a>
     */
    public double colorError() { return scatter; }

    /** Calculates the between-population scatter, equal to improvement from a disjoint split.
     * @param other complementary child population
     * @return nonnegative subdivision gain without subtracting residuals
     * @see <a href="../../../../README.md#colormomentaccumulatorcalculatesplitgain">Developer tutorial: calculateSplitGain</a>
     */
    public double calculateSplitGain(ColorMomentAccumulator other) {
        if (visibleArea == 0 || other.visibleArea == 0) return 0;
        return visibleArea * (other.visibleArea / (visibleArea + other.visibleArea))
                * ColorMath.squaredDistance(lightness-other.lightness, a-other.a, b-other.b);
    }

    /** Calculates loss constrained to the supplied color by variance decomposition.
     * @param color candidate unquantized Oklab coordinate
     * @return unrestricted scatter plus weighted squared mean-to-candidate distance
     * @see <a href="../../../../README.md#colormomentaccumulatorcalculateconstrainederror">Developer tutorial: calculateConstrainedError</a>
     */
    public double calculateConstrainedError(Oklab color) {
        return scatter + visibleArea * mean().squaredDistance(color);
    }

    /** Encodes the representative for display only; the unquantized mean remains in this summary.
     * @return straight-alpha display color or transparent black
     * @see <a href="../../../../README.md#colormomentaccumulatortodisplayargb">Developer tutorial: ColorMomentAccumulator.toDisplayArgb</a>
     */
    public int toDisplayArgb() {
        RepresentativeColor representative = calculateRepresentativeColor();
        return representative == null ? 0 : representative.displayArgb();
    }

    /** Retains the visible mean and normalized sampled opacity without encoding.
     * @return null for no geometric coverage, transparent sample for zero visible area, otherwise visible mean
     * @see <a href="../../../../README.md#colormomentaccumulatorcalculaterepresentativecolor">Developer tutorial: calculateRepresentativeColor</a>
     */
    public RepresentativeColor calculateRepresentativeColor() {
        if (coverage == 0) return null;
        if (visibleArea == 0) return new RepresentativeColor(null, 0);
        // Visible weight cannot exceed geometric coverage mathematically; cap only the rounding excess.
        return new RepresentativeColor(mean(), Math.min(1, visibleArea / coverage));
    }
}
