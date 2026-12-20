package mosaic.geometry;

import java.util.*;
import mosaic.model.*;

/** Derived adjacency for one geometry snapshot; never an independently editable topology. */
public final class GeometryAdjacency {
    /** Boundary ID to incident piece IDs, populated in piece ID order. */
    private final Map<Integer, List<Integer>> incidentPieces = new TreeMap<>();
    /** Vertex ID to incident boundary IDs, populated in boundary ID order. */
    private final Map<Integer, List<Integer>> incidentBoundaries = new TreeMap<>();
    /** Piece ID to unique edge-adjacent piece IDs, sorted. */
    private final Map<Integer, Set<Integer>> neighbors = new TreeMap<>();

    /** Derives the index from authoritative loops and boundary endpoints.
     * @param geometry geometry snapshot defining piece IDs, domain and topology
     */
    public GeometryAdjacency(PieceGeometry geometry) {
        for (Piece piece : geometry.pieces().values()) {
            neighbors.put(piece.id(), new TreeSet<>());
            for (var loop : piece.loops()) for (var reference : loop) {
                incidentPieces.computeIfAbsent(reference.boundaryId(), id -> new ArrayList<>()).add(piece.id());
            }
        }
        for (Boundary boundary : geometry.boundaries().values()) {
            incidentBoundaries.computeIfAbsent(boundary.startVertexId(), id -> new ArrayList<>()).add(boundary.id());
            if (boundary.startVertexId() != boundary.endVertexId()) {
                incidentBoundaries.computeIfAbsent(boundary.endVertexId(), id -> new ArrayList<>()).add(boundary.id());
            }
        }
        for (var ids : incidentPieces.values()) {
            if (ids.size() == 2) {
                neighbors.get(ids.get(0)).add(ids.get(1));
                neighbors.get(ids.get(1)).add(ids.get(0));
            }
        }
    }

    /** Returns the incident piece IDs in ascending order, or an empty list for an unknown boundary.
     * @param boundaryId positive identity of a shared seam
     * @return immutable sorted incident piece identities, or empty list
     */
    public List<Integer> getIncidentPieceIds(int boundaryId) {
        return List.copyOf(incidentPieces.getOrDefault(boundaryId, List.of()));
    }

    /** Returns the boundary IDs at the specified vertex in ascending order, or an empty list if unknown.
     * @param vertexId identity of an existing topology junction
     * @return immutable sorted incident boundary identities, or empty list
     */
    public List<Integer> getIncidentBoundaryIds(int vertexId) {
        return List.copyOf(incidentBoundaries.getOrDefault(vertexId, List.of()));
    }

    /** Returns the IDs of pieces sharing a boundary, excluding mere point contact; unknown pieces yield an empty list.
     * @param pieceId positive identity of a piece in this geometry
     * @return immutable sorted edge-adjacent piece identities, or empty list
     */
    public List<Integer> getNeighborPieceIds(int pieceId) {
        return List.copyOf(neighbors.getOrDefault(pieceId, Set.of()));
    }
}
