package mosaic.video;

import java.awt.image.BufferedImage;
import java.util.*;
import java.util.function.Function;
import mosaic.color.Oklab;
import mosaic.geometry.GeometryRefiner;
import mosaic.image.ImageSampling;
import mosaic.material.*;
import mosaic.model.*;
import mosaic.render.MosaicRenderer;

/** Sequential, memory-only source-frame coordinator. Not thread-safe. Each successful frame commits
 * one private snapshot; a failed frame leaves the last successful state intact. A callback receives
 * a detached raster and must return a valid design; its own external side effects cannot be rolled back. */
public final class VideoMosaicProcessor {
    /** Optional generator for initial and explicitly regenerated geometry. */
    private final Function<BufferedImage, MosaicDesign> generator;
    /** Optional detached initial design, used anew on reset. */
    private final MosaicDesign initial;
    /** Immutable session settings. */
    private final VideoOptions options;
    /** Prepared immutable palette matcher, if requested. */
    private final MaterialColorMatcher matcher;
    /** Current committed frame state; null before first successful frame. */
    private State state;

    /** Only current state is retained, never an entire frame history.
     * @param design actual sampled representatives and selected material assignments
     * @param protectedAssignments original explicit overrides (palette authorization may rematch materials)
     * @param display temporal representative state, separate from the true sample
     * @param timestamp last successful source presentation time in seconds
     * @param regenerationTime timestamp of last geometry generation
     * @param epoch identity continuity counter within this session
     * @param cursor rotating candidate offset
     * @param adaptation bounded elapsed-time candidate evidence and cooldown state
     */
    private record State(MosaicDesign design, Map<Integer, PieceAssignment> protectedAssignments,
            Map<Integer, RepresentativeColor> display, double timestamp, double regenerationTime,
            long epoch, long cursor, AdaptationHistory adaptation) {}

    /** Creates a generator-backed session.
     * @param generator initial/full-regeneration callback using existing generators
     * @param options explicit session controls
     */
    public VideoMosaicProcessor(Function<BufferedImage, MosaicDesign> generator, VideoOptions options) {
        this(Objects.requireNonNull(generator), null, options);
    }

    /** Creates a retained or adaptive session from a caller-owned design snapshot.
     * @param initial initial design; assignments are copied
     * @param options controls without independent or periodic regeneration
     * @throws IllegalArgumentException if regeneration requires a generator
     */
    public VideoMosaicProcessor(MosaicDesign initial, VideoOptions options) {
        this(null, copyDesign(Objects.requireNonNull(initial)), options);
        if (options.mode() == VideoOptions.Mode.INDEPENDENT || options.regenerationSeconds() != 0) {
            throw new IllegalArgumentException("Regeneration requires a generator callback");
        }
    }

    /** Initializes immutable configuration and leaves temporal state empty.
     * @param generator optional callback
     * @param initial optional detached design
     * @param options explicit controls
     */
    private VideoMosaicProcessor(Function<BufferedImage, MosaicDesign> generator, MosaicDesign initial, VideoOptions options) {
        this.generator = generator;
        this.initial = initial;
        this.options = Objects.requireNonNull(options);
        matcher = options.palette() == null ? null : new MaterialColorMatcher(options.palette());
    }

    /** Clears all committed session history. Caller-owned images and designs are not modified. */
    public void reset() { state = null; }

    /** Returns an independent snapshot of the latest true sampled design, never temporal display substitutes.
     * @return detached current design
     * @throws IllegalStateException before the first successful frame
     */
    public MosaicDesign getCurrentDesign() {
        if (state == null) throw new IllegalStateException("No successful frame");
        return copyDesign(state.design());
    }

    /** Identifies continuity of piece IDs; full regeneration increments this value.
     * @return epoch zero before first frame, otherwise positive epoch
     */
    public long getIdentityEpoch() { return state == null ? 0 : state.epoch(); }

    /** Returns immutable configuration for application preflight.
     * @return session options
     */
    public VideoOptions options() { return options; }

    /** Reports whether the processor can explicitly regenerate rather than reuse caller geometry.
     * @return true when a generator callback was supplied
     */
    public boolean canRegenerate() { return generator != null; }

    /** Processes one actual source frame and atomically commits on successful rendering.
     * @param frame original source image, not modified
     * @param elapsedSeconds nonnegative finite presentation time; strictly increasing only in history-dependent modes
     * @return freshly rendered display image, owned by caller
     * @throws IllegalArgumentException for invalid time, dimensions or raster budget
     * @see <a href="../../../../README.md#videomosaicprocessorprocessframe">Developer tutorial: source-frame transaction</a>
     */
    public BufferedImage processFrame(BufferedImage frame, double elapsedSeconds) {
        return processFrame(frame, elapsedSeconds, false);
    }

    /** Processes a source frame, optionally starting a new artistic geometry epoch. A request never
     * resets the session counter or changes the source presentation time.
     * @param frame caller-owned source image
     * @param elapsedSeconds nonnegative finite source time
     * @param regenerateNow explicitly request full regeneration on this source frame
     * @return newly rendered image
     * @throws IllegalArgumentException if regeneration is requested without a generator or time is invalid
     */
    public BufferedImage processFrame(BufferedImage frame, double elapsedSeconds, boolean regenerateNow) {
        Objects.requireNonNull(frame, "frame");
        if (regenerateNow && generator == null) throw new IllegalArgumentException("Scene regeneration requires a generator callback");
        boolean historyDependent = options.mode() != VideoOptions.Mode.INDEPENDENT;
        if (!Double.isFinite(elapsedSeconds) || elapsedSeconds < 0) {
            throw new IllegalArgumentException("Source timestamp must be finite and nonnegative");
        }
        if (historyDependent && state != null && elapsedSeconds <= state.timestamp()) {
            throw new IllegalArgumentException("History-dependent source timestamps must be strictly increasing");
        }
        validatePixelBudget(frame.getWidth(), frame.getHeight());
        if (historyDependent && state != null) state.design().sourceTransformation().validateSource(frame);
        boolean regenerate = regenerateNow || state == null || options.mode() == VideoOptions.Mode.INDEPENDENT
                || options.regenerationSeconds() > 0 && elapsedSeconds - state.regenerationTime() >= options.regenerationSeconds();
        MosaicDesign base = regenerate ? (generator == null ? copyDesign(initial)
                : copyDesign(Objects.requireNonNull(generator.apply(copyImage(frame)), "generated design"))) : state.design();
        base.sourceTransformation().validateSource(frame);
        if (options.mode() == VideoOptions.Mode.ADAPTIVE && !(base.geometry() instanceof PieceGeometry)) {
            throw new IllegalArgumentException("Adaptive mode requires explicit shared-boundary geometry");
        }
        var protectedAssignments = regenerate ? captureOverrides(base) : state.protectedAssignments();
        MosaicGeometry geometry = base.geometry();
        long cursor = regenerate ? 0 : state.cursor();
        AdaptationHistory adaptation = AdaptationHistory.empty();
        if (!regenerate && options.mode() == VideoOptions.Mode.ADAPTIVE) {
            var result = adaptGeometry(frame, base, protectedAssignments, elapsedSeconds);
            geometry = result.geometry();
            cursor = result.cursor();
            adaptation = result.history();
        }
        var changed = regenerate || !(base.geometry() instanceof PieceGeometry before) || !(geometry instanceof PieceGeometry after)
                ? Set.<Integer>of() : GeometryRefiner.findChangedPieceIds(after, before);
        // Retired identities do not carry temporal history or override entries into the new partition.
        var activeProtections = new TreeMap<Integer, PieceAssignment>();
        for (int id : geometry.pieceIds().toArray()) {
            activeProtections.put(id, protectedAssignments.getOrDefault(id, PieceAssignment.sampled(null)));
        }
        var actual = ImageSampling.sampleDesign(frame, geometry, base.sourceTransformation());
        var selected = new TreeMap<Integer, PieceAssignment>();
        var displayAssignments = new TreeMap<Integer, PieceAssignment>();
        var displays = new TreeMap<Integer, RepresentativeColor>();
        double blend = regenerate || options.colorTimeConstantSeconds() == 0 ? 1
                : -Math.expm1(-(elapsedSeconds - state.timestamp()) / options.colorTimeConstantSeconds());
        for (var entry : actual.getAssignments().entrySet()) {
            int id = entry.getKey();
            var sample = entry.getValue().representativeColor();
            var original = activeProtections.get(id);
            var previous = regenerate || changed.contains(id) ? null : state.design().getAssignment(id);
            var assignment = selectAssignment(sample, original, previous);
            selected.put(id, assignment);
            boolean temporalDisplay = options.colorTimeConstantSeconds() > 0
                    && assignment.manualArgb() == null && assignment.material() == null;
            var display = !temporalDisplay || previous == null ? sample
                    : smoothRepresentativeColor(state.display().get(id), sample, blend);
            if (temporalDisplay && display != null) displays.put(id, display);
            displayAssignments.put(id, assignment.withRepresentativeColor(display));
        }
        actual.setAssignments(selected);
        int width = options.rendering().width();
        var domain = geometry.domain();
        long height = Math.max(1, Math.round((double) width * domain.height() / domain.width()));
        validatePixelBudget(width, height);
        var displayDesign = new MosaicDesign(geometry, base.sourceTransformation(), displayAssignments);
        BufferedImage result = MosaicRenderer.render(displayDesign, options.rendering());
        if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException("Source frame canceled before commit");
        state = new State(actual, Collections.unmodifiableMap(activeProtections), displays, elapsedSeconds,
                regenerate ? elapsedSeconds : state.regenerationTime(), regenerate ? Math.incrementExact(getIdentityEpoch()) : state.epoch(), cursor, adaptation);
        return result;
    }

    /** Captures only original overrides, not duplicate representative samples. Conflicting material
     * definitions are rejected even if explicit rematching would otherwise discard one definition.
     * @param base newly initialized or regenerated design
     * @return immutable complete assignment map without representative samples
     */
    private Map<Integer, PieceAssignment> captureOverrides(MosaicDesign base) {
        var overrides = new TreeMap<Integer, PieceAssignment>();
        var definitions = new ArrayList<MosaicMaterial>();
        if (options.palette() != null) definitions.addAll(options.palette().materials());
        base.getAssignments().forEach((id, assignment) -> {
            assignment.assignedMaterial().ifPresent(definitions::add);
            overrides.put(id, assignment.withRepresentativeColor(null));
        });
        MaterialCatalog.validateDefinitions(definitions);
        return Collections.unmodifiableMap(overrides);
    }

    /** Retains explicit overrides or matches the true current sample to the fixed palette.
     * @param sample current true sample, possibly absent or invisible
     * @param original original explicit assignment
     * @param previous prior selected assignment for an unchanged piece, or null
     * @return current true representative and selected override
     * @see <a href="../../../../README.md#videomosaicprocessorselectassignment">Developer tutorial: material hysteresis</a>
     */
    private PieceAssignment selectAssignment(RepresentativeColor sample, PieceAssignment original, PieceAssignment previous) {
        var assignment = original.withRepresentativeColor(sample);
        if (matcher == null || assignment.manualArgb() != null) return assignment;
        if (sample == null || sample.color() == null) return previous == null ? assignment
                : previous.withRepresentativeColor(sample);
        MosaicMaterial nearest = matcher.findNearestMaterial(sample);
        MosaicMaterial old = previous == null ? null : previous.material();
        if (options.materialSwitchMargin() > 0 && old != null && options.palette().materials().contains(old)) {
            double improvement = sample.color().squaredDistance(Oklab.fromArgb(old.argb()))
                    - sample.color().squaredDistance(Oklab.fromArgb(nearest.argb()));
            if (improvement <= options.materialSwitchMargin()) nearest = old;
        }
        return assignment.withMaterial(nearest);
    }

    /** Exponentially mixes visible color moments and opacity; absent samples initialize/reset state.
     * @param previous previous temporal display representative, possibly null
     * @param current current true sample, possibly null
     * @param blend elapsed-time interpolation weight in [0,1]
     * @return temporal display representative, independent of actual sample
     * @see <a href="../../../../README.md#videomosaicprocessorsmoothrepresentativecolor">Developer tutorial: elapsed-time color smoothing</a>
     */
    private static RepresentativeColor smoothRepresentativeColor(RepresentativeColor previous,
            RepresentativeColor current, double blend) {
        if (previous == null || current == null || blend == 1) return current;
        double oldWeight = (1 - blend) * previous.opacity(), newWeight = blend * current.opacity();
        double opacity = oldWeight + newWeight;
        if (opacity == 0) return new RepresentativeColor(null, 0);
        if (oldWeight == 0) return new RepresentativeColor(current.color(), opacity);
        if (newWeight == 0) return new RepresentativeColor(previous.color(), opacity);
        double fraction = newWeight / opacity;
        Oklab a = previous.color(), b = current.color();
        return new RepresentativeColor(new Oklab(Math.fma(fraction, b.lightness() - a.lightness(), a.lightness()),
                Math.fma(fraction, b.a() - a.a(), a.a()), Math.fma(fraction, b.b() - a.b(), a.b())), opacity);
    }

    /** Evidence retained only for currently observed candidates and active cooldown identities.
     * @param seamSince first qualifying time for each still-observed seam candidate
     * @param exchangeIds identities to retire in the single proposed exchange, empty when absent
     * @param exchangeSince first consecutive qualifying time for the exchange
     * @param lastChange last committed geometry change by active piece ID
     */
    private record AdaptationHistory(Map<Integer, Double> seamSince, Set<Integer> exchangeIds,
            double exchangeSince, Map<Integer, Double> lastChange) {
        /** Creates history for a new geometry epoch.
         * @return empty adaptation history
         */
        static AdaptationHistory empty() { return new AdaptationHistory(Map.of(), Set.of(), 0, Map.of()); }
    }

    /** Result of one private frame-local adaptation transaction.
     * @param geometry validated partition
     * @param cursor next candidate window
     * @param history bounded state for the next successful source frame
     */
    private record AdaptationResult(PieceGeometry geometry, long cursor, AdaptationHistory history) {}

    /** Checks consecutive elapsed-time evidence on the existing round-robin seam proposals and
     * optionally one supported cleanup/recovery exchange. The candidate window is held while
     * evidence is pending, so skipped windows do not masquerade as sustained evidence. An accepted
     * edit clears pending evidence conservatively; cooldown applies to all changed active pieces.
     * @param image current source frame
     * @param base last committed design
     * @param originalOverrides explicit initial assignments, not automatically selected materials
     * @param timestamp current source presentation seconds
     * @return validated candidate and detached next history
     * @see <a href="../../../../README.md#videomosaicprocessoradaptgeometry">Developer tutorial: temporal geometry evidence</a>
     */
    private AdaptationResult adaptGeometry(BufferedImage image, MosaicDesign base,
            Map<Integer, PieceAssignment> originalOverrides, double timestamp) {
        var previous = state.adaptation();
        var pending = new TreeMap<Integer, Double>();
        var cooldown = new TreeMap<Integer, Double>();
        previous.lastChange().forEach((id, last) -> {
            if (timestamp - last < options.cooldownSeconds()) cooldown.put(id, last);
        });
        var initial = (PieceGeometry) base.geometry();
        var seamOverrides = new TreeMap<Integer, PieceAssignment>();
        originalOverrides.forEach((id, assignment) -> seamOverrides.put(id,
                options.palette() != null && assignment.manualArgb() == null ? assignment.withoutOverride() : assignment));
        var adaptationBase = new MosaicDesign(initial, base.sourceTransformation(), seamOverrides);
        var reshaped = (PieceGeometry) GeometryRefiner.adaptSeams(image, adaptationBase, state.cursor(), options.seamAttempts(),
                options.minimumRelativeGain(), options.palette(), (before, after) -> {
                    var affected = GeometryRefiner.findChangedPieceIds(before, after);
                    if (affected.stream().anyMatch(cooldown::containsKey)) return false;
                    // adaptSeams changes exactly one existing boundary without moving its endpoints.
                    int seamId = before.boundaries().keySet().stream().filter(id ->
                            !before.boundaries().get(id).equals(after.boundaries().get(id))).findFirst().orElseThrow();
                    double since = previous.seamSince().getOrDefault(seamId, timestamp);
                    if (timestamp - since < options.persistenceSeconds()) {
                        pending.put(seamId, since);
                        return false;
                    }
                    if (options.cooldownSeconds() > 0) affected.forEach(id -> cooldown.put(id, timestamp));
                    return true;
                });
        boolean seamChanged = reshaped != initial;
        if (seamChanged) pending.clear();
        long cursor = pending.isEmpty() ? Math.addExact(state.cursor(), options.seamAttempts()) : state.cursor();
        PieceGeometry geometry = reshaped;
        Set<Integer> exchangeIds = Set.of();
        double exchangeSince = timestamp;
        if (options.exchangePieces()) {
            var exchangeBase = new MosaicDesign(reshaped, base.sourceTransformation(), originalOverrides);
            var exchange = GeometryRefiner.adaptExchange(image, exchangeBase, options.minimumRelativeGain(), options.palette(), cooldown.keySet(), options.seamAttempts());
            if (exchange != reshaped) {
                var retired = new TreeSet<>(reshaped.pieces().keySet());
                retired.removeAll(exchange.pieces().keySet());
                exchangeSince = !seamChanged && retired.equals(previous.exchangeIds()) ? previous.exchangeSince() : timestamp;
                if (timestamp - exchangeSince >= options.persistenceSeconds()) {
                    geometry = exchange;
                    if (options.cooldownSeconds() > 0) {
                        GeometryRefiner.findChangedPieceIds(exchange, reshaped).forEach(id -> cooldown.put(id, timestamp));
                    }
                    pending.clear();
                } else exchangeIds = Collections.unmodifiableSet(retired);
            }
        }
        cooldown.keySet().retainAll(geometry.pieces().keySet());
        return new AdaptationResult(geometry, cursor, new AdaptationHistory(Map.copyOf(pending), exchangeIds,
                exchangeSince, Map.copyOf(cooldown)));
    }

    /** Rejects excessive dimensions before allocating the corresponding raster.
     * @param width raster width
     * @param height raster height
     * @see <a href="../../../../README.md#videomosaicprocessorvalidatepixelbudget">Developer tutorial: VideoMosaicProcessor.validatePixelBudget</a>
     */
    private void validatePixelBudget(long width, long height) {
        if (width < 1 || height < 1 || width > Integer.MAX_VALUE || height > Integer.MAX_VALUE
                || width * height > Math.min(options.maxFramePixels(), Integer.MAX_VALUE)) {
            throw new IllegalArgumentException("Frame exceeds pixel budget");
        }
    }

    /** Copies mutable assignment state, sharing only immutable geometry and values.
     * @param design design to snapshot
     * @return detached design
     */
    private static MosaicDesign copyDesign(MosaicDesign design) {
        return new MosaicDesign(design.geometry(), design.sourceTransformation(), design.getAssignments());
    }

    /** Protects a caller-owned raster from a generator callback.
     * @param image source frame
     * @return independent straight-alpha image
     */
    private static BufferedImage copyImage(BufferedImage image) {
        int w = image.getWidth(), h = image.getHeight();
        var copy = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        copy.setRGB(0, 0, w, h, image.getRGB(0, 0, w, h, null, 0, w), 0, w);
        return copy;
    }
}
