package mosaic.serialization;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import mosaic.geometry.GeometryAdjacency;
import mosaic.geometry.PieceSplitter;
import mosaic.model.*;
import org.w3c.dom.*;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Memory-only editing interchange for MosaicGenerator's own SVG subset, not arbitrary SVG art.
 * SVG 2 chapter 9 defines the absolute M/L/Q/C path commands used here. The existing geometry
 * and original-source mapping are the authoritative editing base. See docs/PERSISTENCE_FORMATS.md.
 */
public final class MosaicSvgCodec {
    /** SVG namespace specified by W3C SVG 2. */
    private static final String SVG_NAMESPACE = "http://www.w3.org/2000/svg";
    /** Version of the editing contract, independent of the JSON schema version. */
    private static final String EDIT_VERSION = "1";
    /** Decimal subset of SVG 2 section 9.3.9 number grammar; tokens require whitespace separators. */
    private static final Pattern DECIMAL = Pattern.compile("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?");
    /** Root attributes allowed by this own-format contract; transformations and CSS are not supported. */
    private static final Set<String> ROOT_ATTRIBUTES = Set.of("xmlns", "data-mosaic-version", "data-base", "viewBox", "width", "height", "fill", "stroke", "stroke-width");

    /** Utility class. */
    private MosaicSvgCodec() {}

    /** Exports each authoritative boundary exactly once in normalized design coordinates.
     * An implicit tile grid is exported as an unchanged-only grid path.
     * @param design original editable design, retained by the caller for import
     * @return own-format SVG cutting-outline document
     * @see <a href="../../../../README.md#mosaicsvgcodecencodedesign">Developer tutorial: shared-boundary SVG export</a>
     */
    public static String encodeDesign(MosaicDesign design) {
        MosaicGeometry geometry = design.geometry();
        DesignDomain domain = geometry.domain();
        StringBuilder svg = new StringBuilder("<svg xmlns=\"").append(SVG_NAMESPACE)
                .append("\" data-mosaic-version=\"").append(EDIT_VERSION)
                .append("\" data-base=\"").append(calculateBaseFingerprint(design))
                .append("\" viewBox=\"").append(formatViewBox(domain))
                .append("\" width=\"").append(domain.width()).append("\" height=\"").append(domain.height())
                .append("\" fill=\"none\" stroke=\"black\" stroke-width=\"")
                // One reference pixel in the normalized geometry coordinate system, for preview only.
                .append(1.0 / domain.coordinateScale()).append("\">\n");
        switch (geometry) {
            case TileGrid grid -> svg.append("  <path data-grid=\"true\" d=\"").append(encodeGridPath(grid)).append(
                    "\"/>\n");
            case PieceGeometry pieces -> {
                for (Boundary boundary : pieces.boundaries().values()) {
                    svg.append("  <path data-boundary-id=\"").append(boundary.id()).append("\" d=\"")
                            .append(encodeBoundaryPath(pieces, boundary)).append("\"/>\n");
                }
            }
        }
        return svg.append("</svg>\n").toString();
    }

    /** Imports an edit against the explicitly supplied original design. The original is never mutated.
     * Supports fixed-endpoint interior seam reshaping and one new cut per existing piece, between
     * existing outer-loop vertices. Unchanged pieces retain assignments; surviving changed pieces
     * lose their sample but retain explicit overrides; newly split children receive no assignments.
     * @param svg own-format SVG, retaining every original boundary path
     * @param original design from which the document was exported, or a lossless native restoration of it
     * @return independent validated design incorporating the supported edits
     * @throws IllegalArgumentException for unsupported XML/SVG, a mismatched base or invalid geometry
     * @see <a href="../../../../README.md#mosaicsvgcodecdecodedesign">Developer tutorial: transactional SVG import</a>
     */
    public static MosaicDesign decodeDesign(String svg, MosaicDesign original) {
        Objects.requireNonNull(original, "original");
        Element root = parseRoot(svg);
        requireAttributes(root, ROOT_ATTRIBUTES);
        DesignDomain domain = original.geometry().domain();
        if (!SVG_NAMESPACE.equals(root.getNamespaceURI()) || !"svg".equals(root.getTagName())
                || !EDIT_VERSION.equals(root.getAttribute("data-mosaic-version"))
                || !calculateBaseFingerprint(original).equals(root.getAttribute("data-base"))
                || !formatViewBox(domain).equals(root.getAttribute("viewBox"))
                || !Integer.toString(domain.width()).equals(root.getAttribute("width"))
                || !Integer.toString(domain.height()).equals(root.getAttribute("height"))
                || !"none".equals(root.getAttribute("fill")) || !"black".equals(root.getAttribute("stroke"))
                || !Double.toString(1.0 / domain.coordinateScale()).equals(root.getAttribute("stroke-width"))) {
            throw new IllegalArgumentException("Unsupported SVG root or mismatched editing base");
        }
        List<Element> paths = childElements(root);
        if (original.geometry() instanceof TileGrid grid) {
            if (paths.size() != 1) throw new IllegalArgumentException("Implicit grids cannot be edited through SVG");
            Element path = paths.getFirst();
            requireAttributes(path, Set.of("data-grid", "d"));
            if (!"true".equals(path.getAttribute("data-grid")) || !encodeGridPath(grid).equals(path.getAttribute(
                    "d"))) {
                throw new IllegalArgumentException("Implicit grid path was modified");
            }
            return new MosaicDesign(grid, original.sourceTransformation(), original.getAssignments());
        }
        try {
            return importPieceGeometry((PieceGeometry) original.geometry(), original, paths);
        } catch (ArithmeticException exhausted) {
            throw new IllegalArgumentException("SVG cut exceeds identity capacity", exhausted);
        }
    }

    /** Parses all path replacements before publishing a validated snapshot. New cuts reuse PieceSplitter.
     * @param base original explicit geometry
     * @param original original design and assignments
     * @param paths validated direct SVG path elements
     * @return independent edited design
     * @throws IllegalArgumentException for missing, repeated, unsupported or invalid cuts and seams
     * @see <a href="../../../../README.md#mosaicsvgcodecimportpiecegeometry">Developer tutorial: topology and assignment invalidation</a>
     */
    private static MosaicDesign importPieceGeometry(PieceGeometry base, MosaicDesign original, List<Element> paths) {
        Map<Integer, Boundary> boundaries = new TreeMap<>();
        Map<Integer, Element> cuts = new TreeMap<>();
        Set<Integer> affected = new HashSet<>();
        var adjacency = new GeometryAdjacency(base);
        for (Element path : paths) {
            if (path.hasAttribute("data-boundary-id")) {
                requireAttributes(path, Set.of("data-boundary-id", "d"));
                int id = readPositiveId(path, "data-boundary-id");
                Boundary previous = base.boundaries().get(id);
                if (previous == null) throw new IllegalArgumentException("Unknown boundary: " + id);
                Boundary replacement = parseBoundary(path.getAttribute("d"), base, id, previous.startVertexId(), previous.endVertexId());
                if (boundaries.putIfAbsent(id, replacement) != null) throw new IllegalArgumentException("Duplicate boundary: " + id);
                if (!previous.equals(replacement)) {
                    List<Integer> owners = adjacency.getIncidentPieceIds(id);
                    if (owners.size() != 2) throw new IllegalArgumentException("Domain boundaries cannot be edited: " + id);
                    affected.addAll(owners);
                }
            } else {
                requireAttributes(path, Set.of("data-cut-piece", "data-start-vertex", "data-end-vertex", "d"));
                int id = readPositiveId(path, "data-cut-piece");
                if (!base.pieces().containsKey(id) || cuts.putIfAbsent(id, path) != null) {
                    throw new IllegalArgumentException("Unknown or repeated cut target: " + id);
                }
            }
        }
        if (!boundaries.keySet().equals(base.boundaries().keySet())) throw new IllegalArgumentException("Missing original boundaries");
        // Coupled seam changes are validated together, never via an exposed intermediate partition.
        PieceGeometry geometry = boundaries.equals(base.boundaries()) ? base : new PieceGeometry(base.domain(), base.vertices(), boundaries,
                base.pieces(), base.highestPieceId(), base.highestBoundaryId());
        for (var entry : cuts.entrySet()) {
            Element path = entry.getValue();
            int start = readPositiveId(path, "data-start-vertex"), end = readPositiveId(path, "data-end-vertex");
            Boundary cut = parseBoundary(path.getAttribute("d"), geometry, Math.incrementExact(geometry.highestBoundaryId()), start, end);
            geometry = PieceSplitter.splitPiece(geometry, entry.getKey(), start, end, cut.segments(), cut.joins());
        }
        Map<Integer, PieceAssignment> previousAssignments = original.getAssignments();
        Map<Integer, PieceAssignment> assignments = new TreeMap<>();
        for (int id : geometry.pieces().keySet()) {
            PieceAssignment previous = previousAssignments.get(id);
            assignments.put(id, previous == null ? PieceAssignment.sampled(null)
                    : affected.contains(id) ? previous.withRepresentativeColor(null) : previous);
        }
        return new MosaicDesign(geometry, original.sourceTransformation(), assignments);
    }

    /** Creates the fixed normalized design view box.
     * @param domain reference design dimensions
     * @return exact exported viewBox attribute value
     * @see <a href="../../../../README.md#mosaicsvgcodecformatviewbox">Developer tutorial: MosaicSvgCodec.formatViewBox</a>
     */
    private static String formatViewBox(DesignDomain domain) {
        return "0 0 " + domain.geometryWidth() + " " + domain.geometryHeight();
    }

    /** Binds an edit to the baseline topology, numerical coordinates, counters and source mapping.
     * Record strings are deterministic for these version-one records and their sorted immutable maps;
     * this is a mismatch guard, not authentication or a durable cross-version hash standard.
     * @param design baseline design; assignments intentionally excluded
     * @return lowercase SHA-256 digest
     * @see <a href="../../../../README.md#mosaicsvgcodeccalculatebasefingerprint">Developer tutorial: editing base identity</a>
     */
    private static String calculateBaseFingerprint(MosaicDesign design) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            digest.update(design.geometry().toString().getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            return HexFormat.of().formatHex(digest.digest(design.sourceTransformation().toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("Required SHA-256 provider unavailable", impossible);
        }
    }

    /** Emits each grid line once, including domain perimeter lines.
     * @param grid implicit square grid
     * @return read-only path data with multiple subpaths
     * @see <a href="../../../../README.md#mosaicsvgcodecencodegridpath">Developer tutorial: MosaicSvgCodec.encodeGridPath</a>
     */
    private static String encodeGridPath(TileGrid grid) {
        StringBuilder path = new StringBuilder();
        DesignDomain domain = grid.domain();
        for (long column = 0; column <= grid.columns(); column++) {
            double x = (double) Math.min((long) domain.width(), column * grid.tileSize()) / domain.coordinateScale();
            appendPoint(path, "M", new Point(x, 0));
            appendPoint(path, "L", new Point(x, domain.geometryHeight()));
        }
        for (long row = 0; row <= grid.rows(); row++) {
            double y = (double) Math.min((long) domain.height(), row * grid.tileSize()) / domain.coordinateScale();
            appendPoint(path, "M", new Point(0, y));
            appendPoint(path, "L", new Point(domain.geometryWidth(), y));
        }
        return path.toString();
    }

    /** Encodes a seam in stored forward order using SVG 2 absolute path commands.
     * @param geometry authoritative endpoint coordinates
     * @param boundary shared seam
     * @return one open subpath, explicitly returning to the start for a closed seam
     * @see <a href="../../../../README.md#mosaicsvgcodecencodeboundarypath">Developer tutorial: shared seam path encoding</a>
     */
    private static String encodeBoundaryPath(PieceGeometry geometry, Boundary boundary) {
        StringBuilder path = new StringBuilder();
        appendPoint(path, "M", geometry.vertices().get(boundary.startVertexId()).point());
        for (int index = 0; index < boundary.segments().size(); index++) {
            Point end = index < boundary.joins().size() ? boundary.joins().get(index) : geometry.vertices().get(boundary.endVertexId()).point();
            switch (boundary.segments().get(index)) {
                case CurveSegment.Line ignored -> appendPoint(path, "L", end);
                case CurveSegment.Quadratic q -> {
                    appendPoint(path, "Q", q.control());
                    appendPoint(path, "", end);
                }
                case CurveSegment.Cubic c -> {
                    appendPoint(path, "C", c.firstControl());
                    appendPoint(path, "", c.secondControl());
                    appendPoint(path, "", end);
                }
            }
        }
        return path.toString();
    }

    /** Appends one decimal coordinate pair and optional command with explicit whitespace separators.
     * @param path destination buffer
     * @param command path command, or empty for additional coordinates of the same command
     * @param point finite point in geometry units
     */
    private static void appendPoint(StringBuilder path, String command, Point point) {
        if (!path.isEmpty()) path.append(' ');
        if (!command.isEmpty()) path.append(command).append(' ');
        path.append(point.x()).append(' ').append(point.y());
    }

    /** Parses the intentionally narrow path syntax and verifies that authoritative endpoints did not move.
     * @param path whitespace-separated absolute M/L/Q/C path data
     * @param geometry authoritative vertices
     * @param id seam identity
     * @param startVertexId existing start vertex
     * @param endVertexId existing end vertex
     * @return candidate shared boundary, not independently validated topology
     * @throws IllegalArgumentException for unsupported commands, malformed coordinates or endpoint changes
     * @see <a href="../../../../README.md#mosaicsvgcodecparseboundary">Developer tutorial: path parsing and endpoint ownership</a>
     */
    private static Boundary parseBoundary(String path, PieceGeometry geometry, int id, int startVertexId, int endVertexId) {
        Vertex start = geometry.vertices().get(startVertexId), end = geometry.vertices().get(endVertexId);
        if (start == null || end == null) throw new IllegalArgumentException("Unknown path endpoint");
        List<String> tokens = Arrays.asList(path.strip().split("\\s+"));
        Iterator<String> reader = tokens.iterator();
        if (!reader.hasNext() || !"M".equals(reader.next()) || !readPoint(reader).equals(start.point())) {
            throw new IllegalArgumentException("Path must start at its authoritative vertex: " + id);
        }
        List<CurveSegment> segments = new ArrayList<>();
        List<Point> ends = new ArrayList<>();
        while (reader.hasNext()) {
            CurveSegment segment = switch (reader.next()) {
                case "L" -> new CurveSegment.Line();
                case "Q" -> new CurveSegment.Quadratic(readPoint(reader));
                case "C" -> new CurveSegment.Cubic(readPoint(reader), readPoint(reader));
                default -> throw new IllegalArgumentException("Unsupported SVG path command");
            };
            segments.add(segment);
            ends.add(readPoint(reader));
        }
        if (ends.isEmpty() || !ends.removeLast().equals(end.point())) {
            throw new IllegalArgumentException("Path must end at its authoritative vertex: " + id);
        }
        return new Boundary(id, startVertexId, endVertexId, segments, ends);
    }

    /** Reads a finite coordinate pair from consecutive tokens.
     * @param tokens remaining path tokens
     * @return point in geometry units
     * @throws IllegalArgumentException for missing or malformed decimal coordinates
     */
    private static Point readPoint(Iterator<String> tokens) {
        return new Point(readNumber(tokens), readNumber(tokens));
    }

    /** Reads one SVG decimal token; rejects Java-specific numeric syntaxes.
     * @param tokens remaining path tokens
     * @return parsed double
     * @throws IllegalArgumentException for missing or malformed coordinates
     */
    private static double readNumber(Iterator<String> tokens) {
        if (!tokens.hasNext()) throw new IllegalArgumentException("Missing path coordinate");
        String token = tokens.next();
        if (!DECIMAL.matcher(token).matches()) throw new IllegalArgumentException("Invalid path coordinate: " + token);
        return Double.parseDouble(token);
    }

    /** Parses XML using JAXP secure processing and prohibits DTDs, external resources and XInclude.
     * @param svg in-memory XML document
     * @return document root element
     * @throws IllegalArgumentException for invalid or unsupported XML
     * @see <a href="../../../../README.md#mosaicsvgcodecparseroot">Developer tutorial: secure XML parsing</a>
     */
    private static Element parseRoot(String svg) {
        try {
            // Oracle Java 21 JAXP Security Guide: use secure processing plus explicit external-access denial.
            DocumentBuilderFactory factory = DocumentBuilderFactory.newDefaultInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
            Document document = builder.parse(new InputSource(new StringReader(svg)));
            for (Node node = document.getFirstChild(); node != null; node = node.getNextSibling()) {
                if (node.getNodeType() != Node.ELEMENT_NODE && node.getNodeType() != Node.COMMENT_NODE) {
                    throw new IllegalArgumentException("Unsupported XML document construct");
                }
            }
            return document.getDocumentElement();
        } catch (ParserConfigurationException failure) {
            throw new IllegalStateException("Secure XML parser unavailable", failure);
        } catch (SAXException | IOException failure) {
            throw new IllegalArgumentException("Invalid SVG XML", failure);
        }
    }

    /** Requires the exact allowlist of own-format attributes; no transforms, links or scripts.
     * @param element XML element
     * @param expected required attribute names
     * @throws IllegalArgumentException for missing or unsupported attributes
     */
    private static void requireAttributes(Element element, Set<String> expected) {
        NamedNodeMap attributes = element.getAttributes();
        if (attributes.getLength() != expected.size()) throw new IllegalArgumentException("Unsupported SVG attributes");
        for (String name : expected) if (!element.hasAttribute(name)) throw new IllegalArgumentException("Missing SVG attribute: " + name);
    }

    /** Reads direct path children only, excluding comments and formatting whitespace.
     * @param root SVG root
     * @return ordered path elements
     * @throws IllegalArgumentException for nested content, foreign elements or processing instructions
     */
    private static List<Element> childElements(Element root) {
        List<Element> result = new ArrayList<>();
        for (Node child = root.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child.getNodeType() == Node.COMMENT_NODE || child.getNodeType() == Node.TEXT_NODE && child.getTextContent().isBlank()) continue;
            if (!(child instanceof Element element) || !SVG_NAMESPACE.equals(element.getNamespaceURI())
                    || !"path".equals(element.getTagName()) || element.hasChildNodes()) {
                throw new IllegalArgumentException("Only empty direct SVG path elements are supported");
            }
            result.add(element);
        }
        return result;
    }

    /** Reads a positive integer identity from a required attribute.
     * @param element path element
     * @param attribute identity attribute name
     * @return positive identity
     * @throws IllegalArgumentException for missing, noninteger or nonpositive identity
     * @see <a href="../../../../README.md#mosaicsvgcodecreadpositiveid">Developer tutorial: MosaicSvgCodec.readPositiveId</a>
     */
    private static int readPositiveId(Element element, String attribute) {
        int id = Integer.parseInt(element.getAttribute(attribute));
        if (id <= 0) throw new IllegalArgumentException("Nonpositive SVG identity: " + attribute);
        return id;
    }
}
