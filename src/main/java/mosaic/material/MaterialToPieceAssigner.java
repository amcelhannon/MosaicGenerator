package mosaic.material;

import java.util.*;
import mosaic.model.MosaicDesign;
import mosaic.model.PieceAssignment;

/** Explicitly matches visible sampled pieces to an immutable catalog without changing geometry or samples. */
public final class MaterialToPieceAssigner {
    /** Counts the outcomes of one atomic assignment operation.
     * @param assigned visible sampled pieces matched (including rematches)
     * @param manual preserved manual overrides
     * @param absent preserved absent samples without manual overrides
     * @param transparent preserved transparent samples without manual overrides
     */
    public record Result(int assigned, int manual, int absent, int transparent) {}
    /** Utility class. */
    private MaterialToPieceAssigner() {}

    /** Replaces materials on visible sampled, nonmanual pieces. Invisible/absent samples retain their
     * previous assignments, including any explicit material. Empty catalogs are allowed only when no
     * eligible sample exists. All matching and validation completes before the design is changed.
     * All incoming and existing material definitions must agree for each identity, even if an
     * existing assignment would otherwise be replaced during this operation.
     * @param design design whose assignments may be replaced; not thread-safe
     * @param catalog eligible material palette
     * @return counts of assigned and skipped pieces
     * @throws IllegalArgumentException for an empty eligible catalog or conflicting material definitions
     * @throws NullPointerException for null arguments
     * @see <a href="../../../../README.md#materialtopieceassignerassignmaterials">Developer tutorial: assignment transaction</a>
     */
    public static Result assignMaterials(MosaicDesign design, MaterialCatalog catalog) {
        Objects.requireNonNull(catalog, "catalog");
        var replacement = new TreeMap<>(design.getAssignments());
        var definitions = new ArrayList<>(catalog.materials());
        replacement.values().forEach(assignment -> assignment.assignedMaterial().ifPresent(definitions::add));
        MaterialCatalog.validateDefinitions(definitions);
        boolean eligible = replacement.values().stream().anyMatch(MaterialToPieceAssigner::isEligible);
        MaterialColorMatcher matcher = eligible ? new MaterialColorMatcher(catalog) : null;
        int assigned = 0, manual = 0, absent = 0, transparent = 0;
        for (var entry : replacement.entrySet()) {
            PieceAssignment assignment = entry.getValue();
            if (assignment.manualArgb() != null) manual++;
            else if (assignment.representativeColor() == null) absent++;
            else if (assignment.representativeColor().color() == null) transparent++;
            else {
                entry.setValue(assignment.withMaterial(matcher.findNearestMaterial(assignment.representativeColor())));
                assigned++;
            }
        }
        design.setAssignments(replacement);
        return new Result(assigned, manual, absent, transparent);
    }

    /** Tests automatic matching eligibility; current material overrides are eligible for explicit rematching.
     * @param assignment current assignment
     * @return true for a visible original sample without a manual override
     */
    static boolean isEligible(PieceAssignment assignment) {
        return assignment.manualArgb() == null && assignment.representativeColor() != null
                && assignment.representativeColor().color() != null;
    }
}
