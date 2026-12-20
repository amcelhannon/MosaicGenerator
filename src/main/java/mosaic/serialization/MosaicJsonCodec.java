package mosaic.serialization;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import java.util.*;
import java.util.function.ToIntFunction;
import mosaic.material.MosaicMaterial;
import mosaic.model.*;

/** Versioned, memory-only native persistence. JSON syntax follows RFC 8259; Jackson handles
 * parsing and record binding, without polymorphic type resolution or annotations on domain classes.
 * Jackson 2.21 LTS: https://github.com/FasterXML/jackson ; RFC 8259: https://www.rfc-editor.org/rfc/rfc8259 .
 * See docs/PERSISTENCE_FORMATS.md for the version-one contract.
 */
public final class MosaicJsonCodec {
    /** First native schema version; incompatible changes require an explicit new version. */
    private static final int FORMAT_VERSION = 1;
    /** Strict binding to a closed set of record types, without default typing.
     * Version gating and getter policy adapt Glitch Lab's RecipeJsonCodec (final
     * distribution, schema version 2); nullable design fields remain permitted.
     */
    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                    DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                    DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
                    DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS, MapperFeature.AUTO_DETECT_IS_GETTERS)
            .withCoercionConfig(LogicalType.Textual, config -> config
                    .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                    .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail))
            .build();

    /** Utility class. */
    private MosaicJsonCodec() {}

    /** Encodes a complete design snapshot; no source image or external catalog is accessed.
     * @param design validated design, not concurrently modified
     * @return versioned native JSON, retaining round-trip double precision
     * @throws IllegalArgumentException if encoding fails
     * @see <a href="../../../../README.md#mosaicjsoncodecencodedesign">Developer tutorial: native encoding</a>
     */
    public static String encodeDesign(MosaicDesign design) {
        Objects.requireNonNull(design, "design");
        var definitions = new LinkedHashMap<MaterialIdentity, MosaicMaterial>();
        var assignments = new ArrayList<AssignmentData>();
        design.getAssignments().forEach((id, assignment) -> {
            MosaicMaterial material = assignment.material();
            MaterialIdentity identity = material == null ? null : new MaterialIdentity(material.catalogId(), material.id());
            if (identity != null) definitions.putIfAbsent(identity, material);
            assignments.add(new AssignmentData(id, assignment.representativeColor(), assignment.manualArgb(), identity));
        });
        var document = new DesignData(FORMAT_VERSION, encodeGeometry(design.geometry()), design.sourceTransformation(),
                List.copyOf(definitions.values()), assignments);
        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(document);
        } catch (JsonProcessingException failure) {
            throw new IllegalArgumentException("Cannot encode mosaic design", failure);
        }
    }

    /** Decodes and validates a native snapshot before returning any domain design.
     * @param json complete version-one JSON document
     * @return validated independent design with restored assignments
     * @throws IllegalArgumentException for unsupported versions, malformed data or invalid domain objects
     * @see <a href="../../../../README.md#mosaicjsoncodecdecodedesign">Developer tutorial: validated native decoding</a>
     */
    public static MosaicDesign decodeDesign(String json) {
        Objects.requireNonNull(json, "json");
        try {
            // Check the document version before binding any typed schema records.
            JsonNode root = MAPPER.readTree(json);
            if (root == null || !root.isObject()) {
                throw new IllegalArgumentException("Native design must be a JSON object");
            }
            JsonNode version = root.path("version");
            if (!version.isIntegralNumber() || !version.canConvertToInt()
                    || version.intValue() != FORMAT_VERSION) {
                throw new IllegalArgumentException("Unsupported or missing native format version");
            }
            DesignData data = MAPPER.treeToValue(root, DesignData.class);
            MosaicGeometry geometry = decodeGeometry(data.geometry());
            Map<MaterialIdentity, MosaicMaterial> definitions = new HashMap<>();
            for (MosaicMaterial material : data.materials()) {
                var key = new MaterialIdentity(material.catalogId(), material.id());
                if (definitions.putIfAbsent(key, material) != null) throw new IllegalArgumentException("Duplicate material identity: " + key);
            }
            Map<Integer, PieceAssignment> assignments = new TreeMap<>();
            Set<MaterialIdentity> used = new HashSet<>();
            for (AssignmentData assignment : data.assignments()) {
                MosaicMaterial material = null;
                if (assignment.material() != null) {
                    material = definitions.get(assignment.material());
                    if (material == null) throw new IllegalArgumentException("Unknown material reference: " + assignment.material());
                    used.add(assignment.material());
                }
                if (assignments.putIfAbsent(assignment.pieceId(), new PieceAssignment(assignment.sample(), assignment.manualArgb(), material)) != null) {
                    throw new IllegalArgumentException("Duplicate assignment: " + assignment.pieceId());
                }
            }
            if (!used.equals(definitions.keySet())) throw new IllegalArgumentException("Unreferenced material definitions");
            return new MosaicDesign(geometry, data.source(), assignments);
        } catch (JsonProcessingException | NullPointerException | ArithmeticException failure) {
            throw new IllegalArgumentException("Invalid native mosaic document", failure);
        }
    }

    /** Projects explicit or implicit geometry into the closed version-one record schema.
     * @param geometry domain geometry
     * @return serialization-only representation
     */
    private static GeometryData encodeGeometry(MosaicGeometry geometry) {
        return switch (geometry) {
            case TileGrid grid -> new GeometryData("tiles", grid.domain(), grid.tileSize(), null, null, null, null, null);
            case PieceGeometry pieces -> new GeometryData("pieces", pieces.domain(), null, pieces.highestPieceId(), pieces.highestBoundaryId(),
                    List.copyOf(pieces.vertices().values()), pieces.boundaries().values().stream().map(MosaicJsonCodec::encodeBoundary).toList(),
                    List.copyOf(pieces.pieces().values()));
        };
    }

    /** Reconstructs one geometry variant and delegates full validation to its constructor.
     * @param data serialized geometry
     * @return validated geometry
     * @throws IllegalArgumentException for inconsistent variant fields or duplicate identities
     * @see <a href="../../../../README.md#mosaicjsoncodecdecodegeometry">Developer tutorial: explicit geometry reconstruction</a>
     */
    private static MosaicGeometry decodeGeometry(GeometryData data) {
        return switch (data.kind()) {
            case "tiles" -> {
                if (data.tileSize() == null || data.highestPieceId() != null || data.highestBoundaryId() != null
                        || data.vertices() != null || data.boundaries() != null || data.pieces() != null) {
                    throw new IllegalArgumentException("Inconsistent tile geometry fields");
                }
                yield new TileGrid(data.domain(), data.tileSize());
            }
            case "pieces" -> {
                if (data.tileSize() != null || data.highestPieceId() == null || data.highestBoundaryId() == null) {
                    throw new IllegalArgumentException("Inconsistent explicit geometry fields");
                }
                yield new PieceGeometry(data.domain(), indexById(data.vertices(), Vertex::id),
                        indexById(data.boundaries().stream().map(MosaicJsonCodec::decodeBoundary).toList(), Boundary::id),
                        indexById(data.pieces(), Piece::id), data.highestPieceId(), data.highestBoundaryId());
            }
            default -> throw new IllegalArgumentException("Unknown geometry kind: " + data.kind());
        };
    }

    /** Builds an ID-ordered map and rejects duplicate IDs.
     * @param entries decoded records
     * @param identify record identity accessor
     * @param <T> record type
     * @return map of distinct IDs
     * @throws IllegalArgumentException for duplicate IDs
     * @see <a href="../../../../README.md#mosaicjsoncodecindexbyid">Developer tutorial: ID validation</a>
     */
    private static <T> Map<Integer, T> indexById(List<T> entries, ToIntFunction<T> identify) {
        Map<Integer, T> result = new TreeMap<>();
        for (T entry : entries) {
            int id = identify.applyAsInt(entry);
            if (result.putIfAbsent(id, entry) != null) throw new IllegalArgumentException("Duplicate geometry ID: " + id);
        }
        return result;
    }

    /** Encodes the seam's endpoint identities, primitive controls and joins.
     * @param boundary authoritative shared seam
     * @return serialized seam
     * @see <a href="../../../../README.md#mosaicjsoncodecencodeboundary">Developer tutorial: shared primitive serialization</a>
     */
    private static BoundaryData encodeBoundary(Boundary boundary) {
        return new BoundaryData(boundary.id(), boundary.startVertexId(), boundary.endVertexId(),
                boundary.segments().stream().map(segment -> switch (segment) {
                    case CurveSegment.Line ignored -> new SegmentData("line", List.of());
                    case CurveSegment.Quadratic quadratic -> new SegmentData("quadratic", List.of(quadratic.control()));
                    case CurveSegment.Cubic cubic -> new SegmentData("cubic", List.of(cubic.firstControl(), cubic.secondControl()));
                }).toList(), boundary.joins());
    }

    /** Decodes only explicitly named primitives; no class name from the document is instantiated.
     * @param data serialized seam
     * @return domain boundary, subsequently validated in its partition
     * @throws IllegalArgumentException for unknown primitives or incorrect control counts
     * @see <a href="../../../../README.md#mosaicjsoncodecdecodeboundary">Developer tutorial: primitive reconstruction</a>
     */
    private static Boundary decodeBoundary(BoundaryData data) {
        List<CurveSegment> segments = new ArrayList<>();
        for (SegmentData segment : data.segments()) {
            List<Point> controls = segment.controls();
            CurveSegment value = switch (segment.kind()) {
                case "line" -> controls.isEmpty() ? new CurveSegment.Line() : null;
                case "quadratic" -> controls.size() == 1 ? new CurveSegment.Quadratic(controls.getFirst()) : null;
                case "cubic" -> controls.size() == 2 ? new CurveSegment.Cubic(controls.getFirst(), controls.getLast()) : null;
                default -> null;
            };
            if (value == null) throw new IllegalArgumentException("Invalid segment kind or controls: " + segment.kind());
            segments.add(value);
        }
        return new Boundary(data.id(), data.startVertexId(), data.endVertexId(), segments, data.joins());
    }

    /** Native envelope; records here are transient codec data, not domain objects.
     * @param version schema version
     * @param geometry serialized geometry
     * @param source original-source mapping
     * @param materials referenced material definitions, each exactly once
     * @param assignments complete assignment list
     */
    private record DesignData(int version, GeometryData geometry, SourceTransformation source,
                              List<MosaicMaterial> materials, List<AssignmentData> assignments) {}

    /** Closed geometry variants; unused fields are explicitly null.
     * @param kind tiles or pieces
     * @param domain reference dimensions
     * @param tileSize implicit tile side, or null
     * @param highestPieceId explicit piece counter, or null
     * @param highestBoundaryId explicit boundary counter, or null
     * @param vertices explicit vertices, or null
     * @param boundaries explicit seams, or null
     * @param pieces explicit loops, or null
     */
    private record GeometryData(String kind, DesignDomain domain, Integer tileSize, Integer highestPieceId,
                                Integer highestBoundaryId, List<Vertex> vertices, List<BoundaryData> boundaries, List<Piece> pieces) {}

    /** Serialized shared seam.
     * @param id seam identity
     * @param startVertexId authoritative start identity
     * @param endVertexId authoritative end identity
     * @param segments ordered primitives
     * @param joins intermediate endpoints
     */
    private record BoundaryData(int id, int startVertexId, int endVertexId, List<SegmentData> segments, List<Point> joins) {}

    /** Serialized primitive with its exact number of control points.
     * @param kind line, quadratic or cubic
     * @param controls ordered controls
     */
    private record SegmentData(String kind, List<Point> controls) {}

    /** Namespaced reference, independent of color and product code.
     * @param catalogId catalog namespace
     * @param id local material identifier
     */
    private record MaterialIdentity(String catalogId, String id) {}

    /** Assignment preserving absent samples, transparent samples and exclusive overrides.
     * @param pieceId existing piece identity
     * @param sample unquantized sample, or null
     * @param manualArgb explicit color, or null
     * @param material reference to a stored definition, or null
     */
    private record AssignmentData(int pieceId, RepresentativeColor sample, Integer manualArgb, MaterialIdentity material) {}
}
