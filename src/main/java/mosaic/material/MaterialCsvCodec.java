package mosaic.material;

import java.util.*;
import java.util.regex.Pattern;
import mosaic.color.ARGB;

/** Memory-only catalog CSV. Canonical schema is id,name,product_code,argb; the namespace is supplied
 * explicitly by the caller. The historical semicolon schema is an explicit import format. */
public final class MaterialCsvCodec {
    /** Canonical fields, with eight hexadecimal digits for straight-alpha ARGB. */
    private static final List<String> HEADER = List.of("id", "name", "product_code", "argb");
    /** Historical input schema from the supplied MosaicGenerator_vFinal catalog files. */
    private static final List<String> HISTORICAL_HEADER = List.of("Color Name", "Color Number", "Hex", "RGB");
    /** Historical RGB field, independently parsed and checked against the hex field. */
    private static final Pattern RGB = Pattern.compile("(?i)rgb\\s*\\(\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*,\\s*(\\d{1,3})\\s*\\)");
    /** Utility class. */
    private MaterialCsvCodec() {}

    /** Reads canonical CSV under an explicit identity namespace.
     * @param catalogId stable caller-managed catalog namespace
     * @param csv CSV text; quoted fields may include delimiters, quotes and newlines
     * @return immutable catalog, possibly empty for header-only input
     * @throws IllegalArgumentException for malformed CSV, bad fields or duplicate IDs
     */
    public static MaterialCatalog decode(String catalogId, String csv) {
        return decodeRows(catalogId, parseRows(csv, ','), false);
    }

    /** Imports the historical name/number/hex/RGB format without coalescing repeated codes or names.
     * IDs are assigned by data-row position, so reordering a historical file constitutes a different catalog version.
     * @param catalogId namespace identifying this particular version of the historical data
     * @param csv semicolon-separated historical text
     * @return immutable catalog
     * @throws IllegalArgumentException for malformed fields or inconsistent RGB and hex values
     */
    public static MaterialCatalog decodeHistorical(String catalogId, String csv) {
        return decodeRows(catalogId, parseRows(csv, ';'), true);
    }

    /** Writes canonical CSV in local-ID order. Preserve the catalog namespace separately when storing it.
     * @param catalog catalog to encode
     * @return text including header and newline-terminated rows
     */
    public static String encode(MaterialCatalog catalog) {
        StringBuilder result = new StringBuilder(String.join(",", HEADER)).append('\n');
        for (MosaicMaterial material : catalog.materials()) {
            result.append(quote(material.id())).append(',').append(quote(material.displayName())).append(',')
                    .append(quote(material.productCode() == null ? "" : material.productCode())).append(',')
                    .append(String.format(Locale.ROOT, "#%08X", material.argb())).append('\n');
        }
        return result.toString();
    }

    /** Converts parsed records to named swatches and delegates identity validation to MaterialCatalog.
     * @param catalogId stable namespace
     * @param rows complete parsed records
     * @param historical whether rows use the original semicolon schema
     * @return immutable catalog
     * @throws IllegalArgumentException for invalid headers, row shapes or values
     * @see <a href="../../../../README.md#materialcsvcodecdecoderows">Developer tutorial: schema and historical identities</a>
     */
    private static MaterialCatalog decodeRows(String catalogId, List<List<String>> rows, boolean historical) {
        if (rows.isEmpty() || !rows.getFirst().equals(historical ? HISTORICAL_HEADER : HEADER)) {
            throw new IllegalArgumentException("Unexpected material CSV header");
        }
        List<MosaicMaterial> materials = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            if (row.size() != HEADER.size()) throw new IllegalArgumentException("Expected four fields at record " + (i + 1));
            try {
                if (historical) {
                    int argb = parseHex(row.get(2).strip(), false);
                    var rgb = RGB.matcher(row.get(3).strip());
                    if (!rgb.matches() || argb != ARGB.pack(ARGB.MAX_CHANNEL, Integer.parseInt(rgb.group(1)),
                            Integer.parseInt(rgb.group(2)), Integer.parseInt(rgb.group(3)))) {
                        throw new IllegalArgumentException("Hex and RGB disagree");
                    }
                    materials.add(new MosaicMaterial(catalogId, "row-" + i, row.get(0), row.get(1), argb));
                } else {
                    materials.add(new MosaicMaterial(catalogId, row.get(0), row.get(1),
                            row.get(2).isEmpty() ? null : row.get(2), parseHex(row.get(3), true)));
                }
            } catch (IllegalArgumentException invalid) {
                throw new IllegalArgumentException("Invalid material CSV record " + (i + 1) + ": " + invalid.getMessage(), invalid);
            }
        }
        return new MaterialCatalog(catalogId, materials);
    }

    /** Parses a complete packed color, adding opaque alpha only for the historical six-digit format.
     * @param text hash-prefixed hexadecimal value
     * @param includesAlpha whether eight digits are required
     * @return packed ARGB
     * @throws IllegalArgumentException for malformed hex
     */
    private static int parseHex(String text, boolean includesAlpha) {
        if (!text.matches(includesAlpha ? "#[0-9a-fA-F]{8}" : "#[0-9a-fA-F]{6}")) throw new IllegalArgumentException("Invalid hexadecimal swatch");
        int value = (int) Long.parseLong(text.substring(1), 16);
        return includesAlpha ? value : ARGB.pack(ARGB.MAX_CHANNEL, ARGB.red(value), ARGB.green(value), ARGB.blue(value));
    }

    /** Quotes a field, doubling embedded quote characters.
     * @param field non-null field text
     * @return escaped CSV field
     */
    private static String quote(String field) { return '"' + field.replace("\"", "\"\"") + '"'; }

    /** Parses delimited records with strict quote placement, escaped quotes and CR/LF line endings.
     * Blank physical records are skipped; a quoted empty field remains a real field.
     * @param csv input text, optional initial Unicode BOM
     * @param delimiter comma or semicolon
     * @return parsed field lists
     * @throws IllegalArgumentException for misplaced or unterminated quotes
     * @see <a href="../../../../README.md#materialcsvcodecparserows">Developer tutorial: parseRows</a>
     */
    private static List<List<String>> parseRows(String csv, char delimiter) {
        List<List<String>> rows = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false, closedQuote = false, started = false;
        int start = csv.startsWith("\ufeff") ? 1 : 0;
        for (int i = start; i <= csv.length(); i++) {
            boolean end = i == csv.length();
            char ch = end ? '\n' : csv.charAt(i);
            if (quoted) {
                if (end) throw new IllegalArgumentException("Unterminated CSV quote");
                if (ch == '"') {
                    if (i + 1 < csv.length() && csv.charAt(i + 1) == '"') { field.append('"'); i++; }
                    else { quoted = false; closedQuote = true; }
                } else field.append(ch);
                continue;
            }
            if (ch == delimiter || ch == '\n' || ch == '\r') {
                if (started || !fields.isEmpty() || ch == delimiter) fields.add(field.toString());
                field.setLength(0);
                started = closedQuote = false;
                if (ch != delimiter) {
                    if (!fields.isEmpty()) rows.add(List.copyOf(fields));
                    fields.clear();
                    if (ch == '\r' && i + 1 < csv.length() && csv.charAt(i + 1) == '\n') i++;
                } else started = true; // Preserve an empty field after the final delimiter.
            } else if (closedQuote) throw new IllegalArgumentException("Unexpected character after CSV quote");
            else if (ch == '"') {
                if (field.length() != 0) throw new IllegalArgumentException("Quote inside unquoted CSV field");
                quoted = started = true;
            } else {
                field.append(ch);
                started = true;
            }
        }
        return rows;
    }
}
