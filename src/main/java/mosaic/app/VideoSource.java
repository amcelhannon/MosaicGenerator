package mosaic.app;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.JsonParser;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.nio.file.Path;
import java.util.*;

/** Inspects actual decoded presentation timestamps with bounded frame metadata.
 * Uses FFprobe's stream time base and frame metadata (https://ffmpeg.org/ffprobe.html).
 * Adapted from the owner's Glitch Lab MediaSources timestamp-normalization principle, not its seek scheduler.
 * @param width decoded unrotated width
 * @param height decoded unrotated height
 * @param timeNumerator seconds per tick numerator
 * @param timeDenominator seconds per tick denominator
 * @param frameCount number of decoded presentation frames
 * @param timingDigest SHA-256 digest of ordered absolute presentation ticks
 * @param variableTiming whether consecutive frame intervals differ
 * @param scheduleMatches whether all frame starts match the requested CFR clock
 * @param firstTick absolute first video PTS
 * @param durationTicks exclusive video end relative to first PTS
 * @param codec decoded video codec name from FFprobe
 * @param pixelFormat decoded video pixel format from FFprobe
 * @param audioRate first audio sample rate, zero if absent or omitted
 * @param audioChannels first audio channel count, zero if absent or omitted
 */
record VideoSource(int width, int height, long timeNumerator, long timeDenominator,
        int frameCount, String timingDigest, boolean variableTiming, boolean scheduleMatches, long firstTick, long durationTicks, String codec, String pixelFormat, int audioRate, int audioChannels) {
    /** Supported self-contained local containers; excludes playlist/concat/image sequence demuxers. */
    static final String CONTAINERS = "mov,mp4,m4a,3gp,3g2,mj2,matroska,webm,avi,mpegts";
    /** JSON metadata is parsed with the already approved Jackson library, without polymorphic binding. */
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** Inspects streams, then frame timing, rejecting missing or inconsistent timing rather than guessing.
     * @param input real local input file
     * @param options resource limits and audio policy
     * @param maxFramePixels core raster budget
     * @param stage input or staged-output inspection
     * @return validated metadata
     * @throws IOException for unsupported, excessive or inconsistent metadata
     * @see <a href="../../../../README.md#videosourceinspect">Developer tutorial: source clock and preflight</a>
     */
    static VideoSource inspect(Path input, VideoEncodingOptions options, long maxFramePixels, String stage) throws IOException {
        try {
            JsonNode streams = probe(input, options, List.of("-show_streams", "-show_entries",
                    "stream=codec_type,codec_name,pix_fmt,width,height,time_base,sample_rate,channels:stream_disposition=attached_pic")).path("streams");
            JsonNode video = null, audio = null;
            for (JsonNode stream : streams) {
                if (video == null && stream.path("codec_type").asText().equals("video")) video = stream;
                if (audio == null && stream.path("codec_type").asText().equals("audio")) audio = stream;
            }
            if (video == null || video.path("disposition").path("attached_pic").asInt() != 0) {
                throw new IOException("First video stream must be a moving-image stream");
            }
            int width = video.path("width").asInt(), height = video.path("height").asInt();
            if (width < 1 || height < 1 || (long) width * height > Math.min(maxFramePixels, Integer.MAX_VALUE / Integer.BYTES)) {
                throw new IOException("Decoded frame exceeds pixel budget");
            }
            String[] timeBaseParts = video.path("time_base").asText().split("/", -1);
            if (timeBaseParts.length != 2) throw new IOException("Missing rational video time base");
            long timeBaseNumerator = Long.parseLong(timeBaseParts[0]), timeBaseDenominator = Long.parseLong(
                    timeBaseParts[1]);
            if (timeBaseNumerator < 1 || timeBaseDenominator < 1) throw new IOException("Invalid video time base");
            var timing = new TimingScan(width, height, timeBaseNumerator, timeBaseDenominator, options);
            scanFrames(input, options, "v:0", "best_effort_timestamp,duration,pkt_duration,width,height", stage + " video frame scan", timing::accept);
            if (timing.count == 0 || timing.lastDuration <= 0) throw new IOException("Video frame scan: native exit 0; missing frames or positive last-frame duration");
            int audioSampleRate = 0, audioChannels = 0;
            if (options.preserveAudio() && audio != null) {
                audioSampleRate = Integer.parseInt(audio.path("sample_rate").asText());
                audioChannels = audio.path("channels").asInt();
                if (audioSampleRate <= 0 || audioChannels <= 0) throw new IOException("Invalid audio metadata");
            }
            return new VideoSource(width, height, timeBaseNumerator, timeBaseDenominator, timing.count,
                    HexFormat.of().formatHex(timing.digest.digest()), timing.variable, timing.scheduleMatches, timing.first,
                    Math.addExact(Math.subtractExact(timing.last, timing.first), timing.lastDuration), video.path(
                            "codec_name").asText(), video.path("pix_fmt").asText(), audioSampleRate, audioChannels);
        } catch (ArithmeticException | NumberFormatException invalid) {
            throw new IOException(stage + ": Invalid or excessive media timing", invalid);
        } catch (IOException failure) {
            throw new IOException(stage + ": " + failure.getMessage(), failure);
        }
    }

    /** Requests bounded machine-readable FFprobe metadata using only local file protocols.
     * @param input local input file
     * @param options command resource policy
     * @param arguments additional explicit metadata selectors
     * @return parsed JSON metadata
     * @throws IOException for native or JSON failure
     */
    private static JsonNode probe(Path input, VideoEncodingOptions options, List<String> arguments) throws IOException {
        var command = new ArrayList<>(List.of(FFmpegProcess.getFFprobeExecutable(), "-v", "error", "-protocol_whitelist",
                "file,pipe", "-format_whitelist", CONTAINERS, "-of", "json"));
        command.addAll(arguments);
        command.add(input.toString());
        String output = FFmpegProcess.runCommand(command, options.maxDiagnosticBytes(), options.commandTimeoutSeconds());
        try {
            JsonNode root = MAPPER.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(output);
            if (root == null || root.isMissingNode()) throw new IOException("Missing native JSON value");
            return root;
        } catch (IOException malformed) {
            throw new IOException("Native exit 0 but malformed stream metadata; command=" + command + "; output=" + output, malformed);
        }
    }

    /** Reads frame metadata as individual JSON objects. The outer array is never materialized.
     * @param input local media
     * @param options native command limits
     * @param stream selected stream
     * @param fields frame fields to request
     * @param stage actual metadata scan stage
     * @param consumer checked per-frame operation
     * @throws IOException on incomplete metadata or native failure
     * @see <a href="../../../../README.md#videosourcescanframes">Developer tutorial: bounded metadata scanning</a>
     */
    private static void scanFrames(Path input, VideoEncodingOptions options, String stream, String fields, String stage,
            FrameMetadataConsumer consumer) throws IOException {
        try {
            FFmpegProcess.runStreaming(options.commandTimeoutSeconds(), session -> {
                var pipe = session.start(List.of(FFmpegProcess.getFFprobeExecutable(), "-v", "error", "-protocol_whitelist",
                        "file,pipe", "-format_whitelist", CONTAINERS, "-select_streams", stream, "-show_frames",
                        "-show_entries", "frame=" + fields, "-of", "json", input.toString()), options.maxDiagnosticBytes(), false);
                try {
                    pipe.process().getOutputStream().close();
                    try (var parser = MAPPER.createParser(pipe.process().getInputStream()).disable(JsonParser.Feature.AUTO_CLOSE_SOURCE)) {
                        if (parser.nextToken() != JsonToken.START_OBJECT || parser.nextToken() != JsonToken.FIELD_NAME
                                || !"frames".equals(parser.currentName()) || parser.nextToken() != JsonToken.START_ARRAY) {
                            throw new IOException("Missing native frame metadata array");
                        }
                        while (parser.nextToken() == JsonToken.START_OBJECT) consumer.accept(MAPPER.readTree(parser));
                        if (parser.currentToken() != JsonToken.END_ARRAY || parser.nextToken() != JsonToken.END_OBJECT
                                || parser.nextToken() != null) throw new IOException("Incomplete native frame metadata");
                    }
                    pipe.verifyExit();
                } catch (IOException failure) {
                    throw pipe.createDiagnosticException(stage, failure, null);
                } catch (ArithmeticException failure) {
                    throw pipe.createDiagnosticException(stage, new IOException("Invalid or excessive frame timing",
                            failure), null);
                }
                return null;
            });
        } catch (IOException failure) {
            throw new IOException(stage + ": " + failure.getMessage(), failure);
        }
    }

    /** Internal per-frame metadata consumer. */
    @FunctionalInterface private interface FrameMetadataConsumer {
        /** Consumes one frame before the parser advances.
         * @param frame one native frame record
         * @throws IOException if invalid
         */
        void accept(JsonNode frame) throws IOException;
    }

    /** Accumulates exact clock checks and a constant-size fingerprint of the decoded timeline. */
    private static final class TimingScan {
        /** Required decoded width. */
        private final int width;
        /** Required decoded height. */
        private final int height;
        /** Caller-supplied timing and resource constraints. */
        private final VideoEncodingOptions options;
        /** Source tick multiplier for exact rational comparisons. */
        private final BigInteger tickScale;
        /** Output index multiplier for exact rational comparisons. */
        private final BigInteger indexScale;
        /** Ordered fingerprint of presentation ticks. */
        private final MessageDigest digest = createTimingDigest();
        /** Number of frame records consumed. */
        private int count;
        /** First presentation tick. */
        private long first;
        /** Most recent presentation tick. */
        private long last;
        /** Reported duration of the most recent frame. */
        private long lastDuration;
        /** Most recent interval between presentation starts. */
        private long interval;
        /** Whether successive start intervals have differed. */
        private boolean variable;
        /** Whether all starts have matched the expected output clock so far. */
        private boolean scheduleMatches = true;

        /** Initializes an empty scan for the declared raster and time base.
         * @param width required frame width
         * @param height required frame height
         * @param numerator source time base numerator
         * @param denominator source time base denominator
         * @param options frame budget and requested CFR rate
         */
        TimingScan(int width, int height, long numerator, long denominator, VideoEncodingOptions options) {
            this.width = width;
            this.height = height;
            this.options = options;
            tickScale = BigInteger.valueOf(numerator).multiply(BigInteger.valueOf(options.rateNumerator()));
            indexScale = BigInteger.valueOf(denominator).multiply(BigInteger.valueOf(options.rateDenominator()));
        }

        /** Checks one presentation tick, without retaining a duration-dependent list.
         * @param frame individual FFprobe frame
         * @throws IOException on invalid frame metadata
         * @see <a href="../../../../README.md#videosourcetimingscanaccept">Developer tutorial: VideoSource.TimingScan.accept</a>
         */
        void accept(JsonNode frame) throws IOException {
            if (count >= options.maxFrames()) throw new IOException("Source frame count exceeds limit");
            if (frame.path("width").asInt() != width || frame.path("height").asInt() != height) {
                throw new IOException("Changing decoded dimensions unsupported");
            }
            long tick = readIntegerField(frame, "best_effort_timestamp");
            if (count == 0) first = tick;
            else {
                long difference = Math.subtractExact(tick, last);
                if (difference <= 0) throw new IOException("Nonincreasing video presentation timestamps");
                if (count > 1 && difference != interval) variable = true;
                interval = difference;
            }
            long relative = Math.subtractExact(tick, first);
            if (BigInteger.valueOf(relative).multiply(tickScale).subtract(BigInteger.valueOf(count)
                    .multiply(indexScale)).abs().compareTo(tickScale) > 0) scheduleMatches = false;
            updateTimingDigest(digest, tick);
            last = tick;
            // Intermediate durations are not authoritative; the exclusive final end requires one.
            JsonNode duration = frame.path(frame.has("duration") ? "duration" : "pkt_duration");
            lastDuration = duration.isIntegralNumber() && duration.canConvertToLong() ? duration.longValue() : 0;
            count++;
        }
    }

    /** Creates the JDK's required SHA-256 digest for constant-space clock comparison.
     * @return new digest
     */
    static MessageDigest createTimingDigest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    /** Appends a signed fixed-width timestamp in big-endian order.
     * @param digest timeline fingerprint
     * @param tick absolute source tick
     * @see <a href="../../../../README.md#videosourceupdatetimingdigest">Developer tutorial: VideoSource.updateTimingDigest</a>
     */
    static void updateTimingDigest(MessageDigest digest, long tick) {
        digest.update(ByteBuffer.allocate(Long.BYTES).putLong(tick).array());
    }

    /** Reads a signed integer tick without accepting absent, fractional or overflowing data.
     * @param node enclosing frame metadata
     * @param name required field
     * @return exact signed value
     * @throws IOException if missing or invalid
     * @see <a href="../../../../README.md#videosourcereadintegerfield">Developer tutorial: VideoSource.readIntegerField</a>
     */
    private static long readIntegerField(JsonNode node, String name) throws IOException {
        JsonNode value = node.path(name);
        if (!value.isIntegralNumber() || !value.canConvertToLong()) throw new IOException("Missing integer frame field: " + name);
        return value.longValue();
    }

    /** Converts relative ticks to seconds for frame processing and source-duration reporting.
     * @param tick relative source tick
     * @return elapsed seconds
     * @see <a href="../../../../README.md#videosourceconverttickstoseconds">Developer tutorial: VideoSource.convertTicksToSeconds</a>
     */
    double convertTicksToSeconds(long tick) { return (double) tick * timeNumerator / timeDenominator; }

    /** Negates the first video timestamp and converts it to seconds for the audio input.
     * A negative first timestamp gives a positive offset. Zero stays zero.
     * @return signed offset as plain decimal text using DECIMAL128 division
     * @see <a href="../../../../README.md#videosourcecalculateaudioinputoffsetseconds">Developer tutorial: VideoSource.calculateAudioInputOffsetSeconds</a>
     */
    String calculateAudioInputOffsetSeconds() {
        return BigDecimal.valueOf(firstTick).negate().multiply(BigDecimal.valueOf(timeNumerator))
                .divide(BigDecimal.valueOf(timeDenominator), MathContext.DECIMAL128).toPlainString();
    }

    /** Returns first output frame index at or after the specified source time.
     * Exact integer ceiling prevents double rounding at equal timestamps. At the exclusive source
     * end this is also the total output count, so no extra endpoint frame is generated.
     * @param tick relative source time (nonnegative)
     * @param options rational output rate
     * @return first output index at or after this instant
     * @see <a href="../../../../README.md#videosourcecalculateoutputframeindex">Developer tutorial: half-open rational frame scheduling</a>
     */
    long calculateOutputFrameIndex(long tick, VideoEncodingOptions options) {
        BigInteger n = BigInteger.valueOf(tick).multiply(BigInteger.valueOf(timeNumerator))
                .multiply(BigInteger.valueOf(options.rateNumerator()));
        BigInteger d = BigInteger.valueOf(timeDenominator).multiply(BigInteger.valueOf(options.rateDenominator()));
        return n.add(d).subtract(BigInteger.ONE).divide(d).longValueExact();
    }
    /** Calculates the nearest integral audio sample count for the output interval using rational arithmetic.
     * @param count number of CFR output frames
     * @param options rational output rate
     * @return sample count at the original audio sample rate
     */
    long outputAudioSamples(long count, VideoEncodingOptions options) {
        BigInteger n = BigInteger.valueOf(count).multiply(BigInteger.valueOf(options.rateDenominator()))
                .multiply(BigInteger.valueOf(audioRate));
        BigInteger d = BigInteger.valueOf(options.rateNumerator());
        return n.add(d.divide(BigInteger.TWO)).divide(d).longValueExact();
    }

    /** Checks each encoded presentation start against its intended CFR instant, allowing one native
     * stream tick for muxer time-base rounding. Duration includes the independently rounded final interval.
     * @param count required output count
     * @param options rational requested output rate
     * @throws IOException if the encoded clock is inconsistent with the requested interval
     * @see <a href="../../../../README.md#videosourceverifyschedule">Developer tutorial: native time-base verification</a>
     */
    void verifySchedule(long count, VideoEncodingOptions options) throws IOException {
        boolean mkv = options.format() == VideoEncodingOptions.Format.MKV;
        if (!codec.equals(mkv ? "ffv1" : "h264") || !pixelFormat.equals(mkv ? "bgra" : "yuv420p")) {
            throw new IOException("Encoded video codec or pixel format differs from contract");
        }
        if (frameCount != count || firstTick != 0 || !scheduleMatches) {
            throw new IOException("Encoded video clock/count differs from requested CFR schedule");
        }
        BigInteger tickScale = BigInteger.valueOf(timeNumerator).multiply(BigInteger.valueOf(options.rateNumerator()));
        BigInteger indexScale = BigInteger.valueOf(timeDenominator).multiply(BigInteger.valueOf(options.rateDenominator()));
        if (BigInteger.valueOf(durationTicks).multiply(tickScale).subtract(BigInteger.valueOf(count).multiply(indexScale))
                .abs().compareTo(tickScale.multiply(BigInteger.TWO)) > 0) throw new IOException("Encoded video duration differs from CFR schedule");
    }

    /** Checks actual staged audio before publication. PCM decoded sample counts must be exact; for
     * AAC the MP4 track's presentation duration, not padded AAC decoder frames, is authoritative.
     * @param staged encoded candidate file
     * @param options encoding and diagnostic budget
     * @param expectedSamples intended sample count
     * @throws IOException if audio timing, codecs or sample count are inconsistent
     * @see <a href="../../../../README.md#videosourceverifyaudio">Developer tutorial: encoded audio verification</a>
     */
    void verifyAudio(Path staged, VideoEncodingOptions options, long expectedSamples) throws IOException {
        JsonNode streams;
        try {
            streams = probe(staged, options, List.of("-select_streams", "a:0", "-show_streams", "-show_entries",
                    "stream=codec_name,start_pts,time_base,duration_ts,sample_rate,channels")).path("streams");
        } catch (IOException failure) {
            throw new IOException("Staged-output audio stream metadata: " + failure.getMessage(), failure);
        }
        if (expectedSamples == 0 && audioRate == 0) {
            if (!streams.isArray() || !streams.isEmpty()) throw new IOException("Staged-output audio stream metadata: native exit 0; Expected empty staged audio streams array for omitted or silent export; got " + streams.getNodeType() + " " + streams);
            return;
        }
        if (!streams.isArray() || streams.size() != 1 || audioRate <= 0) throw new IOException("Expected one staged audio stream");
        JsonNode audio = streams.get(0);
        boolean mkv = options.format() == VideoEncodingOptions.Format.MKV;
        if (!audio.path("codec_name").asText().equals(mkv ? "pcm_s16le"
                : "aac") || readIntegerField(audio, "start_pts") != 0) {
            throw new IOException("Staged audio codec or clock origin differs from contract");
        }
        if (mkv) {
            long[] samples = {0};
            scanFrames(staged, options, "a:0", "nb_samples", "staged-output audio frame scan", frame ->
                    samples[0] = Math.addExact(samples[0], readIntegerField(frame, "nb_samples")));
            if (samples[0] != expectedSamples) throw new IOException("Staged PCM sample count differs from requested interval");
        } else {
            // MP4 audio duration is represented by its track time base, not always by a sample clock.
            String[] time = audio.path("time_base").asText().split("/", -1);
            if (time.length != 2) throw new IOException("Missing audio time base");
            BigInteger sampleScale = new BigInteger(time[0]).multiply(BigInteger.valueOf(audioRate));
            BigInteger denominator = new BigInteger(time[1]);
            BigInteger error = BigInteger.valueOf(readIntegerField(audio, "duration_ts")).multiply(sampleScale)
                    .subtract(BigInteger.valueOf(expectedSamples).multiply(denominator)).abs();
            if (sampleScale.signum() <= 0 || denominator.signum() <= 0 || error.compareTo(sampleScale) > 0) {
                throw new IOException("Staged AAC presentation duration differs from requested interval");
            }
        }
    }

}
