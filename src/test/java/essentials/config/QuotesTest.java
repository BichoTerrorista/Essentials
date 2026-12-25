package essentials.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.helpers.NOPLogger;

class QuotesTest {

    @TempDir
    Path folder;

    @Test
    void onlyTheQuotesOfTheTextsChange() {
        assertEquals("""
                # Título. "" não mostra; copo d'agua, ex.: ["A", "B"]
                usar: "essentials.back"   # "" = todos
                vazio: ""
                'nome entre aspas': "sim, 😀 é"
                depois: "x#y"
                numero: 5
                chance: 0.7
                ligado: true
                texto-numero: "5"
                texto-ligado: "true"
                nada: null
                aliases: ["a", "b"] # 'c
                caminho: "C:\\\\x \\"y\\""
                bloco: |
                  # 'fica' assim
                lista:
                - "it's"
                - '{id:"minecraft:stick"}'
                - Slot: 1
                  Nome: "&aOi"
                """, Quotes.standardize("""
                # Título. '' não mostra; copo d'agua, ex.: ['A', 'B']
                usar: essentials.back   # '' = todos
                vazio: ''
                'nome entre aspas': 'sim, 😀 é'
                depois: x#y
                numero: 5
                chance: 0.7
                ligado: true
                texto-numero: '5'
                texto-ligado: "true"
                nada: null
                aliases: [a, 'b'] # 'c
                caminho: 'C:\\x "y"'
                bloco: |
                  # 'fica' assim
                lista:
                - 'it''s'
                - '{id:"minecraft:stick"}'
                - Slot: 1
                  Nome: '&aOi'
                """));
        assertEquals("a: \"b\"\r\n\r\n# c\r\n", Quotes.standardize("a: 'b'\r\n\r\n# c\r\n"));
        assertEquals("a: \"um dois\"\n", Quotes.standardize("a: um\n  dois\n"), "a text on two lines");
    }

    @Test
    void theFilesOfTheServerAreUpdatedOnceWithTheSameValues() throws Exception {
        Path menu = write("personalizados/menus/Loja.yml", "name: '&aLoja'\npermission: ''\n");
        Path announcements = write("sistemas/anuncios.yml", "Title: '&aUm\\nl dois'\n");
        Path broken = write("comandos/fly.yml", "usar: 'a\n b: [");
        Path data = write("dados/locations.yml", "spawn: {world: world}\n");
        Path old = write("config-antigo.yml", "a: 'b'\n");
        Quotes.update(this.folder.toFile(), NOPLogger.NOP_LOGGER);
        assertEquals("name: \"&aLoja\"\npermission: \"\"\n", Files.readString(menu));
        assertEquals("Title: \"&aUm\\nl dois\"\n", Files.readString(announcements));
        assertEquals("usar: 'a\n b: [", Files.readString(broken));
        assertEquals("spawn: {world: world}\n", Files.readString(data));
        assertEquals("a: 'b'\n", Files.readString(old));
        var written = Files.getLastModifiedTime(menu);
        Thread.sleep(20);
        Quotes.update(this.folder.toFile(), NOPLogger.NOP_LOGGER);
        assertEquals(written, Files.getLastModifiedTime(menu));
    }

    @Test
    void theBundledFilesAreAlreadyInThisFormat() throws Exception {
        Path resources = Path.of("src/main/resources");
        List<Path> files;
        try (Stream<Path> walk = Files.walk(resources)) {
            files = walk.filter(file -> file.toString().endsWith(".yml") && !file.endsWith("plugin.yml")).toList();
        }
        assertTrue(files.size() > 40);
        for (Path file : files) {
            String text = Files.readString(file);
            assertEquals(text, Quotes.standardize(text), file.toString());
        }
    }

    /** What the plugin writes into a file follows the same format. */
    @Test
    void whatIsWrittenByThePluginIsInThisFormat() throws Exception {
        String text = "a: 1\nb: \"x\"\nc: []\n";
        assertEquals("a: 1\nb: \"d'agua\"\nc: []\n", YamlText.set(text, "b", "d'agua"));
        assertEquals("a: 1\nb: \"x\"\nc: [\"n1\", \"n2\"]\n", YamlText.setInline(text, "c", List.of("n1", "n2")));
        String quoted = YamlText.setQuoted(text, "c", List.of("", "a \"b\" \\"));
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(quoted);
        assertEquals(List.of("", "a \"b\" \\"), yaml.getStringList("c"));
        assertEquals("a: true\nb: \"x\"\nc: []\n", YamlText.set(text, "a", true));
    }

    private Path write(String name, String text) throws Exception {
        Path file = this.folder.resolve(name);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text);
    }
}
