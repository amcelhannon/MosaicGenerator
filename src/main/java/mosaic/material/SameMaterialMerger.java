package mosaic.material;

import java.awt.image.BufferedImage;
import java.util.*;
import mosaic.geometry.GeometryAdjacency;
import mosaic.geometry.PieceMerger;
import mosaic.image.ImageSampling;
import mosaic.model.*;

/** Explicitly removes unnecessary cuts between adjacent pieces assigned the same material identity. */
public final class SameMaterialMerger {
    /** Utility class. */
    private SameMaterialMerger() {}

    /** Merges valid adjacent equal-material unions in ascending piece-ID order, retaining the original
     * material and resampling the union from the original raster. Manual and unassigned pieces are not
     * eligible. Implicit tile geometry is never converted or merged. The original design is unchanged.
     * @param image original source raster matching the retained mapping
     * @param original design with complete assignments
     * @param minimumPieces positive lower count bound; no forced removals, including if already below it
     * @return independent design containing all accepted unions
     * @throws IllegalArgumentException for mismatched source, nonpositive minimum or conflicting material definitions
     * @see <a href="../../../../README.md#samematerialmergermerge">Developer tutorial: same-material merge</a>
     */
    public static MosaicDesign merge(BufferedImage image, MosaicDesign original, int minimumPieces) {
        original.sourceTransformation().validateSource(image);
        if (minimumPieces <= 0) throw new IllegalArgumentException("Minimum piece count must be positive");
        Map<Integer, PieceAssignment> assignments = new TreeMap<>(original.getAssignments());
        if (!(original.geometry() instanceof PieceGeometry geometry)) {
            return new MosaicDesign(original.geometry(), original.sourceTransformation(), assignments);
        }
        while (geometry.pieceCount() > minimumPieces) {
            PieceGeometry before = geometry;
            var adjacency = new GeometryAdjacency(geometry);
            search: for (int first : geometry.pieces().keySet()) {
                MosaicMaterial material = assignments.get(first).material();
                if (material == null) continue;
                for (int second : adjacency.getNeighborPieceIds(first)) {
                    if (second <= first || !material.hasSameIdentity(assignments.get(second).material())) continue;
                    if (!material.equals(assignments.get(second).material())) throw new IllegalArgumentException("Conflicting material definition");
                    PieceGeometry candidate;
                    try { candidate = PieceMerger.mergePieces(geometry, first, second); }
                    catch (IllegalArgumentException invalidUnion) { continue; }
                    int newId = candidate.highestPieceId();
                    var sample = ImageSampling.collectPieceStatistics(image, candidate, original.sourceTransformation(), newId)
                            .calculateRepresentativeColor();
                    assignments.remove(first);
                    assignments.remove(second);
                    assignments.put(newId, PieceAssignment.sampled(sample).withMaterial(material));
                    geometry = candidate;
                    break search; // A new union changes adjacency, so rebuild before the next search.
                }
            }
            if (before == geometry) break;
        }
        return new MosaicDesign(geometry, original.sourceTransformation(), assignments);
    }
}
