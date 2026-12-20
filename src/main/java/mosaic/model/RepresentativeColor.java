package mosaic.model;

import mosaic.color.Oklab;

/** Original-source visible-coverage-weighted color and average sampled opacity.
 * @param color unquantized visible Oklab mean, null precisely when opacity is zero
 * @param opacity normalized sampled alpha, between zero and one inclusive
 */
public record RepresentativeColor(Oklab color, double opacity) {
    /** Validates the opacity and the existence of a visible mean.
     * @throws IllegalArgumentException if opacity is outside [0,1] or mean presence is inconsistent with opacity
     */
    public RepresentativeColor {
        if (!(opacity >= 0 && opacity <= 1) || (color == null) != (opacity == 0)) {
            throw new IllegalArgumentException("Invalid sampled color/opacity");
        }
    }

    /** Encodes the sample using clipped inverse sRGB, without changing its stored mean.
     * @return packed straight-alpha display color, or transparent black for no visible color
     * @see <a href="../../../../README.md#representativecolordisplayargb">Developer tutorial: displayArgb</a>
     */
    public int displayArgb() { return color == null ? 0 : color.toArgb(opacity); }
}
