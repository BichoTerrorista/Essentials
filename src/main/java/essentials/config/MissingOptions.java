package essentials.config;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.nodes.CollectionNode;
import org.yaml.snakeyaml.nodes.MappingNode;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.NodeTuple;
import org.yaml.snakeyaml.nodes.ScalarNode;

/**
 * Adds to a server's file the options of the bundled one that it lacks, each with its comments and
 * beside the options it is next to in the bundled file. Every line the server had stays as it was.
 */
public final class MissingOptions {

    /**
     * @param text  the file with the options added
     * @param added paths of the options added, in the order of the bundled file
     */
    public record Result(String text, List<String> added) {
    }

    /** An option in a file: line numbers, the end exclusive and without trailing blank lines. */
    private record Option(Node value, int line, int end, int column) {
    }

    private final List<String> current;
    private final List<String> bundled;
    private final Set<String> entrySections;
    /** Lines to write before the line of that number. */
    private final Map<Integer, List<String>> insertions = new LinkedHashMap<>();
    private final List<String> added = new ArrayList<>();

    private MissingOptions(List<String> current, List<String> bundled, Set<String> entrySections) {
        this.current = current;
        this.bundled = bundled;
        this.entrySections = entrySections;
    }

    /**
     * @param entrySections sections whose entries the server adds and removes at will: nothing is
     *                      ever put back in them
     */
    public static Result add(String text, String bundledText, Set<String> entrySections) {
        String mark = text.startsWith("\uFEFF") ? "\uFEFF" : "";
        String newline = text.contains("\r\n") ? "\r\n" : "\n";
        String body = text.substring(mark.length()).replace("\r\n", "\n");
        String template = bundledText.replace("\r\n", "\n");
        Node root = compose(body);
        if (root == null) {
            // Nothing but comments: the bundled options go below them.
            root = compose("{}");
        }
        if (!(root instanceof MappingNode mapping) || !(compose(template) instanceof MappingNode wanted)) {
            return new Result(text, List.of());
        }
        MissingOptions work = new MissingOptions(lines(body), lines(template), entrySections);
        if (mapping.getValue().isEmpty()) {
            if (!body.isBlank() && body.contains("{")) {
                return new Result(text, List.of());
            }
            String separator = body.isEmpty() || body.endsWith("\n") ? "" : "\n";
            List<String> all = wanted.getValue().stream().map(MissingOptions::name).toList();
            return new Result(mark + (body + separator + template).replace("\n", newline), all);
        }
        work.compare(mapping, wanted, "", 0);
        return new Result(work.added.isEmpty() ? text : mark + String.join(newline, work.result()), List.copyOf(work.added));
    }

    private static Node compose(String text) {
        return new Yaml(new LoaderOptions()).compose(new StringReader(text));
    }

    private static List<String> lines(String text) {
        return List.of(text.split("\n", -1));
    }

    /** @param first line of the bundled file where the section starts */
    private void compare(MappingNode mine, MappingNode wanted, String path, int first) {
        if (this.entrySections.contains(path) || mine.getFlowStyle() == DumperOptions.FlowStyle.FLOW
                || mine.getValue().isEmpty()) {
            return;
        }
        Map<String, Option> existing = options(mine, this.current);
        List<Map.Entry<String, Option>> options = List.copyOf(options(wanted, this.bundled).entrySet());
        Option previous = null;
        for (int i = 0; i < options.size(); i++) {
            String name = options.get(i).getKey();
            Option option = options.get(i).getValue();
            Option own = existing.get(name);
            String full = path.isEmpty() ? name : path + "." + name;
            if (own != null) {
                previous = own;
                if (own.value() instanceof MappingNode below && option.value() instanceof MappingNode bundledBelow) {
                    compare(below, bundledBelow, full, option.line() + 1);
                }
            } else if (!this.entrySections.contains(full)) {
                int from = i == 0 ? first : options.get(i - 1).getValue().end();
                Option next = options.subList(i + 1, options.size()).stream()
                        .map(later -> existing.get(later.getKey())).filter(Objects::nonNull)
                        .findFirst().orElse(null);
                insert(option, from, path.isEmpty() && i == 0, previous, next, existing.values());
                this.added.add(full);
            }
        }
    }

    /** @param from line of the bundled file where the comments of the option may start */
    private void insert(Option option, int from, boolean first, Option previous, Option next,
            Collection<Option> existing) {
        int start = from;
        if (first) {
            // The comments at the top are about the file, except those right above the option.
            start = commentsAbove(this.bundled, option.line(), from);
        }
        int title = titleEnd(from, option.line());
        int heading = -1;
        if (title >= 0) {
            heading = this.current.indexOf(this.bundled.get(title - 1));
            if (heading >= 0) {
                start = title + 1;
            }
        }
        while (start < option.line() && this.bundled.get(start).isBlank()) {
            start++;
        }
        boolean spaced = option.line() > 0 && start > 0 && this.bundled.get(start - 1).isBlank();

        int shift = existing.iterator().next().column() - option.column();
        // Only outside sections: two sections may have the same comments.
        int left = option.column() == 0 && shift == 0 ? commentsLeft(option, from) : -1;
        if (left >= 0) {
            this.insertions.computeIfAbsent(left, line -> new ArrayList<>())
                    .addAll(this.bundled.subList(option.line(), option.end()));
            return;
        }
        List<String> block = new ArrayList<>();
        for (String line : this.bundled.subList(start, option.end())) {
            block.add(shift(line, shift));
        }

        int at;
        boolean below;
        if (heading >= 0 && headingCloses(heading)) {
            // The server's file has the section, whose first option this is.
            at = heading + 2;
            below = true;
        } else if (previous != null) {
            at = previous.end();
            below = true;
        } else if (next != null) {
            at = commentsAbove(this.current, next.line(), 0);
            below = false;
        } else {
            at = existing.stream().mapToInt(Option::end).max().orElseThrow();
            below = true;
        }
        if (spaced) {
            if (below) {
                block.addFirst("");
            } else {
                block.addLast("");
            }
        }
        this.insertions.computeIfAbsent(at, line -> new ArrayList<>()).addAll(block);
    }

    /** @return the line below the comments of the option, when the server took out only the option; or -1 */
    private int commentsLeft(Option option, int from) {
        List<String> comments = this.bundled.subList(commentsAbove(this.bundled, option.line(), from), option.line());
        int found = comments.isEmpty() ? -1 : Collections.indexOfSubList(this.current, comments);
        int below = found + comments.size();
        return found >= 0 && (below == this.current.size() || this.current.get(below).isBlank()) ? below : -1;
    }

    /** @return the line of the closing "# ===" of a section title between the lines, or -1 */
    private int titleEnd(int from, int to) {
        for (int i = to - 1; i >= from + 2; i--) {
            if (rule(this.bundled.get(i)) && rule(this.bundled.get(i - 2))) {
                return i;
            }
        }
        return -1;
    }

    private boolean headingCloses(int heading) {
        return heading + 1 < this.current.size() && rule(this.current.get(heading + 1));
    }

    private static boolean rule(String line) {
        return line.startsWith("# ====");
    }

    private static int commentsAbove(List<String> lines, int line, int limit) {
        int start = line;
        while (start > limit && lines.get(start - 1).stripLeading().startsWith("#") && !rule(lines.get(start - 1))) {
            start--;
        }
        return start;
    }

    private static String shift(String line, int columns) {
        if (line.isBlank() || columns == 0) {
            return line;
        }
        return columns > 0 ? " ".repeat(columns) + line : line.substring(Math.min(-columns, indent(line)));
    }

    private static int indent(String line) {
        return line.length() - line.stripLeading().length();
    }

    private List<String> result() {
        List<String> all = new ArrayList<>();
        for (int i = 0; i <= this.current.size(); i++) {
            List<String> block = this.insertions.get(i);
            if (block != null) {
                all.addAll(block);
                // Where the file ends without a line break, the next line is not there.
                boolean spaced = block.getFirst().isBlank();
                if (spaced && i < this.current.size() && !this.current.get(i).isBlank()) {
                    all.add("");
                }
            }
            if (i < this.current.size()) {
                all.add(this.current.get(i));
            }
        }
        return all;
    }

    private static Map<String, Option> options(MappingNode mapping, List<String> lines) {
        Map<String, Option> options = new LinkedHashMap<>();
        for (NodeTuple tuple : mapping.getValue()) {
            Node key = tuple.getKeyNode();
            int line = key.getStartMark().getLine();
            int end = Math.max(line, lastLine(tuple.getValueNode())) + 1;
            while (end > line + 1 && lines.get(end - 1).isBlank()) {
                end--;
            }
            options.put(name(tuple), new Option(tuple.getValueNode(), line, end, key.getStartMark().getColumn()));
        }
        return options;
    }

    private static String name(NodeTuple tuple) {
        return tuple.getKeyNode() instanceof ScalarNode scalar ? scalar.getValue() : tuple.getKeyNode().toString();
    }

    /** The parser says that a block ends where the next thing starts, past the comments between them. */
    private static int lastLine(Node node) {
        if (node instanceof CollectionNode<?> collection && collection.getFlowStyle() != DumperOptions.FlowStyle.FLOW) {
            Object last = collection.getValue().isEmpty() ? null : collection.getValue().getLast();
            if (last instanceof NodeTuple tuple) {
                return Math.max(lastLine(tuple.getKeyNode()), lastLine(tuple.getValueNode()));
            }
            return last instanceof Node item ? lastLine(item) : node.getStartMark().getLine();
        }
        int start = node.getStartMark().getLine();
        int end = node.getEndMark().getLine();
        return end > start && node.getEndMark().getColumn() == 0 ? end - 1 : end;
    }
}
