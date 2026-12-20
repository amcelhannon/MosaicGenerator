package mosaic.render;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Objects;

/** Memory-only labeled PNG-ready grid composition. Conceptually adapted from Glitch Lab's
 * ComparisonGrid, with caller-selected thumbnail dimensions and no file I/O or recipe concepts.
 */
public final class ComparisonGrid {
    /** Label-band height in raster pixels, a presentation convention. */
    private static final int HEADER_HEIGHT = 24;
    /** Font size in raster pixels, chosen for the label band. */
    private static final int FONT_SIZE = 14;
    /** Left label inset in raster pixels. */
    private static final int LABEL_INSET = 6;
    /** Utility class. */
    private ComparisonGrid() {}

    /** One caller-owned comparison raster and its label.
     * @param label non-null panel title
     * @param image non-null raster, read only while composing
     */
    public record Panel(String label, BufferedImage image) {
        /** Validates required panel values. */
        public Panel { Objects.requireNonNull(label); Objects.requireNonNull(image); }
    }

    /** Composes an aspect-preserving, row-major grid without modifying input images.
     * @param panels nonempty ordered panels
     * @param columns positive desired column count
     * @param panelWidth positive thumbnail width
     * @param panelHeight positive thumbnail height
     * @param maxPixels maximum allowed output raster pixels
     * @return new opaque presentation image (white background behind transparency)
     * @throws IllegalArgumentException for invalid dimensions or pixel-budget rejection
     * @throws ArithmeticException if checked layout arithmetic overflows
     * @see <a href="../../../../README.md#comparisongridcompose">Developer tutorial: comparison layout</a>
     */
    public static BufferedImage compose(List<Panel> panels, int columns, int panelWidth, int panelHeight, long maxPixels) {
        if (panels.isEmpty() || columns < 1 || panelWidth < 1 || panelHeight < 1 || maxPixels < 1) {
            throw new IllegalArgumentException("Invalid comparison dimensions");
        }
        int usedColumns = Math.min(columns, panels.size());
        int rows = Math.ceilDiv(panels.size(), usedColumns);
        int rowHeight = Math.addExact(panelHeight, HEADER_HEIGHT);
        int width = Math.multiplyExact(usedColumns, panelWidth), height = Math.multiplyExact(rows, rowHeight);
        if ((long) width * height > Math.min(maxPixels, Integer.MAX_VALUE / Integer.BYTES)) {
            throw new IllegalArgumentException("Comparison raster exceeds pixel budget");
        }
        var result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, width, height);
            graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, FONT_SIZE));
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            for (int index = 0; index < panels.size(); index++) {
                Panel panel = panels.get(index);
                int x = index % usedColumns * panelWidth, y = index / usedColumns * rowHeight;
                graphics.setClip(x, y, panelWidth, HEADER_HEIGHT);
                graphics.setColor(Color.DARK_GRAY);
                graphics.fillRect(x, y, panelWidth, HEADER_HEIGHT);
                graphics.setColor(Color.WHITE);
                int baseline = (HEADER_HEIGHT - graphics.getFontMetrics().getHeight()) / 2 + graphics.getFontMetrics().getAscent();
                graphics.drawString(panel.label(), x + LABEL_INSET, y + baseline);
                graphics.setClip(null);
                double scale = Math.min((double) panelWidth / panel.image().getWidth(), (double) panelHeight / panel.image().getHeight());
                int w = Math.max(1, (int) Math.round(panel.image().getWidth() * scale));
                int h = Math.max(1, (int) Math.round(panel.image().getHeight() * scale));
                graphics.drawImage(panel.image(), x + (panelWidth - w) / 2, y + HEADER_HEIGHT + (panelHeight - h) / 2, w, h, null);
            }
        } finally { graphics.dispose(); }
        return result;
    }
}
