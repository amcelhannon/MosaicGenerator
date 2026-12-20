package mosaic.geometry;

import java.util.Objects;

/** Controls the shared automatic refinement workflow.
 * @param style straight segments, curved segments, or flowing contours
 * @param allowPieceCountChanges whether unassigned pieces may be merged and split
 * @param targetPieces desired count when changes are permitted; zero preserves the starting count as a goal
 */
public record RefinementOptions(Style style, boolean allowPieceCountChanges, int targetPieces) {
    /** Artistic boundary treatment; all values use the same validation and fitting pipeline. */
    public enum Style {
        /** Simplified polygonal seams. */ STRAIGHT,
        /** Fitted curves with comparatively tight source alignment. */ CURVED,
        /** Longer curves in quiet areas and principal-contour junction continuation. */ FLOWING
    }
    /** Checks the target and rejects contradictory piece-count instructions.
     * @throws IllegalArgumentException if target is negative or specified with topology changes disabled
     */
    public RefinementOptions {
        Objects.requireNonNull(style, "style");
        if (targetPieces < 0 || !allowPieceCountChanges && targetPieces != 0)
            throw new IllegalArgumentException("Specify a nonnegative target only when piece-count changes are allowed");
    }
    /** Creates a fixed-count refinement configuration.
     * @param style boundary treatment
     */
    public RefinementOptions(Style style) { this(style, false, 0); }
}
