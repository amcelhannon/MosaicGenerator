package mosaic.app;

import java.util.Objects;

/** Explicit file export and resource policy. Rates are rational frames per second.
 * @param format selected container and codecs
 * @param rateNumerator positive frame-rate numerator
 * @param rateDenominator positive frame-rate denominator
 * @param preserveAudio preserve first audio stream relative to the video clock, if present
 * @param backgroundArgb opaque background required for MP4, null for alpha-preserving MKV
 * @param replaceExisting explicit permission to replace the selected output file only
 * @param maxFrames maximum source and output frame counts separately
 * @param maxPixelWork maximum sum of decoded, rendered-per-source-frame and scheduled output pixels over the clip
 * @param maxTemporaryBytes staged encoded-file byte budget (native limit is soft; final size checked)
 * @param maxDiagnosticBytes maximum captured diagnostic bytes or metadata bytes before a line feed (including carriage returns)
 * @param commandTimeoutSeconds positive timeout per probe or complete sequential pipeline
 */
public record VideoEncodingOptions(Format format, int rateNumerator, int rateDenominator,
        boolean preserveAudio, Integer backgroundArgb, boolean replaceExisting,
        int maxFrames, long maxPixelWork, long maxTemporaryBytes, int maxDiagnosticBytes,
        long commandTimeoutSeconds) {
    /** Supported container and codec combinations. */
    public enum Format {
        /** Matroska, FFV1 BGRA and signed 16-bit PCM. */ MKV,
        /** MP4, H.264 4:2:0 and AAC. */ MP4
    }

    /** Checks explicit controls, including the format-specific alpha contract. */
    public VideoEncodingOptions {
        Objects.requireNonNull(format, "format");
        if (rateNumerator <= 0 || rateDenominator <= 0 || maxFrames < 1 || maxFrames == Integer.MAX_VALUE
                || maxPixelWork < 1 || maxTemporaryBytes < 1 || maxDiagnosticBytes < 1
                || maxDiagnosticBytes == Integer.MAX_VALUE || commandTimeoutSeconds < 1
                || commandTimeoutSeconds > FFmpegProcess.MAX_COMMAND_TIMEOUT_SECONDS
                || (format == Format.MP4 ? backgroundArgb == null || mosaic.color.ARGB.alpha(backgroundArgb) != mosaic.color.ARGB.MAX_CHANNEL
                        : backgroundArgb != null)) {
            throw new IllegalArgumentException("Invalid encoding options");
        }
    }
}
