package mosaic.model;

/** Common read contract for implicit grids and explicit shared-boundary geometry. */
public sealed interface MosaicGeometry permits TileGrid, PieceGeometry {
    /** Returns the reference design dimensions.
     * @return reference rectangular domain
     */
    DesignDomain domain();

    /** Returns the number of pieces.
     * @return number of pieces
     */
    int pieceCount();

    /** Returns stable piece identifiers in deterministic iteration order.
     * @return fresh stream of piece identities in deterministic ascending order
     */
    java.util.stream.IntStream pieceIds();
}
