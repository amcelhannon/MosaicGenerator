package mosaic.generation;

/** Requested upper bound for connected irregular pieces.
 * @param targetPieces desired positive piece count
 */
public record IrregularParameters(int targetPieces) {
    /** Rejects nonpositive targets.
     * @throws IllegalArgumentException if the target is not positive
     */
    public IrregularParameters {
        if (targetPieces < 1) throw new IllegalArgumentException("Irregular generation requires at least one piece");
    }
}
