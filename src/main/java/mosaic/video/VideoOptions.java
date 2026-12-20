package mosaic.video;

import java.util.Objects;
import mosaic.material.MaterialCatalog;
import mosaic.render.RenderingOptions;

/** Explicit per-session controls; no unapproved artistic defaults.
 * @param mode geometry lifetime
 * @param rendering output raster width
 * @param seamAttempts maximum seam candidates and ranked cleanup/recovery region budget per source frame (adaptive only)
 * @param minimumRelativeGain minimum fractional affected-piece error reduction, strict improvement also required
 * @param colorTimeConstantSeconds positive exponential time constant, or zero to disable
 * @param palette optional fixed catalog authorizing nonmanual rematching
 * @param materialSwitchMargin squared Oklab improvement required to switch from an eligible previous swatch
 * @param regenerationSeconds interval for explicit full regeneration, zero disables
 * @param maxFramePixels caller-specified cap on each source and rendered raster
 * @param exchangePieces allow at most one useful fixed-count split/merge exchange per source frame
 * @param persistenceSeconds required consecutive observed evidence for an edit, zero disables
 * @param cooldownSeconds elapsed time after an edit during which its affected pieces are protected
 */
public record VideoOptions(Mode mode, RenderingOptions rendering, int seamAttempts, double minimumRelativeGain,
        double colorTimeConstantSeconds, MaterialCatalog palette, double materialSwitchMargin,
        double regenerationSeconds, long maxFramePixels, boolean exchangePieces, double persistenceSeconds, double cooldownSeconds) {
    /** Geometry continuity choices. */
    public enum Mode {
        /** New geometry and identity epoch on every source frame. */ INDEPENDENT,
        /** Fixed geometry between explicit regenerations. */ RETAINED,
        /** Bounded local seam proposals between explicit regenerations. */ ADAPTIVE
    }

    /** Creates a session without topology exchanges or additional temporal geometry gates.
     * @param mode geometry lifetime
     * @param rendering output width
     * @param seamAttempts bounded seam candidates per frame
     * @param minimumRelativeGain minimum relative reconstruction improvement
     * @param colorTimeConstantSeconds optional smoothing time constant
     * @param palette optional fixed palette
     * @param materialSwitchMargin optional material-switch margin
     * @param regenerationSeconds optional periodic regeneration interval
     * @param maxFramePixels raster budget
     */
    public VideoOptions(Mode mode, RenderingOptions rendering, int seamAttempts, double minimumRelativeGain,
            double colorTimeConstantSeconds, MaterialCatalog palette, double materialSwitchMargin,
            double regenerationSeconds, long maxFramePixels) {
        this(mode, rendering, seamAttempts, minimumRelativeGain, colorTimeConstantSeconds, palette,
                materialSwitchMargin, regenerationSeconds, maxFramePixels, false, 0, 0);
    }

    /** Validates controls and rejects temporal identity policies in independent mode. */
    public VideoOptions {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(rendering, "rendering");
        if (seamAttempts < 0 || (mode == Mode.ADAPTIVE) != (seamAttempts > 0)
                || !(minimumRelativeGain >= 0 && minimumRelativeGain <= 1)
                || (mode != Mode.ADAPTIVE && minimumRelativeGain != 0)
                || !Double.isFinite(colorTimeConstantSeconds) || colorTimeConstantSeconds < 0
                || !Double.isFinite(materialSwitchMargin) || materialSwitchMargin < 0
                || !Double.isFinite(regenerationSeconds) || regenerationSeconds < 0 || maxFramePixels < 1
                || !Double.isFinite(persistenceSeconds) || persistenceSeconds < 0
                || !Double.isFinite(cooldownSeconds) || cooldownSeconds < 0
                || (mode != Mode.ADAPTIVE && (exchangePieces || persistenceSeconds != 0 || cooldownSeconds != 0))
                || (palette == null && materialSwitchMargin != 0)
                || (palette != null && palette.materials().isEmpty())
                || (mode == Mode.INDEPENDENT && (colorTimeConstantSeconds != 0 || materialSwitchMargin != 0
                        || regenerationSeconds != 0))) {
            throw new IllegalArgumentException("Invalid video options");
        }
    }
}
