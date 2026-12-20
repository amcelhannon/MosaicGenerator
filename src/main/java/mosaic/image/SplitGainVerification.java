package mosaic.image;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.util.HashMap;
import java.util.Map;
import mosaic.color.ARGB;
import mosaic.color.Oklab;
import mosaic.model.DesignDomain;

/** Rare exact first-moment check for near-zero subdivision gains. The perceptual coordinates are
 * the exact represented doubles returned by Oklab, not an arbitrary-precision color conversion.
 * Source coverage and alpha use common integer denominators; no second scatter implementation. */
final class SplitGainVerification {
    /** IEEE 754 binary64 unit roundoff for round-to-nearest. */
    private static final double UNIT_ROUNDOFF = 0x1.0p-53;
    /** Conservative per-merge coordinate error multiplier for the convex mean update; see the
     * error-envelope derivation in FOUNDATION_CORRECTION_02.md. Used only to trigger exact work. */
    private static final int MERGE_ERROR_FACTOR = 16;
    /** Utility class. */
    private SplitGainVerification() {}

    /** Determines whether a region's best estimated gain could be explained by mean roundoff.
     * This is a conservative engineering envelope, not a formally certified error bound. It is
     * never used to discard an improvement: ambiguous cases are recalculated from source.
     * @param source original raster
     * @param lattice analysis dimensions
     * @param region candidate region
     * @param stripLength maximum prepared strip length
     * @param best highest estimated eligible cut gain (zero if none)
     * @return whether exact first-moment verification is warranted
     * @see <a href="../../../../README.md#splitgainverificationisambiguous">Developer tutorial: isAmbiguous</a>
     */
    static boolean isAmbiguous(BufferedImage source,DesignDomain lattice,Rectangle region,int stripLength,double best) {
        long cellWidth=(source.getWidth()-1L)/lattice.width()+2;
        long cellHeight=(source.getHeight()-1L)/lattice.height()+2;
        // Each cell merge, strip merge, partial-end scan and cumulative axis merge adds one level.
        double depth=(double)cellWidth*cellHeight+stripLength+2.0*stripLength
                +Math.max(region.width,region.height)/ (double)stripLength+Math.max(region.width,region.height)+4;
        double n=(depth+3)*UNIT_ROUNDOFF;
        double gamma=n<.5?n/(1-n):1;
        double meanError=Math.min(2,MERGE_ERROR_FACTOR*depth*gamma);
        double area=(double)region.width*source.getWidth()/lattice.width()*region.height*source.getHeight()/lattice.height();
        // Wleft*Wright/(Wleft+Wright) <= area/4; each of 3 coordinate differences <= 2*meanError.
        return best <= 3*area*meanError*meanError;
    }

    /** Recomputes all eligible cut gains in one axis using exact first moments, then rounds each
     * nonnegative rational gain to double. Integer overlap weights preserve equal histograms.
     * @param source original unchanged raster used to prepare the statistics
     * @param lattice analysis dimensions
     * @param region validated analysis rectangle
     * @param vertical true for vertical cuts
     * @param minimumSide minimum child extent along the selected axis
     * @return exact-input gains rounded to double, zero at ineligible offsets
     * @see <a href="../../../../README.md#splitgainverificationcalculategains">Developer tutorial: calculateGains</a>
     */
    static double[] calculateGains(BufferedImage source,DesignDomain lattice,Rectangle region,boolean vertical,int minimumSide) {
        int length=vertical?region.width:region.height;
        double[] gains=new double[length];
        if (minimumSide>length-minimumSide) return gains;
        var coverage=new LatticePixelCoverage(source,lattice);
        FirstMoments[] lines=new FirstMoments[length];
        FirstMoments total=FirstMoments.ZERO;
        for (int i=0;i<length;i++) {
            Rectangle line=vertical?new Rectangle(region.x+i,region.y,1,region.height):new Rectangle(region.x,region.y+i,region.width,1);
            Map<Integer,BigInteger> weights=new HashMap<>();
            coverage.forEachPixel(source,line,(argb,area)->{
                int alpha=ARGB.alpha(argb);
                if(alpha!=0) weights.merge(ARGB.rgb(argb),BigInteger.valueOf(area).multiply(BigInteger.valueOf(alpha)),BigInteger::add);
            });
            FirstMoments moments=FirstMoments.ZERO;
            for (var entry:weights.entrySet()) moments=moments.add(FirstMoments.ofColor(entry.getKey(),entry.getValue()));
            lines[i]=moments;total=total.add(moments);
        }
        BigDecimal denominator=BigDecimal.valueOf(coverage.denominator()).multiply(BigDecimal.valueOf(ARGB.MAX_CHANNEL));
        FirstMoments prefix=FirstMoments.ZERO;
        for(int i=1;i<length;i++) {
            prefix=prefix.add(lines[i-1]);
            if(i>=minimumSide&&i<=length-minimumSide)gains[i]=prefix.calculateGain(total.subtract(prefix),denominator);
        }
        return gains;
    }

    /** Exact visible weight numerator and exact weighted Oklab first moments.
     * @param weight integer alpha times area numerator
     * @param l weighted lightness sum
     * @param a weighted first opponent sum
     * @param b weighted second opponent sum
     */
    private record FirstMoments(BigDecimal weight,BigDecimal l,BigDecimal a,BigDecimal b) {
        /** Empty population. */
        private static final FirstMoments ZERO=new FirstMoments(BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO,BigDecimal.ZERO);
        /** Creates weighted first moments of a single distinct RGB code.
         * @param rgb encoded RGB code, opacity handled by weight
         * @param weight integer accumulated visible weight numerator
         * @return exact first moments
         */
        private static FirstMoments ofColor(int rgb,BigInteger weight) {
            Oklab c=Oklab.fromArgb(rgb);BigDecimal w=new BigDecimal(weight);
            return new FirstMoments(w,w.multiply(new BigDecimal(c.lightness())),w.multiply(new BigDecimal(c.a())),w.multiply(new BigDecimal(c.b())));
        }
        /** Adds disjoint exact moments.
         * @param other other population
         * @return exact combined moments
         */
        private FirstMoments add(FirstMoments other) {
            return new FirstMoments(weight.add(other.weight),l.add(other.l),a.add(other.a),b.add(other.b));
        }
        /** Removes an exactly represented subpopulation; no floating-point subtraction occurs.
         * @param other contained population
         * @return complementary exact moments
         */
        private FirstMoments subtract(FirstMoments other) {
            return new FirstMoments(weight.subtract(other.weight),l.subtract(other.l),a.subtract(other.a),b.subtract(other.b));
        }
        /** Computes the stable between-population identity as an exact rational expression before rounding.
         * @param other complementary child
         * @param areaAlphaDenominator common coverage and alpha denominator
         * @return squared separation times reduced weight, rounded to double only at the end
         * @see <a href="../../../../README.md#splitgainverificationfirstmomentscalculategain">Developer tutorial: calculateGain</a>
         */
        private double calculateGain(FirstMoments other,BigDecimal areaAlphaDenominator) {
            if(weight.signum()==0||other.weight.signum()==0)return 0;
            BigDecimal dl=l.multiply(other.weight).subtract(other.l.multiply(weight));
            BigDecimal da=a.multiply(other.weight).subtract(other.a.multiply(weight));
            BigDecimal db=b.multiply(other.weight).subtract(other.b.multiply(weight));
            BigDecimal numerator=dl.multiply(dl).add(da.multiply(da)).add(db.multiply(db));
            BigDecimal denominator=weight.multiply(other.weight).multiply(weight.add(other.weight)).multiply(areaAlphaDenominator);
            return numerator.divide(denominator,MathContext.DECIMAL128).doubleValue();
        }
    }
}
