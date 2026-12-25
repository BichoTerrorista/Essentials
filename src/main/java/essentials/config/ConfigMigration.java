package essentials.config;

import essentials.storage.SafeFiles;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;
import java.util.stream.Stream;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Brings the files of before the names were standardized up to date with the last version that had them;
 * from there on {@link Dictionary} translates them. An older config.yml is
 * rewritten in the current layout, with the values the server had, and a copy of it is kept beside it.
 * Files from before "config-version" also have the command aliases filled in and the permissions of
 * the "yessentials." names renamed to "essentials.".
 */
public final class ConfigMigration {

    private static final int CURRENT = 1;
    private static final String PREFIX = "{prefix}";
    private static final String VERSION = "config-version";
    private static final String VERSION_LINES =
            "# Versão deste arquivo; não altere.\nconfig-version: " + CURRENT + "\n\n";
    private static final String LANGUAGE_COMMENT = "# Idioma dos arquivos";
    /** The option that now lives in sistemas/spawner.yml. */
    private static final String SPAWNER_KEY = "Spawner silktouch";
    private static final String OLD_MAINTENANCE = "&c&lServidor em manutenção\n\n&7Voltamos em breve!";
    /** A list since the text of one block was given up; the comment above it changed along. */
    private static final String WELCOME = "Boas vindas chat";
    private static final String OLD_WELCOME_COMMENT =
            "# Mensagem no chat, só para quem entrou. '' (vazio) não mostra.";
    private static final String WELCOME_COMMENT = "# Mensagem no chat, só para quem entrou. "
            + "Uma linha por traço; - \"\" deixa uma linha em branco no chat. [] não mostra.";
    /** A section whose entries the server may add to. */
    private static final String TIERS = "lose-on-death.percents";

    /** New key to the one it had when settings were grouped in sections. */
    private static final Map<String, String> GROUPED = Map.ofEntries(
            Map.entry("Boas vindas actionbar", "Boas vindas.Actionbar"),
            Map.entry("Boas vindas chat", "Boas vindas.Chat"),
            Map.entry("Boas vindas comandos", "Boas vindas.Comandos"),
            Map.entry("Boas vindas title", "Boas vindas.Title"),
            Map.entry("DropHead ativar", "DropHead.Ativar"),
            Map.entry("DropHead chance", "DropHead.Chance"),
            Map.entry("DropHead lore", "DropHead.Lore"),
            Map.entry("DropHead nome", "DropHead.Nome"),
            Map.entry("Forjado ativar", "Forjado.Ativar"),
            Map.entry("Forjado lore", "Forjado.Lore"),
            Map.entry("Luz ativar ao entrar", "luz.ativar-ao-entrar"),
            Map.entry("Mensagem delay-comando", "mensagens.delay-comando"),
            Map.entry("Mensagem erro-ao-recarregar", "mensagens.erro-ao-recarregar"),
            Map.entry("Mensagem recarregado", "mensagens.recarregado"),
            Map.entry("Mensagem sem-permissao", "mensagens.sem-permissao"),
            Map.entry("Mensagem uso", "mensagens.uso"),
            Map.entry("Motd ativar", "Motd.Ativar"),
            Map.entry("Motd manutencao", "Motd.Manutencao"),
            Map.entry("Motd normal", "Motd.Normal"),
            Map.entry("Spawn teleportar ao entrar", "spawn.teleportar-ao-entrar"),
            Map.entry("Spawn voltar ao morrer", "spawn.voltar-ao-morrer"),
            Map.entry("Vagas ativar", "Vagas.Ativar"),
            Map.entry("Vagas limite", "Vagas.Limite"),
            Map.entry("Vagas mensagem", "Vagas.Mensagem"),
            Map.entry("Vagas reservadas", "Vagas.Reservadas"),
            Map.entry("Whitelist ativar", "Whitelist ativar"),
            Map.entry("Whitelist kick mensagem", "Whitelist kick mensagem"));

    private ConfigMigration() {
    }

    public static void run(JavaPlugin plugin) {
        File folder = plugin.getDataFolder();
        renameCommandsFolder(plugin, folder);
        File file = new File(folder, "config.yml");
        if (!file.exists()) {
            return;
        }
        try {
            YamlConfiguration old = read(file);
            if (Set.of(Language.PORTUGUESE.option(), Language.ENGLISH.option()).containsAll(old.getKeys(false))) {
                // Only the language was chosen, or nothing: there is no value to keep.
                if (Language.chosen(file.toPath()) == Language.current()) {
                    SafeFiles.write(file.toPath(), YamlFiles.bundled(plugin, "config.yml"));
                }
                return;
            }
            if (!Dictionary.of(plugin, "config.yml").old(old)) {
                return; // already with the current names, which YamlFiles takes care of
            }
            int version = old.getInt(VERSION, 0);
            // Read before the file is laid out again: the option moved to sistemas/spawner.yml is not in the new one.
            Boolean spawnerChance = old.contains(SPAWNER_KEY, true) ? old.getBoolean(SPAWNER_KEY) : null;
            // Options that are only missing are added later, by YamlFiles, without touching the rest.
            if (version != CURRENT || outdated(old)) {
                reorganize(plugin, folder, file, old, version);
                if (version == 0) {
                    fillAliases(plugin, new File(folder, "comandos"));
                    renamePermissions(folder);
                }
                markVersion(file);
            }
            moveSpawnerSwitch(plugin, folder, file, spawnerChance);
            listWelcome(plugin, file);
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalStateException(Language.of("Não foi possível atualizar o config.yml: ", "Could not update config.yml: ") + exception.getMessage(), exception);
        }
    }

    /** The folder was "Comandos" before; it is "comandos" now (a different folder on systems that tell them apart). */
    private static void renameCommandsFolder(JavaPlugin plugin, File folder) {
        String[] names = folder.list();
        if (names == null || !List.of(names).contains("Comandos")) {
            return;
        }
        try {
            Path old = new File(folder, "Comandos").toPath();
            if (List.of(names).contains("comandos")) {
                plugin.getSLF4JLogger().warn(Language.of(
                        "As pastas Comandos e comandos existem; só comandos é usada.",
                        "Both Comandos and comandos exist; only comandos is used."));
                return;
            }
            // Two steps: where the file system ignores case, moving onto the same folder does nothing.
            Path temporary = new File(folder, "comandos.tmp").toPath();
            Files.move(old, temporary);
            Files.move(temporary, new File(folder, "comandos").toPath());
        } catch (IOException | RuntimeException failure) {
            plugin.getSLF4JLogger().warn(Language.of(
                    "Não foi possível renomear a pasta Comandos para comandos: {}",
                    "Could not rename the Comandos folder to comandos: {}"), failure.toString());
        }
    }

    /**
     * "Spawner silktouch" moved from config.yml to "Chances.Ativar" of sistemas/spawner.yml: the value goes
     * along, and a sistemas/spawner.yml without the option gets it with its comment, in the same layout.
     */
    private static void moveSpawnerSwitch(JavaPlugin plugin, File folder, File config, Boolean value)
            throws IOException {
        List<String> lines = new ArrayList<>(List.of(Files.readString(config.toPath()).replace("\r\n", "\n").split("\n", -1)));
        int key = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith(SPAWNER_KEY + ":")) {
                key = i;
            }
        }
        if (key >= 0) {
            int start = key;
            while (start > 0 && lines.get(start - 1).startsWith("#")) {
                start--;
            }
            int end = key + 1;
            if (end < lines.size() && lines.get(end).isBlank()) {
                end++;
            }
            lines.subList(start, end).clear();
            Files.writeString(config.toPath(), String.join("\n", lines));
        }

        File file = new File(folder, "sistemas/spawner.yml");
        if (!file.exists()) {
            if (value == null || !value) {
                return; // the bundled file, written later, already has "Ativar: false"
            }
            SafeFiles.write(file.toPath(), YamlFiles.earlier(plugin, "sistemas/spawner.yml"));
        }
        String text = Files.readString(file.toPath());
        String newline = text.contains("\r\n") ? "\r\n" : "\n";
        List<String> spawner = new ArrayList<>(List.of(text.replace("\r\n", "\n").split("\n", -1)));
        int chances = -1;
        for (int i = 0; i < spawner.size(); i++) {
            if (spawner.get(i).stripTrailing().equals("Chances:")) {
                chances = i;
                break;
            }
        }
        if (chances < 0) {
            return;
        }
        for (int i = chances + 1; i < spawner.size() && (spawner.get(i).isBlank() || spawner.get(i).startsWith(" ")
                || spawner.get(i).startsWith("#")); i++) {
            if (spawner.get(i).strip().startsWith("Ativar:")) {
                if (value != null) {
                    spawner.set(i, "  Ativar: " + value);
                    Files.writeString(file.toPath(), String.join(newline, spawner));
                }
                return;
            }
        }
        spawner.addAll(chances + 1, List.of(
                "  # false = o spawner sempre cai no chão.",
                "  # true = o spawner só cai no chão conforme a porcentagem do jogador, definida nos grupos abaixo.",
                "  # Quando não cai, o bloco some e o spawner é perdido.",
                "  Ativar: " + (value != null && value),
                ""));
        Files.writeString(file.toPath(), String.join(newline, spawner));
    }

    /** Writes the welcome text of an earlier version as a list, one item per line, touching nothing else. */
    private static void listWelcome(JavaPlugin plugin, File file) throws IOException, InvalidConfigurationException {
        YamlConfiguration current = read(file);
        if (!current.isString(WELCOME)) {
            return;
        }
        String message = current.getString(WELCOME, "").stripTrailing();
        List<String> lines = message.isEmpty() ? List.of() : List.of(message.split("\n", -1));
        String text = Files.readString(file.toPath());
        String updated = YamlText.setQuoted(text, WELCOME, lines).replace(OLD_WELCOME_COMMENT, WELCOME_COMMENT)
                .replace(OLD_WELCOME_COMMENT.replace('\'', '"'), WELCOME_COMMENT);
        if (text.contains("\r\n")) {
            updated = updated.replace("\n", "\r\n");
        }

        YamlConfiguration result = new YamlConfiguration();
        result.loadFromString(updated);
        current.set(WELCOME, lines);
        // The values only: the comments are part of what Bukkit saves.
        boolean same = result.getKeys(true).equals(current.getKeys(true)) && current.getKeys(true).stream()
                .allMatch(key -> current.isConfigurationSection(key) || Objects.equals(current.get(key), result.get(key)));
        if (!same) {
            plugin.getSLF4JLogger().warn(Language.of(
                    "Não foi possível transformar '{}' em lista; ficou como estava.",
                    "Could not turn '{}' into a list; it was left as it is."), WELCOME);
            return;
        }
        // Written beside it first: a crash half way does not leave the file cut.
        Path temporary = file.toPath().resolveSibling(file.getName() + ".tmp");
        Files.writeString(temporary, updated);
        Files.move(temporary, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    /** Settings still under the name they had in an earlier layout. */
    private static boolean outdated(YamlConfiguration current) {
        return GROUPED.entrySet().stream()
                .anyMatch(names -> !current.contains(names.getKey(), true) && current.contains(names.getValue(), true));
    }

    private static void reorganize(JavaPlugin plugin, File folder, File file, YamlConfiguration old, int version)
            throws IOException, InvalidConfigurationException {
        // The new file is the bundled text with only the differing values written into it. The
        // version is left for the end, when the rest of the update is done.
        String text = YamlFiles.earlier(plugin, "config.yml").replace(VERSION_LINES, "");
        YamlConfiguration template = new YamlConfiguration();
        template.loadFromString(text);
        YamlConfiguration next = new YamlConfiguration();
        next.loadFromString(text);
        // Only the layout with "prefixo" kept these settings in other files.
        boolean prefixed = old.contains("prefixo");
        // Read before anything is written, so that a broken file stops the whole migration.
        File hatFile = new File(folder, "comandos/hat.yml");
        YamlConfiguration hat = prefixed && hatFile.exists() ? read(hatFile) : new YamlConfiguration();
        File whitelistFile = new File(folder, "whitelist.yml");
        YamlConfiguration whitelist =
                prefixed && whitelistFile.exists() ? read(whitelistFile) : new YamlConfiguration();

        for (String key : template.getKeys(true)) {
            String source = old.contains(key, true) ? key : GROUPED.getOrDefault(key, key);
            if (!template.isConfigurationSection(key) && old.contains(source, true)) {
                Object value = old.get(source);
                if (value instanceof List<?> list && list.isEmpty()) {
                    // A list that shipped with entries and was emptied stays empty.
                    value = template.getStringList(key).equals(List.of("none")) ? List.of("none") : List.of();
                }
                next.set(key, value instanceof String string ? string.replace(PREFIX, "") : value);
            }
        }
        if (old.contains(Language.ENGLISH.option(), true)) {
            // An admin who already asked for English in the option of the current files.
            next.set(Language.PORTUGUESE.option(), old.get(Language.ENGLISH.option()));
        }
        String maintenance = old.getString("mensagens.manutencao", OLD_MAINTENANCE);
        if (!maintenance.equals(OLD_MAINTENANCE)) {
            next.set("Whitelist kick mensagem", maintenance);
        }
        if (whitelist.contains("ativada")) {
            next.set("Whitelist ativar", whitelist.getBoolean("ativada"));
        }
        if (hat.contains("bloqueados")) {
            List<String> blocked = hat.getStringList("bloqueados");
            next.set("Hat bloqueados", blocked.isEmpty() ? List.of("none") : blocked);
        }

        ConfigurationSection tiers = old.getConfigurationSection(TIERS);
        if (tiers != null) {
            for (String tier : tiers.getKeys(false)) {
                ConfigurationSection section = tiers.getConfigurationSection(tier);
                if (section != null && !template.contains(TIERS + "." + tier)) {
                    text = YamlText.add(text, TIERS, tier, plain(section));
                }
            }
        }
        for (String key : template.getKeys(true)) {
            if (!template.isConfigurationSection(key) && next.contains(key)
                    && !Objects.equals(template.get(key), next.get(key))) {
                text = YamlText.set(text, key, next.get(key));
            }
        }

        String backup = Language.of("config-antigo", "config-old") + ".yml";
        if (new File(folder, backup).exists()) {
            backup = Language.of("config-antigo-v", "config-old-v") + version + ".yml";
        }
        Files.copy(file.toPath(), new File(folder, backup).toPath(), StandardCopyOption.REPLACE_EXISTING);
        Files.writeString(file.toPath(), text);
        if (hat.contains("bloqueados")) {
            hat.set("bloqueados", null);
            hat.save(hatFile);
        }
        if (prefixed) {
            removePrefix(new File(folder, "comandos"));
        }
        plugin.getSLF4JLogger().info(Language.of(
                "config.yml reorganizado; o anterior está em {}",
                "config.yml reorganized; the previous one is in {}"), backup);
    }

    private static Map<String, Object> plain(ConfigurationSection section) {
        Map<String, Object> values = new LinkedHashMap<>();
        section.getValues(false).forEach((key, value) ->
                values.put(key, value instanceof ConfigurationSection child ? plain(child) : value));
        return values;
    }
    /** Only lists that are still empty, so that names chosen by the server stay. */
    private static void fillAliases(JavaPlugin plugin, File folder)
            throws IOException, InvalidConfigurationException {
        File[] files = folder.listFiles((directory, name) -> name.endsWith(".yml"));
        for (File file : Objects.requireNonNullElse(files, new File[0])) {
            String path = "comandos/" + file.getName();
            if (!Dictionary.FILES.contains(path)) {
                continue;
            }
            YamlConfiguration bundled = YamlFiles.parse(path, YamlFiles.earlier(plugin, path));
            YamlConfiguration current = read(file);
            String text = Files.readString(file.toPath());
            String updated = text;
            for (String key : bundled.getKeys(true)) {
                List<String> aliases = bundled.getStringList(key);
                if (key.endsWith("aliases") && !aliases.isEmpty()
                        && current.isList(key) && current.getStringList(key).isEmpty()) {
                    updated = YamlText.setInline(updated, key, aliases);
                }
            }
            if (!updated.equals(text)) {
                Files.writeString(file.toPath(), updated);
            }
        }
    }

    private static void renamePermissions(File folder) throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(folder.toPath())) {
            files = walk.filter(path -> path.toString().endsWith(".yml"))
                    .filter(path -> !path.getFileName().toString().matches("config-(antigo|old).*"))
                    .toList();
        }
        for (Path path : files) {
            String text = Files.readString(path);
            if (text.contains("yessentials.")) {
                Files.writeString(path, text.replace("yessentials.", "essentials."));
            }
        }
    }

    /** Written last: an update that stopped half way runs again. */
    private static void markVersion(File file) throws IOException, InvalidConfigurationException {
        String text = Files.readString(file.toPath()).replace("\r\n", "\n");
        if (read(file).contains(VERSION)) {
            Files.writeString(file.toPath(), YamlText.set(text, VERSION, CURRENT));
            return;
        }
        int section = text.indexOf(LANGUAGE_COMMENT);
        if (section < 0) {
            section = text.indexOf("# ====");
        }
        Files.writeString(file.toPath(), section < 0
                ? text + (text.endsWith("\n") ? "" : "\n") + "\n" + VERSION_LINES
                : text.substring(0, section) + VERSION_LINES + text.substring(section));
    }

    /** Text replacement, so that the files keep their comments and layout. */
    private static void removePrefix(File folder) throws IOException {
        File[] files = folder.listFiles((directory, name) -> name.endsWith(".yml"));
        for (File file : Objects.requireNonNullElse(files, new File[0])) {
            String text = Files.readString(file.toPath());
            if (text.contains(PREFIX)) {
                Files.writeString(file.toPath(), text.replace(PREFIX, ""));
            }
        }
    }

    private static YamlConfiguration read(File file) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file);
        return yaml;
    }
}