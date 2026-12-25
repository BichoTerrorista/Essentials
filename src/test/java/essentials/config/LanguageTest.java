package essentials.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import essentials.Essentials;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.slf4j.helpers.NOPLogger;

class LanguageTest {

    private static final Path RESOURCES = Path.of("src/main/resources/idiomas");
    private static final String MENU = "personalizados/menus/MenuCash.yml";

    @TempDir
    Path folder;
    private Essentials plugin;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        this.plugin = MockBukkit.load(Essentials.class);
    }

    @AfterEach
    void tearDown() {
        Language.use(Language.PORTUGUESE);
        MockBukkit.unmock();
    }

    private static List<String> everyFile() {
        List<String> files = new ArrayList<>(Dictionary.FILES);
        files.addAll(List.of(MENU, "modelos/kit.yml", "modelos/warp.yml"));
        return files;
    }

    private static String text(Language language, String path) throws IOException {
        return text(language.code() + "/" + language.path(path));
    }

    private static String text(String path) throws IOException {
        return Files.readString(RESOURCES.resolve(path)).replace("\r\n", "\n");
    }

    private String convert(Language language, String path, String text) {
        Language.use(language);
        return Dictionary.of(this.plugin, path).convert(text);
    }

    /** The files of the jar are the whole translation: turning one into the other gives exactly the other. */
    @Test
    void eachBundledFileBecomesTheOneOfTheOtherLanguageAndBack() throws IOException {
        for (String path : everyFile()) {
            String portuguese = text(Language.PORTUGUESE, path);
            String english = text(Language.ENGLISH, path);
            assertEquals(english, convert(Language.ENGLISH, path, portuguese), path);
            assertEquals(portuguese, convert(Language.PORTUGUESE, path, english), path);
            assertEquals(portuguese, convert(Language.PORTUGUESE, path, text("antigo/" + path)), path);
            assertEquals(english, convert(Language.ENGLISH, path, text("antigo/" + path)), path);
            assertEquals(portuguese, convert(Language.PORTUGUESE, path, portuguese), path);
        }
    }

    @Test
    void theTwoLanguagesHaveTheSameFiles() throws IOException {
        Set<String> english = new TreeSet<>();
        for (String path : everyFile()) {
            english.add(Language.ENGLISH.path(path));
        }
        assertEquals(english, files("en-US"));
        assertEquals(new TreeSet<>(everyFile()), files("pt-BR"));
    }

    private static Set<String> files(String set) throws IOException {
        try (Stream<Path> walk = Files.walk(RESOURCES.resolve(set))) {
            Set<String> names = new TreeSet<>();
            walk.filter(Files::isRegularFile)
                    .forEach(file -> names.add(RESOURCES.resolve(set).relativize(file).toString().replace('\\', '/')));
            return names;
        }
    }

    /** The code reads both the same way: same options, and each text with as many placeholders. */
    @Test
    void theEnglishFilesReadLikeThePortugueseOnes() throws IOException {
        Pattern placeholder = Pattern.compile("\\{[a-z_-]+}|%[a-z_]+%");
        for (String path : everyFile()) {
            Dictionary dictionary = Dictionary.of(this.plugin, path);
            YamlConfiguration portuguese = YamlFiles.parse(path, text(Language.PORTUGUESE, path));
            YamlConfiguration english = dictionary.canonical(YamlFiles.parse(path, text(Language.ENGLISH, path)));
            List<String> names = List.copyOf(portuguese.getKeys(true));
            List<String> others = List.copyOf(english.getKeys(true));
            assertEquals(names.size(), others.size(), path);
            for (int i = 0; i < names.size(); i++) {
                Object one = portuguese.get(names.get(i));
                Object other = english.get(others.get(i));
                assertEquals(count(placeholder, String.valueOf(one)), count(placeholder, String.valueOf(other)),
                        path + ": " + names.get(i));
                assertEquals(one instanceof List, other instanceof List, path + ": " + names.get(i));
            }
        }
    }

    private static long count(Pattern pattern, String text) {
        return pattern.matcher(text).results().map(Matcher.class::isInstance).count();
    }

    @Test
    void whatTheServerWroteStaysTheSame() {
        String own = """
                # minha nota
                Enderpearl cooldown: 9 # meu
                Mensagem uso: 'Use assim: {uso}'
                Minha opcao: 1
                lose-on-death:
                  percents:
                    mvp:
                      order: 3
                      message: "&aOi 😀 # não é comentário"
                """;
        String portuguese = convert(Language.PORTUGUESE, "config.yml", own);
        assertEquals("""
                # minha nota
                enderpearl-espera: 9 # meu
                mensagem-uso: 'Use assim: {uso}'
                Minha opcao: 1
                perda-ao-morrer:
                  porcentagens:
                    mvp:
                      ordem: 3
                      mensagem: "&aOi 😀 # não é comentário"
                """, portuguese);
        String english = convert(Language.ENGLISH, "config.yml", portuguese);
        assertTrue(english.contains("\nenderpearl-cooldown: 9 # meu\n"), english);
        assertTrue(english.contains("'Use assim: {uso}'"), english);
        assertEquals(english, convert(Language.ENGLISH, "config.yml", english));
        assertEquals(portuguese, convert(Language.PORTUGUESE, "config.yml", english));
    }

    /** Files already with the current names get the new texts too, except where the server wrote its own. */
    @Test
    void textsReplacedSinceAreUpdatedInFilesWithTheCurrentNames() throws IOException {
        for (String path : List.of("comandos/kit.yml", "comandos/editaritem.yml", "comandos/online.yml")) {
            for (Language from : Language.values()) {
                String current = text(from, path);
                YamlConfiguration earlier = YamlFiles.parse(path,
                        text("textos-anteriores/" + from.code() + "/" + from.path(path)));
                String old = current;
                for (String key : earlier.getKeys(true)) {
                    if (!earlier.isConfigurationSection(key)) {
                        old = YamlText.set(old, key, earlier.get(key));
                    }
                }
                assertFalse(old.equals(current), path);
                for (Language to : Language.values()) {
                    assertEquals(text(to, path), convert(to, path, old), path);
                }
                String title = from == Language.ENGLISH ? "Edit " : "Editar ";
                String own = current.replace("\"&6" + title, "\"&bMeu ");
                assertEquals(own, convert(from, path, own));
            }
        }
    }

    /** "lista" was an option of an earlier version, with another use: it must not take the place of the current one. */
    @Test
    void anOptionThatIsNoLongerUsedDoesNotReplaceTheCurrentOne() throws IOException {
        String old = text("antigo/comandos/home.yml")
                .replaceFirst("(?m)^    casas: .*$", "    casas: \"minhas {homes}\"\n    lista: \"velha\"\n    list: \"velha\"");
        for (Language language : Language.values()) {
            String converted = convert(language, "comandos/home.yml", old);
            var yaml = Dictionary.of(this.plugin, "comandos/home.yml").canonical(YamlFiles.parse("home.yml", converted));
            assertEquals("minhas {homes}", yaml.getString("homes.mensagens.lista-de-homes"), converted);
        }
    }

    /** A text of the server goes on working when the language changes. */
    @Test
    void placeholdersWorkWithTheNamesOfBothLanguages() {
        assertEquals("Oi Ana e Ana", essentials.message.PlaceholderNames.replace("Oi {player} e {jogador}", "jogador", "Ana"));
        var yaml = new YamlConfiguration();
        yaml.set("mensagens.ola", "{jogador} {player} {amount} {quantidade}");
        var messages = essentials.message.Messages.from(yaml, "mensagens",
                new essentials.message.MessageStyle((viewer, token) -> token));
        var text = messages.component(null, "ola",
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("player", "Ana"),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("quantidade", "3"));
        assertEquals("Ana Ana 3 3", net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(text));
    }

    @Test
    void foldersMoveToTheOtherLanguageWithEverythingInside() throws IOException {
        for (String path : List.of("comandos/luz.yml", "comandos/meu.yml", "sistemas/anuncios.yml",
                "personalizados/menus/Meu.yml", "dados/database.db", "dados/database.db-wal")) {
            Files.createDirectories(this.folder.resolve(path).getParent());
            Files.writeString(this.folder.resolve(path), path);
        }
        Language.use(Language.ENGLISH);
        LanguageFiles.update(this.folder.toFile(), NOPLogger.NOP_LOGGER);
        assertEquals("comandos/luz.yml", Files.readString(this.folder.resolve("commands/light.yml")));
        assertEquals("comandos/meu.yml", Files.readString(this.folder.resolve("commands/meu.yml")));
        assertEquals("sistemas/anuncios.yml", Files.readString(this.folder.resolve("systems/announcements.yml")));
        assertEquals("personalizados/menus/Meu.yml", Files.readString(this.folder.resolve("custom/menus/Meu.yml")));
        assertEquals("dados/database.db-wal", Files.readString(this.folder.resolve("data/database.db-wal")));
        assertFalse(Files.exists(this.folder.resolve("dados")));

        // One that is already there is never written over.
        Files.createDirectories(this.folder.resolve("comandos"));
        Files.writeString(this.folder.resolve("comandos/luz.yml"), "outro");
        Language.use(Language.PORTUGUESE);
        LanguageFiles.update(this.folder.toFile(), NOPLogger.NOP_LOGGER);
        assertEquals("outro", Files.readString(this.folder.resolve("comandos/luz.yml")));
        assertEquals("comandos/luz.yml", Files.readString(this.folder.resolve("commands/light.yml")));
        assertEquals("dados/database.db", Files.readString(this.folder.resolve("dados/database.db")));
    }

    /** The way to have a new server in English from the first start. */
    @Test
    void aConfigWithOnlyTheLanguageIsFilledInWithoutABackup() throws IOException {
        Path folder = this.plugin.getDataFolder().toPath();
        Files.writeString(folder.resolve("config.yml"), "language: \"en-US\"\n");
        Language.use(Language.ENGLISH);
        ConfigMigration.run(this.plugin);
        YamlFiles.load(this.plugin, "config.yml");
        assertEquals(text(Language.ENGLISH, "config.yml"), Files.readString(folder.resolve("config.yml")));
        assertFalse(Files.exists(folder.resolve("config-old.yml")));
    }

    @Test
    void theOptionChoosesTheLanguageEvenInAnInvalidFile() throws IOException {
        Path config = this.folder.resolve("config.yml");
        assertEquals(Language.PORTUGUESE, Language.chosen(config));
        for (String english : List.of("idioma: \"en-US\"", "language: en", "a: [\nidioma: 'EN' # x", "language: \"English\"")) {
            Files.writeString(config, english + "\n");
            assertEquals(Language.ENGLISH, Language.chosen(config), english);
        }
        for (String portuguese : List.of("idioma: \"pt-BR\"", "language: \"\"", "# language: en-US", "outro: 1")) {
            Files.writeString(config, portuguese + "\n");
            assertEquals(Language.PORTUGUESE, Language.chosen(config), portuguese);
        }
    }
}
