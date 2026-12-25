package essentials.menu;

import essentials.config.Dictionary;
import essentials.config.Language;
import essentials.storage.SafeFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;

/**
 * Gives the menus of the admin the comments of the bundled example, above the same options, and writes the
 * commands of earlier versions in the current format. The order, the texts and the comments between the
 * buttons stay.
 */
final class MenuComments {

    private static final Pattern OPTION = Pattern.compile("([A-Za-z0-9_-]+):.*");
    private static final Pattern BUTTON_COMMAND =
            Pattern.compile("(\\s+(?:left|right)-command:\\s*\")((?:[^\"\\\\]|\\\\.)+)(\"\\s*(?:#.*)?)");
    /** The explanation of earlier versions, when a command without "sudo {player}" was run by the console. */
    private static final Pattern OLD_RULE = Pattern.compile("#.*\"sudo \\{player} /comando\".*o console executa\\.\\s*");
    private static final String NEW_RULE = "# Nos comandos: \"/comando\" = o jogador executa; "
            + "\"console: comando\" = o console executa; \"open: arquivo.yml\" = abre outro menu.";
    private static final String ENGLISH_RULE = "# In the commands: \"/command\" = run by the player; "
            + "\"console: command\" = run by the console; \"open: file.yml\" = opens another menu.";

    /** The comments at the top of the example. */
    private final List<String> header = new ArrayList<>();
    /** The lines above each option of the example. */
    private final Map<String, List<String>> above = new HashMap<>();

    /** What the examples of earlier versions said, with any quotes as double ones. */
    private final Set<String> old;

    private final Dictionary dictionary;

    /**
     * @param example    the menu of the jar as it was before the names were standardized
     * @param old        lines of the comments of the earliest examples
     * @param dictionary of the menus
     */
    MenuComments(String example, String old, Dictionary dictionary) {
        this.dictionary = dictionary;
        this.old = Set.copyOf(old.lines().toList());
        List<String> comments = new ArrayList<>();
        for (String line : example.lines().toList()) {
            Matcher option = OPTION.matcher(line);
            if (line.startsWith("#")) {
                comments.add(line);
            } else if (line.isEmpty() && this.header.isEmpty()) {
                this.header.addAll(comments);
                comments.clear();
            } else if (line.isEmpty() && !comments.isEmpty()) {
                comments.add(line);
            } else if (option.matches()) {
                this.above.put(option.group(1), List.copyOf(comments));
                comments.clear();
            }
        }
    }

    /** Updates the files of the folder. One that the admin commented, or that is not valid, is left as it is. */
    void update(File folder, Logger logger) {
        File[] files = folder.listFiles((directory, name) -> name.endsWith(".yml"));
        int changed = 0;
        for (File file : Objects.requireNonNullElse(files, new File[0])) {
            try {
                String text = Files.readString(file.toPath());
                String updated = this.dictionary.old(parse(text)) ? add(text) : text;
                if (!updated.equals(text) && !values(updated, false).equals(values(text, oldRule(text)))) {
                    updated = text;
                }
                updated = inLanguage(this.dictionary.convert(updated));
                if (!updated.equals(text)) {
                    SafeFiles.write(file.toPath(), updated);
                    changed++;
                }
            } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
                // An invalid file is reported when the menus are read.
                logger.warn(Language.of("{}{} ficou sem os comentários novos ({}).", "{}{} was left without the new comments ({})."),
                        Language.file("personalizados/menus/"), file.getName(), exception.getClass().getSimpleName());
            }
        }
        if (changed > 0) {
            logger.info(Language.of("{} arquivos de menus atualizados: comentários e nomes das opções, com os mesmos valores.",
                    "{} files of menus updated: comments and names of the options, with the same values."), changed);
        }
    }

    /** @return the text with the comments that it lacks and the commands in the current format */
    String add(String text) {
        if (text.isBlank()) {
            return text;
        }
        boolean oldRule = oldRule(text);
        String end = text.contains("\r\n") ? "\r\n" : "\n";
        List<String> lines = text.lines().map(line -> {
            Matcher command = BUTTON_COMMAND.matcher(line);
            return command.matches()
                    ? command.group(1) + current(command.group(2), oldRule) + command.group(3) : line;
        }).toList();
        List<String> own = !oldRule ? lines : lines.stream()
                .filter(line -> !line.startsWith("#") || !this.old.contains(sameQuotes(line)))
                .toList();
        // Comments at the start of the line are the admin's own, or these ones from an earlier start.
        boolean commented = own.stream().anyMatch(line -> line.startsWith("#"));
        List<String> result = commented
                ? lines.stream().map(line -> OLD_RULE.matcher(sameQuotes(line)).matches() ? NEW_RULE : line).toList()
                : commented(own);
        return String.join(end, result) + (text.endsWith("\n") ? end : "");
    }

    /** The comment that this class writes above the ones of the admin, which is not in the example. */
    private static String inLanguage(String text) {
        return text.replace(Language.of(ENGLISH_RULE, NEW_RULE), Language.of(NEW_RULE, ENGLISH_RULE));
    }

    private static boolean oldRule(String text) {
        return text.lines().anyMatch(line -> OLD_RULE.matcher(sameQuotes(line)).matches());
    }

    private static String sameQuotes(String line) {
        return line.stripTrailing().replace('\'', '"');
    }

    /** @param oldRule whether the file was written when a plain command was run by the console */
    private static String current(String command, boolean oldRule) {
        String text = command.trim();
        MenuAction action = MenuAction.of(text);
        if (text.regionMatches(true, 0, MenuAction.SUDO, 0, MenuAction.SUDO.length())) {
            return action.type() == MenuAction.Type.PLAYER ? "/" + action.value() : command;
        }
        return oldRule && action.type() == MenuAction.Type.PLAYER ? "console: " + action.value() : command;
    }

    private List<String> commented(List<String> lines) {
        List<String> result = new ArrayList<>(this.header);
        boolean buttons = false;
        int indent = 0;
        for (String line : lines) {
            Matcher option = OPTION.matcher(line);
            int column = line.length() - line.stripLeading().length();
            if (option.matches()) {
                List<String> comments = this.above.get(option.group(1));
                if (comments != null) {
                    while (result.getLast().isBlank()) {
                        result.removeLast();
                    }
                    result.add("");
                    result.addAll(comments);
                }
                buttons = option.group(1).equals("facing");
                indent = 0;
            } else if (buttons && column > 0 && column < line.length() && line.charAt(column) != '#') {
                if (indent == 0) {
                    indent = column;
                } else if (column == indent) {
                    separate(result);
                }
            }
            result.add(line);
        }
        return result;
    }

    /** A blank line before the next button, and before the comments right above it. */
    private static void separate(List<String> result) {
        int at = result.size();
        while (result.get(at - 1).stripLeading().startsWith("#")) {
            at--;
        }
        if (!result.get(at - 1).isBlank()) {
            result.add(at, "");
        }
    }

    private static YamlConfiguration parse(String text) throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().parseComments(false);
        yaml.loadFromString(text);
        return yaml;
    }

    /** The values of a file, with the commands in the current format. */
    private static String values(String text, boolean oldRule) throws InvalidConfigurationException {
        YamlConfiguration yaml = parse(text);
        ConfigurationSection buttons = yaml.getConfigurationSection("facing");
        for (String key : buttons == null ? Set.<String>of() : buttons.getKeys(false)) {
            for (String option : List.of(key + ".left-command", key + ".right-command")) {
                if (buttons.isString(option) && !buttons.getString(option, "").isBlank()) {
                    buttons.set(option, current(buttons.getString(option, ""), oldRule));
                }
            }
        }
        return yaml.saveToString();
    }
}
