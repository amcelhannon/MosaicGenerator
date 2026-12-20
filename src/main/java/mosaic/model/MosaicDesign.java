package mosaic.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import mosaic.material.MaterialCatalog;
import mosaic.material.MosaicMaterial;

/** Immutable geometry and source mapping with caller-controlled, mutable assignments.
 * Not thread-safe: externally synchronize shared use. Assignment snapshots never change.
 * Identity equality is deliberate: a design has mutable assignments. Compare geometry and assignment
 * snapshots explicitly when testing content equality.
 */
public final class MosaicDesign {
    /** Validated immutable geometry, shared without a copy. */
    private final MosaicGeometry geometry;
    /** Immutable mapping back to caller-owned source pixels. */
    private final SourceTransformation sourceTransformation;
    /** Complete mutable internal map, never exposed directly. */
    private final Map<Integer, PieceAssignment> assignments = new TreeMap<>();

    /** Creates a design whose reference domain covers an untransformed source.
     * @param geometry validated immutable geometry; shared without copying
     * @param assignments complete mapping from piece IDs to non-null assignments; copied on construction
     */
    public MosaicDesign(MosaicGeometry geometry, Map<Integer, PieceAssignment> assignments) {
        this(geometry, SourceTransformation.identity(geometry.domain()), assignments);
    }

    /** Creates a design with an explicit original-source mapping and complete assignments.
     * @param geometry validated immutable geometry; shared without copying
     * @param sourceTransformation immutable original-image mapping with the same reference domain as geometry
     * @param assignments complete mapping from piece IDs to non-null assignments; copied on construction
     */
    public MosaicDesign(MosaicGeometry geometry, SourceTransformation sourceTransformation,
                        Map<Integer, PieceAssignment> assignments) {
        this.geometry = Objects.requireNonNull(geometry, "geometry");
        this.sourceTransformation = Objects.requireNonNull(sourceTransformation, "sourceTransformation");
        if (!geometry.domain().equals(sourceTransformation.domain())) {
            throw new IllegalArgumentException("Source mapping domain mismatch");
        }
        setAssignments(assignments);
    }

    /** Returns the immutable geometry snapshot.
     * @return immutable geometry shared by the design
     */
    public MosaicGeometry geometry() { return geometry; }

    /** Returns the immutable transformation that maps reference pixel edges back to
     * the corresponding positions in the original source crop.
     * @return immutable original-source mapping
     * @see <a href="../../../../README.md#mosaicdesignsourcetransformation">Developer tutorial: source mapping</a>
     */
    public SourceTransformation sourceTransformation() { return sourceTransformation; }

    /** Returns a detached, unmodifiable, ID-ordered snapshot of all assignments.
     * @return detached, unmodifiable snapshot in ascending piece ID order
     */
    public Map<Integer, PieceAssignment> getAssignments() {
        return Collections.unmodifiableMap(new TreeMap<>(assignments));
    }

    /** Returns the assignment for a known piece, including explicitly unassigned material.
     * @param pieceId positive identity of a piece in this geometry
     * @return immutable assignment for the specified piece ID
     * @throws IllegalArgumentException if the geometry has no piece with this ID
     */
    public PieceAssignment getAssignment(int pieceId) {
        PieceAssignment assignment = assignments.get(pieceId);
        if (assignment == null) throw new IllegalArgumentException("Unknown piece " + pieceId);
        return assignment;
    }

    /** Replaces one known piece's assignment without allowing removal or null assignments.
     * An incoming material definition must agree with all current occurrences of its identity,
     * including the assignment being replaced.
     * @param pieceId positive identity of a piece in this geometry
     * @param assignment non-null replacement for the known piece
     * @throws IllegalArgumentException for an unknown piece, null assignment or conflicting material definition
     */
    public void setAssignment(int pieceId, PieceAssignment assignment) {
        getAssignment(pieceId);
        if (assignment == null) throw new IllegalArgumentException("Null assignment");
        if (assignment.material() != null) {
            for (PieceAssignment previous : assignments.values()) {
                if (assignment.material().hasSameIdentity(previous.material()) && !assignment.material().equals(previous.material())) {
                    throw new IllegalArgumentException("Conflicting material definition: " + assignment.material().id());
                }
            }
        }
        assignments.put(pieceId, assignment);
    }

    /** Validates a detached complete replacement before changing any assignment. On argument-validation
     * failure the prior map is retained. All definitions in the old and new maps must agree for
     * shared identities, even if every old occurrence is being replaced. This is not a concurrent
     * publication guarantee.
     * @param replacement complete replacement mapping, validated before publication
     * @throws IllegalArgumentException for incomplete assignments or conflicting material definitions
     * @see <a href="../../../../README.md#mosaicdesignsetassignments">Developer tutorial: validated assignment publication</a>
     */
    public void setAssignments(Map<Integer, PieceAssignment> replacement) {
        Map<Integer, PieceAssignment> copy = new TreeMap<>(replacement);
        if (copy.size() != geometry.pieceCount()) throw new IllegalArgumentException("Assignment count mismatch");
        geometry.pieceIds().forEach(id -> {
            if (copy.get(id) == null) throw new IllegalArgumentException("Missing assignment for piece " + id);
        });
        var definitions = new ArrayList<MosaicMaterial>();
        assignments.values().forEach(assignment -> assignment.assignedMaterial().ifPresent(definitions::add));
        copy.values().forEach(assignment -> assignment.assignedMaterial().ifPresent(definitions::add));
        MaterialCatalog.validateDefinitions(definitions);
        assignments.clear();
        assignments.putAll(copy);
    }

    /** Retrieves the current display color for a known piece.
     * @param pieceId positive identity of a piece in this geometry
     * @return explicit override display color when present, otherwise encoded representative or transparent black
     */
    public int displayArgb(int pieceId) { return getAssignment(pieceId).displayArgb(); }
}
