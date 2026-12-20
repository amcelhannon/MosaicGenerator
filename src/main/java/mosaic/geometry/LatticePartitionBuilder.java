package mosaic.geometry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import mosaic.model.Boundary;
import mosaic.model.BoundaryReference;
import mosaic.model.DesignDomain;
import mosaic.model.Piece;
import mosaic.model.PieceGeometry;
import mosaic.model.Vertex;

/** Converts a discrete label partition to ordinary shared straight cutting boundaries.
 * Labels are construction input only; the returned geometry does not retain the lattice. */
public final class LatticePartitionBuilder {
    /** Sentinel for the exterior, distinct from every permitted cell label. */
    private static final int EXTERIOR = -1;
    /** Reference domain and label-lattice dimensions. */
    private final DesignDomain domain, lattice;
    /** Read-only for the duration of construction; not retained in the resulting geometry. */
    private final int[] labels;
    /** Stable shared vertex IDs indexed by exact integer grid corners. */
    private final Map<Long, Integer> cornerIds = new HashMap<>();
    /** Candidate authoritative topology, validated on publication. */
    private final Map<Integer, Vertex> vertices = new TreeMap<>();
    /** Candidate shared seams, each stored only once. */
    private final Map<Integer, Boundary> boundaries = new TreeMap<>();
    /** Directed perimeter fragments by original label, ordered for deterministic piece IDs. */
    private final Map<Integer, List<BoundaryReference>> perimeters = new TreeMap<>();

    /** Initializes transient topology construction state.
     * @param domain reference domain
     * @param lattice label-grid dimensions
     * @param labels nonnegative row-major cell labels, unmodified throughout construction
     */
    private LatticePartitionBuilder(DesignDomain domain, DesignDomain lattice, int[] labels) {
        this.domain = domain; this.lattice = lattice; this.labels = labels;
    }

    /** Constructs validated shared boundaries from a rectangular label lattice.
     * Each label must describe one four-connected region without point-only self contacts.
     * @param domain reference domain in which the geometry is published
     * @param lattice label-grid dimensions
     * @param labels nonnegative row-major labels, one per cell; caller must not mutate during generation
     * @return ordinary validated explicit geometry, with no reference to the input labels
     * @throws IllegalArgumentException for wrong label count, negative labels, disconnected or otherwise invalid regions
     * @see <a href="../../../../README.md#latticepartitionbuildercreategeometry">Developer tutorial: vector publication</a>
     */
    public static PieceGeometry createGeometry(DesignDomain domain, DesignDomain lattice, int[] labels) {
        if ((long) lattice.width() * lattice.height() != labels.length) throw new IllegalArgumentException("Label lattice size mismatch");
        for (int label : labels) if (label < 0) throw new IllegalArgumentException("Negative cell label");
        LatticePartitionBuilder builder = new LatticePartitionBuilder(domain, lattice, labels);
        builder.traceSeams(true);
        builder.traceSeams(false);
        Map<Integer, Piece> pieces = new TreeMap<>();
        for (var entry : builder.perimeters.entrySet()) {
            var loops = BoundaryLoops.reconstructLoops(builder.boundaries, entry.getValue());
            int outerIndex = BoundaryLoops.findOuterLoop(builder.vertices, builder.boundaries, loops);
            var outer = loops.remove(outerIndex);
            int id = pieces.size() + 1;
            pieces.put(id, new Piece(id, outer, loops));
        }
        return new PieceGeometry(domain, builder.vertices, builder.boundaries, pieces);
    }

    /** Scans each grid line once, coalescing collinear edges with identical ordered incident labels.
     * A junction necessarily changes that ordered pair, so cannot be erased by coalescing.
     * @param horizontal true for left-to-right seams, false for top-to-bottom seams
     * @see <a href="../../../../README.md#latticepartitionbuildertraceseams">Developer tutorial: shared seam tracing</a>
     */
    private void traceSeams(boolean horizontal) {
        int lines = horizontal ? lattice.height() : lattice.width();
        int length = horizontal ? lattice.width() : lattice.height();
        for (int line = 0; line <= lines; line++) {
            int start = 0;
            while (start < length) {
                int positive = incidentLabel(horizontal, line, start, true);
                int negative = incidentLabel(horizontal, line, start, false);
                int end = start + 1;
                // Exact label-pair equality preserves T-junctions and four-way junctions.
                while (end < length && incidentLabel(horizontal, line, end, true) == positive
                        && incidentLabel(horizontal, line, end, false) == negative) end++;
                if (positive != negative) {
                    int from = horizontal ? findOrCreateVertexId(start, line) : findOrCreateVertexId(line, start);
                    int to = horizontal ? findOrCreateVertexId(end, line) : findOrCreateVertexId(line, end);
                    int id = boundaries.size() + 1;
                    boundaries.put(id, Boundary.line(id, from, to));
                    addReference(positive, id, false);
                    addReference(negative, id, true);
                }
                start = end;
            }
        }
    }

    /** Retrieves the region to the right (positive loop direction in image coordinates) or left of a directed seam.
     * @param horizontal seam orientation
     * @param line fixed coordinate of the grid line
     * @param offset coordinate along the grid line
     * @param positive true for the clockwise piece traversal side
     * @return incident nonnegative label or exterior sentinel
     */
    private int incidentLabel(boolean horizontal, int line, int offset, boolean positive) {
        int x = horizontal ? offset : line - (positive ? 1 : 0);
        int y = horizontal ? line - (positive ? 0 : 1) : offset;
        if (x < 0 || x >= lattice.width() || y < 0 || y >= lattice.height()) return EXTERIOR;
        return labels[y * lattice.width() + x];
    }

    /** Reuses the shared vertex ID for a grid corner. On first visit, allocates an ID,
     * converts the corner to geometry units and stores the new vertex.
     * @param x grid corner column
     * @param y grid corner row
     * @return stable vertex identity
     * @see <a href="../../../../README.md#latticepartitionbuilderfindorcreatevertexid">Developer tutorial: grid corner identities</a>
     */
    private int findOrCreateVertexId(int x, int y) {
        long key = ((long) y << Integer.SIZE) | x;
        return cornerIds.computeIfAbsent(key, ignored -> {
            int id = vertices.size() + 1;
            vertices.put(id, new Vertex(id, CoordinateConversion.fromRelativePosition(domain,
                    (double) x / lattice.width(), (double) y / lattice.height())));
            return id;
        });
    }

    /** Records an incident piece's directed use of a shared boundary, excluding the domain exterior.
     * @param label incident region label or exterior sentinel
     * @param boundaryId shared boundary identity
     * @param reversed whether the piece traverses against the stored direction
     */
    private void addReference(int label, int boundaryId, boolean reversed) {
        if (label != EXTERIOR) perimeters.computeIfAbsent(label, ignored -> new ArrayList<>())
                .add(new BoundaryReference(boundaryId, reversed));
    }
}
