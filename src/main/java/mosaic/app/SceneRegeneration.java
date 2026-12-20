package mosaic.app;

import java.util.List;
import java.util.Objects;

/** Optional regeneration at artistic shot boundaries, independent of computation and output sampling.
 * @param mode continuous persistence, explicit zero-based source frame identities, or FFmpeg detection
 * @param sourceFrames strictly increasing explicit frame indices, empty for other modes
 * @param sensitivity finite FFmpeg scdet threshold greater than 0 and at most 100 percent in automatic mode, null otherwise
 */
public record SceneRegeneration(Mode mode, List<Integer> sourceFrames, Double sensitivity) {
    /** Upper endpoint of the FFmpeg scdet percentage threshold. */
    private static final double MAX_THRESHOLD_PERCENT = 100;

    /** The three supported scene policies. */
    public enum Mode {
        /** Do not request regeneration based on scene changes. */ CONTINUOUS,
        /** Request regeneration at the specified source frame identities. */ EXPLICIT,
        /** Request regeneration on FFmpeg scdet events. */ AUTOMATIC
    }

    /** Validates the mode-specific parameters and takes an immutable copy of explicit events.
     * @throws IllegalArgumentException for inconsistent modes, thresholds or frame identities
     */
    public SceneRegeneration {
        Objects.requireNonNull(mode, "mode");
        sourceFrames = List.copyOf(sourceFrames);
        if ((mode != Mode.EXPLICIT && !sourceFrames.isEmpty())
                || (mode == Mode.AUTOMATIC ? sensitivity == null || !Double.isFinite(sensitivity)
                    || sensitivity <= 0 || sensitivity > MAX_THRESHOLD_PERCENT : sensitivity != null)) {
            throw new IllegalArgumentException("Invalid scene-regeneration policy");
        }
        int previous = -1;
        for (int index : sourceFrames) {
            if (index <= previous) throw new IllegalArgumentException("Scene frame identities must be nonnegative and increasing");
            previous = index;
        }
    }

    /** Returns the default policy, which does not introduce any scene-based geometry resets.
     * Explicit periodic regeneration, if selected in the core, is unaffected.
     * @return continuous scene policy
     */
    public static SceneRegeneration continuous() {
        return new SceneRegeneration(Mode.CONTINUOUS, List.of(), null);
    }
}
