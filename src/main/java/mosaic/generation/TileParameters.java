package mosaic.generation;

/** Tile generation settings. Rows determine the characteristic source-pixel tile size.
 * @param requestedRows positive requested tile row count used to derive square size
 * @param edgePolicy explicit partial, crop or fit-to-grid policy
 */
public record TileParameters(int requestedRows, EdgePolicy edgePolicy) {
    /** Defines how non-divisible image dimensions are handled. */
    public enum EdgePolicy {
        /** Keeps the entire source and permits truncated edge cells. */
        PARTIAL,
        /** Removes incomplete right and bottom strips without changing original pixel scale. */
        CROP,
        /** Maps the entire original image onto the closest full-cell grid dimensions. */
        FIT_TO_GRID
    }

    /** Rejects invalid requested row counts and missing edge policies. */
    public TileParameters {
        if (requestedRows < 1) throw new IllegalArgumentException("Requested rows must be positive");
        java.util.Objects.requireNonNull(edgePolicy, "edgePolicy");
    }
}
