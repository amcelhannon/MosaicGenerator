package mosaic.app;

import java.io.PrintStream;
import java.util.*;
import java.util.function.Function;

/** Shared guided console parsing, following Glitch Lab's retrying default-prompt convention.
 * Neither the scanner nor the output stream is owned by this resource.
 */
final class ConsoleInput {
    /** Caller-owned input scanner. */
    private final Scanner scanner;
    /** Caller-owned console output. */
    private final PrintStream output;

    /** Creates one console session.
     * @param scanner input lines
     * @param output destination for prompts
     */
    ConsoleInput(Scanner scanner, PrintStream output) { this.scanner = scanner; this.output = output; }

    /** Reads text, substituting a displayed default on blank input.
     * @param label prompt
     * @param fallback default text
     * @return trimmed answer
     * @see <a href="../../../../README.md#consoleinputreadtext">Developer tutorial: ConsoleInput.readText</a>
     */
    String readText(String label, String fallback) {
        output.print(label + " [" + fallback + "]: ");
        output.flush();
        String answer = scanner.nextLine().strip();
        return answer.isEmpty() ? fallback : answer;
    }

    /** Reads a bounded integer.
     * @param label prompt
     * @param fallback default
     * @param minimum inclusive lower bound
     * @param maximum inclusive upper bound
     * @return validated value
     * @see <a href="../../../../README.md#consoleinputreadinteger">Developer tutorial: ConsoleInput.readInteger</a>
     */
    int readInteger(String label, int fallback, int minimum, int maximum) {
        return readValidatedAnswer(label, Integer.toString(fallback), answer -> {
            int value = Integer.parseInt(answer);
            if (value < minimum || value > maximum) throw new IllegalArgumentException("Expected " + minimum + " through " + maximum);
            return value;
        });
    }

    /** Reads a bounded finite decimal.
     * @param label prompt
     * @param fallback default
     * @param minimum inclusive lower bound
     * @param maximum inclusive upper bound
     * @return validated value
     * @see <a href="../../../../README.md#consoleinputreaddecimal">Developer tutorial: ConsoleInput.readDecimal</a>
     */
    double readDecimal(String label, double fallback, double minimum, double maximum) {
        return readValidatedAnswer(label, Double.toString(fallback), answer -> {
            double value = Double.parseDouble(answer);
            if (!Double.isFinite(value) || value < minimum || value > maximum) throw new IllegalArgumentException("Expected a finite value from " + minimum + " through " + maximum);
            return value;
        });
    }

    /** Reads an explicit yes/no choice, rejecting other text.
     * @param label prompt
     * @param fallback default choice
     * @return parsed choice
     * @see <a href="../../../../README.md#consoleinputreadyesno">Developer tutorial: ConsoleInput.readYesNo</a>
     */
    boolean readYesNo(String label, boolean fallback) {
        return readValidatedAnswer(label + " (y/n)", fallback ? "y" : "n",
                answer -> switch (answer.toLowerCase(Locale.ROOT)) {
            case "y", "yes" -> true;
            case "n", "no" -> false;
            default -> throw new IllegalArgumentException("Enter yes or no");
        });
    }

    /** Displays a numbered menu and returns its zero-based selection.
     * @param label prompt
     * @param choices nonempty ordered choices
     * @return selected index
     * @see <a href="../../../../README.md#consoleinputchooseoption">Developer tutorial: ConsoleInput.chooseOption</a>
     */
    int chooseOption(String label, List<String> choices) {
        if (choices.isEmpty()) throw new IllegalArgumentException("No available choices for " + label);
        for (int i = 0; i < choices.size(); i++) output.println((i + 1) + ". " + choices.get(i));
        return readInteger(label, 1, 1, choices.size()) - 1;
    }

    /** Repeats invalid scalar answers while allowing EOF to terminate the session.
     * @param label prompt
     * @param fallback default answer
     * @param parser validated conversion
     * @param <T> answer type
     * @return accepted value
     * @see <a href="../../../../README.md#consoleinputreadvalidatedanswer">Developer tutorial: ConsoleInput.readValidatedAnswer</a>
     */
    private <T> T readValidatedAnswer(String label, String fallback, Function<String, T> parser) {
        while (true) {
            try { return parser.apply(readText(label, fallback)); }
            catch (IllegalArgumentException invalid) { output.println("Invalid answer: " + invalid.getMessage()); }
        }
    }
}
