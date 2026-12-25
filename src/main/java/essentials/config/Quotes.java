package essentials.config;

import essentials.storage.SafeFiles;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;
import org.yaml.snakeyaml.DumperOptions.ScalarStyle;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.events.Event;
import org.yaml.snakeyaml.events.MappingStartEvent;
import org.yaml.snakeyaml.events.NodeEvent;
import org.yaml.snakeyaml.events.ScalarEvent;
import org.yaml.snakeyaml.events.SequenceStartEvent;
import org.yaml.snakeyaml.nodes.NodeId;
import org.yaml.snakeyaml.nodes.Tag;
import org.yaml.snakeyaml.resolver.Resolver;

/**
 * Writes the texts of a YAML file between double quotes, the way of every bundled file. Numbers, true/false
 * and the names of the options stay without quotes, and nothing else in the file changes.
 */
public final class Quotes {

    /** Folders with files that the admin edits; the one of the data is not one of them. */
    private static final List<String> FOLDERS = List.of("comandos", "sistemas", "personalizados",
            "commands", "systems", "custom", "kits", "warps");
    /** Its texts may have "\nl": between double quotes that is a line break and an "l", which it also accepts. */
    private static final List<String> ANNOUNCEMENTS = List.of("anuncios.yml", "announcements.yml");
    private static final Pattern COMMENT = Pattern.compile("#[^\n]*");
    /** A quoted text in a comment, not an apostrophe in the middle of a word. */
    private static final Pattern IN_COMMENT = Pattern.compile("(?<![\\p{L}\\p{N}'\"])'([^'\"\n]*)'(?![\\p{L}\\p{N}'])");

    private Quotes() {
    }

    /** Updates the files of the server. One that is not valid, or would not read the same, is left as it is. */
    public static void update(File dataFolder, Logger logger) {
        List<Path> files = new ArrayList<>();
        Path root = dataFolder.toPath();
        if (Files.exists(root.resolve("config.yml"))) {
            files.add(root.resolve("config.yml"));
        }
        for (String folder : FOLDERS) {
            if (!Files.isDirectory(root.resolve(folder))) {
                continue;
            }
            try (Stream<Path> found = Files.walk(root.resolve(folder))) {
                found.filter(file -> file.toString().endsWith(".yml")).forEach(files::add);
            } catch (IOException | UncheckedIOException exception) {
                logger.warn(Language.of("Não foi possível ler a pasta {}.", "Could not read the folder {}."), folder, exception);
            }
        }
        int changed = 0;
        for (Path file : files) {
            try {
                boolean breaks = ANNOUNCEMENTS.contains(file.getFileName().toString());
                String text = Files.readString(file);
                String updated = standardize(text, breaks);
                if (updated.equals(text)) {
                    continue;
                }
                if (!same(text, updated, breaks)) {
                    logger.warn(Language.of("{}: as aspas ficaram como estavam.", "{}: the quotes were left as they are."), root.relativize(file));
                    continue;
                }
                SafeFiles.write(file, updated);
                changed++;
            } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
                // Whoever uses the file reports what is wrong with it.
                logger.warn(Language.of("{}: as aspas ficaram como estavam ({}).", "{}: the quotes were left as they are ({})."), root.relativize(file),
                        exception.getClass().getSimpleName());
            }
        }
        if (changed > 0) {
            logger.info(Language.of("Textos agora entre aspas duplas em {} arquivos, com os mesmos valores.",
                    "Texts now between double quotes in {} files, with the same values."), changed);
        }
    }

    /** @throws RuntimeException when the text is not valid YAML */
    public static String standardize(String text) {
        return standardize(text, false);
    }

    private static String standardize(String text, boolean breaks) {
        String mark = text.startsWith("\uFEFF") ? "\uFEFF" : "";
        String body = text.substring(mark.length());
        Resolver resolver = new Resolver();
        StringBuilder result = new StringBuilder(mark);
        // For each open level, whether what comes next is the name of an option; empty for a list.
        Deque<boolean[]> levels = new ArrayDeque<>();
        int copied = 0;
        // The marks count code points, and the text may have emoji.
        int points = 0;
        int chars = 0;
        for (Event event : new Yaml(new LoaderOptions()).parse(new StringReader(body))) {
            if (event.is(Event.ID.MappingEnd) || event.is(Event.ID.SequenceEnd)) {
                levels.pop();
                continue;
            }
            if (!(event instanceof NodeEvent)) {
                continue;
            }
            boolean name = false;
            boolean[] level = levels.peek();
            if (level != null && level.length > 0) {
                name = level[0];
                level[0] = !name;
            }
            if (event instanceof MappingStartEvent) {
                levels.push(new boolean[] {true});
            } else if (event instanceof SequenceStartEvent) {
                levels.push(new boolean[0]);
            } else if (event instanceof ScalarEvent scalar) {
                int start = body.offsetByCodePoints(chars, scalar.getStartMark().getIndex() - points);
                int end = body.offsetByCodePoints(start, scalar.getEndMark().getIndex() - scalar.getStartMark().getIndex());
                points = scalar.getEndMark().getIndex();
                chars = end;
                result.append(comments(body.substring(copied, start)));
                String written = body.substring(start, end);
                result.append(!name && replaceable(scalar, resolver) ? quote(scalar.getValue(), breaks) : written);
                copied = end;
            }
        }
        return result.append(comments(body.substring(copied))).toString();
    }

    private static boolean replaceable(ScalarEvent scalar, Resolver resolver) {
        String value = scalar.getValue();
        if (scalar.getAnchor() != null || scalar.getTag() != null
                || value.chars().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\t')) {
            return false;
        }
        // The items of a kit in the text format are full of double quotes.
        if (value.startsWith("{") && value.contains("\"")) {
            return false;
        }
        return scalar.getScalarStyle() == ScalarStyle.SINGLE_QUOTED || scalar.getScalarStyle() == ScalarStyle.PLAIN
                && Tag.STR.equals(resolver.resolve(NodeId.scalar, value, true));
    }

    private static String quote(String value, boolean breaks) {
        String escaped = value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\t", "\\t");
        return '"' + (breaks ? escaped.replace("\\\\nl", "\\nl") : escaped) + '"';
    }

    /** What is between two values: outside them, a "#" always starts a comment. */
    private static String comments(String between) {
        if (between.indexOf('#') < 0) {
            return between;
        }
        return COMMENT.matcher(between).replaceAll(comment -> Matcher.quoteReplacement(
                IN_COMMENT.matcher(comment.group()).replaceAll("\"$1\"")));
    }

    private static boolean same(String before, String after, boolean breaks) throws InvalidConfigurationException {
        return Objects.equals(values(before, breaks), values(after, breaks));
    }

    private static Object values(String text, boolean breaks) throws InvalidConfigurationException {
        // Also what the server itself accepts, not only plain YAML.
        new YamlConfiguration().loadFromString(text);
        Object all = new Yaml(new SafeConstructor(new LoaderOptions())).load(text);
        return breaks ? String.valueOf(all).replace("\\nl", "\nl") : all;
    }
}
