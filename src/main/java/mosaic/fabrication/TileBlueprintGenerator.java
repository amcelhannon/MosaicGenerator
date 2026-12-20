package mosaic.fabrication;

import java.awt.geom.Rectangle2D;
import java.util.*;
import mosaic.model.TileGrid;
import mosaic.color.ARGB;
import mosaic.material.MosaicMaterial;

/** Direct tile assembly plans from the implicit TileGrid and its captured assignments.
 * The historical standalone TileBlueprints block-map concept is retained without CSV/SVG re-parsing.
 * Assembly guides depict nominal tile extents; actual grout-adjusted area comes from the shared snapshot.
 */
public final class TileBlueprintGenerator {
    /** A numbered contiguous rectangular block of the implicit grid.
     * @param number one-based row-major assembly block number
     * @param firstRow zero-based starting row
     * @param firstColumn zero-based starting column
     * @param rows actual block row count including truncated final block
     * @param columns actual block column count including truncated final block
     * @param pieceIds stable included tile identities
     * @param inventory material counts and cutting areas for included tiles
     * @param svg nominal-scale placement guide with material legend numbers and stable tile IDs
     */
    public record Block(int number, int firstRow, int firstColumn, int rows, int columns,
                        List<Integer> pieceIds, List<MaterialInventoryGenerator.Entry> inventory, String svg) {
        /** Copies collection results. */
        public Block { pieceIds = List.copyOf(pieceIds); inventory = List.copyOf(inventory); }
    }
    /** Complete assembly guide with a common legend and total inventory.
     * @param placementMapSvg nominal-scale numbered block map
     * @param legend maps stable one-based legend numbers to actual material definitions
     * @param blocks immutable row-major blocks
     * @param inventory total material counts and areas (includes unresolved group if any)
     */
    public record Blueprint(String placementMapSvg, Map<Integer, MosaicMaterial> legend, List<Block> blocks,
                            List<MaterialInventoryGenerator.Entry> inventory) {
        /** Copies collections, preserving legend ordering. */
        public Blueprint { legend = Collections.unmodifiableMap(new TreeMap<>(legend)); blocks = List.copyOf(blocks); inventory = List.copyOf(inventory); }
    }
    /** Utility class. */
    private TileBlueprintGenerator() {}

    /** Partitions an implicit grid into numbered blocks; partial tiles and omitted cells retain their
     * original location. Labels U and OMIT identify unresolved and omitted cells, not material identities.
     * @param geometry shared physical snapshot derived directly from TileGrid assignments
     * @param blockRows maximum rows per block, positive
     * @param blockColumns maximum columns per block, positive
     * @param printingMarginMm page margin in mm
     * @return assembly map, block guides, material legend and matching inventory
     * @throws IllegalArgumentException for non-tile designs, invalid dimensions or invalid cut geometry
     * @see <a href="../../../../README.md#tileblueprintgeneratorgenerateblueprint">Developer tutorial: direct assembly blocks</a>
     */
    public static Blueprint generateBlueprint(FabricationGeometry geometry, int blockRows, int blockColumns,
                                               double printingMarginMm) {
        if (!(geometry.nominalGeometry() instanceof TileGrid grid) || blockRows <= 0 || blockColumns <= 0) {
            throw new IllegalArgumentException("Blueprint requires an implicit tile grid and positive block dimensions");
        }
        var issues = FabricationValidator.validate(geometry, new FabricationValidator.Constraints(0, 0), null);
        if (!issues.isEmpty()) throw new IllegalArgumentException("Invalid tile cuts: " + issues);
        List<MaterialInventoryGenerator.Entry> inventory = MaterialInventoryGenerator.generateInventory(geometry);
        Map<MosaicMaterial, Integer> numbers = new LinkedHashMap<>();
        Map<Integer, MosaicMaterial> legend = new TreeMap<>();
        for (var entry : inventory) if (entry.material() != null) {
            int number = numbers.size() + 1;
            numbers.put(entry.material(), number);
            legend.put(number, entry.material());
        }
        var mapSvg = FabricationSvg.openPage(geometry.widthMm(), geometry.heightMm(), printingMarginMm);
        mapSvg.append("<g id=\"assembly-blocks\">\n");
        double scale = geometry.widthMm() / grid.domain().width();
        List<Block> blocks = new ArrayList<>();
        for (int row = 0; row < grid.rows();) {
            int rows = Math.min(blockRows, grid.rows() - row);
            for (int column = 0; column < grid.columns();) {
                int columns = Math.min(blockColumns, grid.columns() - column);
                var first = grid.tileBounds(row, column);
                var last = grid.tileBounds(row + rows - 1, column + columns - 1);
                var bounds = new Rectangle2D.Double(first.x * scale, first.y * scale,
                        (last.x + last.width - first.x) * scale, (last.y + last.height - first.y) * scale);
                int number = blocks.size() + 1;
                FabricationSvg.appendRectangle(mapSvg, bounds, "none", "black");
                FabricationSvg.appendLabel(mapSvg, "B" + number, bounds);
                StringBuilder svg = FabricationSvg.openPage(bounds.getWidth(), bounds.getHeight(), printingMarginMm);
                svg.append("<g id=\"assembly-tiles\">\n");
                List<Integer> ids = new ArrayList<>();
                for (int r = row; r < row + rows; r++) for (int c = column; c < column + columns; c++) {
                    int id = grid.pieceId(r, c);
                    var tile = grid.tileBounds(r, c);
                    var local = new Rectangle2D.Double((tile.x - first.x) * scale, (tile.y - first.y) * scale,
                            tile.width * scale, tile.height * scale);
                    var piece = geometry.pieces().get(id);
                    String label = "OMIT";
                    String fill = "none";
                    if (piece != null) {
                        ids.add(id);
                        label = piece.material() == null ? "U" : "M" + numbers.get(piece.material());
                        if (piece.material() != null) fill = String.format(Locale.ROOT, "#%06X", ARGB.rgb(piece.material().argb()));
                    }
                    FabricationSvg.appendRectangle(svg, local, fill, "black");
                    FabricationSvg.appendLabel(svg, id + ":" + label, local);
                }
                blocks.add(new Block(number, row, column, rows, columns, ids,
                        MaterialInventoryGenerator.generateInventory(geometry, ids), svg.append("</g>\n</svg>\n").toString()));
                column += columns;
            }
            row += rows;
        }
        return new Blueprint(mapSvg.append("</g>\n</svg>\n").toString(), legend, blocks, inventory);
    }
}
