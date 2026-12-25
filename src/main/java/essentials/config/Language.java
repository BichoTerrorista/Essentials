package essentials.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The language of the files, the texts and the console. The code always uses the Portuguese names of files
 * and options; {@link Dictionary} knows how each one is written in the other language.
 */
public enum Language {

    PORTUGUESE("pt-BR", "idioma"),
    ENGLISH("en-US", "language");

    /** The option of config.yml that chooses it, in any of the two languages. */
    private static final Pattern OPTION = Pattern.compile("(?m)^(?:idioma|language):[ \\t]*[\"']?([^\"'#\\r\\n]*)");
    /** Folders and files with another name in English; the others have the same one. */
    private static final Map<String, String> ENGLISH_FOLDERS = Map.of(
            "comandos/", "commands/",
            "sistemas/", "systems/",
            "personalizados/", "custom/",
            "dados/", "data/",
            "modelos/", "templates/");
    private static final Map<String, String> ENGLISH_FILES = Map.of(
            "comandos/bigorna.yml", "commands/anvil.yml",
            "comandos/compactar.yml", "commands/compact.yml",
            "comandos/derreter.yml", "commands/smelt.yml",
            "comandos/editaritem.yml", "commands/edititem.yml",
            "comandos/loja.yml", "commands/shop.yml",
            "comandos/luz.yml", "commands/light.yml",
            "comandos/teleporte.yml", "commands/teleport.yml",
            "sistemas/anuncios.yml", "systems/announcements.yml",
            "personalizados/comandos.yml", "custom/commands.yml",
            "personalizados/menus/MenuCash.yml", "custom/menus/CashMenu.yml");

    /** Names shown while a command is typed: the one that the code uses, in Portuguese and in English. */
    private static final Map<String, String[]> ARGUMENTS = new HashMap<>();

    static {
        for (String[] names : new String[][] {
            {"player", "jogador", "player"}, {"jogador", "jogador", "player"}, {"owner", "jogador", "player"},
            {"name", "nome", "name"}, {"nome", "nome", "name"}, {"rest", "nome-exibido", "display-name"},
            {"size", "tamanho", "size"}, {"world", "mundo", "world"}, {"mode", "modo", "mode"},
            {"level", "nivel", "level"}, {"amount", "quantidade", "amount"}, {"args", "argumentos", "arguments"},
            {"action", "acao", "action"}, {"destination", "destino", "destination"}, {"effect", "efeito", "effect"},
            {"enchantment", "encantamento", "enchantment"}, {"grupo", "grupo", "group"}, {"line", "linha", "line"},
            {"pagina", "pagina", "page"}, {"seconds", "segundos", "seconds"}, {"text", "texto", "text"},
            {"color", "cor", "color"}, {"type", "tipo", "type"}, {"value", "valor", "value"}}) {
            ARGUMENTS.put(names[0], names);
        }
    }

    /** Set once, when the server starts: everything that is read later is in this language. */
    private static volatile Language current = PORTUGUESE;

    private final String code;
    private final String option;

    Language(String code, String option) {
        this.code = code;
        this.option = option;
    }

    public String code() {
        return this.code;
    }

    /** Name in this language of the option of config.yml that chooses the language. */
    public String option() {
        return this.option;
    }

    public static Language current() {
        return current;
    }

    public static void use(Language language) {
        current = language;
    }

    /** @return the one of the two texts that is in the language in use */
    public static String of(String portuguese, String english) {
        return current == ENGLISH ? english : portuguese;
    }

    /** @return the name that the players see of an argument of a command, from the one that the code uses */
    public static String argument(String name) {
        String[] names = ARGUMENTS.get(name);
        return names == null ? name : of(names[1], names[2]);
    }

    /** @return where a file is in this language, from its Portuguese path */
    public String path(String portuguese) {
        if (this == PORTUGUESE) {
            return portuguese;
        }
        String file = ENGLISH_FILES.get(portuguese);
        if (file != null) {
            return file;
        }
        int end = portuguese.indexOf('/') + 1;
        return ENGLISH_FOLDERS.getOrDefault(portuguese.substring(0, end), portuguese.substring(0, end))
                + portuguese.substring(end);
    }

    /** Where a file is in the language in use, from its Portuguese path. */
    public static String file(String portuguese) {
        return current.path(portuguese);
    }

    /**
     * What config.yml asks for, Portuguese when it says nothing. Reads only the line of the option: the
     * language of a file that is not valid YAML is still known.
     */
    public static Language chosen(Path config) {
        try {
            if (!Files.exists(config)) {
                return PORTUGUESE;
            }
            Matcher option = OPTION.matcher(Files.readString(config));
            return option.find() ? parse(option.group(1)) : PORTUGUESE;
        } catch (IOException exception) {
            throw new IllegalStateException("config.yml: " + exception.getMessage(), exception);
        }
    }

    private static Language parse(String written) {
        String name = written.trim().toLowerCase(Locale.ROOT);
        return name.startsWith("en") || name.startsWith("ing") ? ENGLISH : PORTUGUESE;
    }
}
