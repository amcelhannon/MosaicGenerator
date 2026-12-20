package mosaic.model;

import java.util.stream.IntStream;

/** Implicit row-major square grid; edge tiles may be truncated by the design domain.
 * @param domain reference design dimensions and normalized-coordinate convention
 * @param tileSize positive square side in reference pixels
 */
public record TileGrid(DesignDomain domain, int tileSize) implements MosaicGeometry {
    /** Validates positive tile size and representable piece count. */
    public TileGrid {
        java.util.Objects.requireNonNull(domain, "domain");
        if (tileSize <= 0) throw new IllegalArgumentException("Tile size must be positive");
        if ((long) countCells(domain.width(), tileSize) * countCells(domain.height(), tileSize) > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Tile count exceeds integer identity capacity");
        }
    }

    /** Returns the number of cells required to cover a positive length.
     * @param length positive reference extent in pixels
     * @param size positive tile side length in reference pixels
     * @return positive ceiling of length divided by cell side
     */
    private static int countCells(int length, int size) { return 1 + (length - 1) / size; }

    /** Returns the grid column count.
     * @return number of tile columns including a partial edge column
     */
    public int columns() { return countCells(domain.width(), tileSize); }

    /** Returns the grid row count.
     * @return number of tile rows including a partial edge row
     */
    public int rows() { return countCells(domain.height(), tileSize); }

    /** Returns the number of grid cells.
     * @return total tile count, including partial edge tiles
     */
    @Override public int pieceCount() { return rows() * columns(); }

    /** Returns row-major one-based piece identifiers.
     * @return one-based IDs in row-major order
     */
    @Override public IntStream pieceIds() { return IntStream.range(0, pieceCount()).map(index -> index + 1); }

    /** Returns the identifier for a zero-based row and column.
     * @param row zero-based tile row
     * @param column zero-based tile column
     * @return one-based row-major piece identity
     * @throws IndexOutOfBoundsException if the row or column is outside the grid
     */
    public int pieceId(int row, int column) {
        if (row < 0 || row >= rows() || column < 0 || column >= columns()) {
            throw new IndexOutOfBoundsException("Tile outside grid");
        }
        return row * columns() + column + 1;
    }

    /** Returns the reference-pixel bounds of one tile, truncating partial edge cells. Original-source
     * coordinates may differ when a SourceTransformation is applied.
     * @param row zero-based tile row
     * @param column zero-based tile column
     * @return new rectangle in reference pixel-edge units, truncated at domain edges
     * @throws IndexOutOfBoundsException if the row or column is outside the grid
     */
    public java.awt.Rectangle tileBounds(int row, int column) {
        pieceId(row, column);
        int x = column * tileSize;
        int y = row * tileSize;
        return new java.awt.Rectangle(x, y, Math.min(tileSize, domain.width() - x),
                Math.min(tileSize, domain.height() - y));
    }
}
