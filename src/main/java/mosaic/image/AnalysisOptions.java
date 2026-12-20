package mosaic.image;

/** Analysis dimension cap and prepared statistics payload budget. A zero maximum dimension
 * applies no additional caller cap: rectangle/triangle generators analyze full resolution, while
 * irregular generation chooses a target-dependent internal seed lattice. No implicit memory-driven reduction occurs.
 * @param maximumDimension maximum analysis side in pixels, or zero for no additional cap
 * @param tableBudgetBytes positive maximum retained primitive-array payload in bytes
 */
public record AnalysisOptions(int maximumDimension, long tableBudgetBytes) {
    /** Requires a nonnegative dimension limit and a positive table budget.
     * @param maximumDimension maximum analysis side in pixels, or zero for no additional cap
     * @param tableBudgetBytes positive maximum retained primitive-array payload in bytes
     * @throws IllegalArgumentException if either option is outside its permitted range
     */
    public AnalysisOptions {
        if (maximumDimension < 0 || tableBudgetBytes <= 0) throw new IllegalArgumentException("Invalid analysis options");
    }

    /** Uses no additional analysis dimension cap and the provisional 1,024 MiB table budget.
     * @return settings with no caller dimension cap and the provisional 1,024 MiB statistics budget
     */
    public static AnalysisOptions fullResolution() {
        return new AnalysisOptions(0, RectangularRegionStatistics.DEFAULT_TABLE_BUDGET_BYTES);
    }
}
