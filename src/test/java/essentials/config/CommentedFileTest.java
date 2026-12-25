package essentials.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import essentials.Essentials;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.slf4j.helpers.NOPLogger;

class CommentedFileTest {

    private static final String SNBT = "{DataVersion:4671,count:1,id:\"minecraft:stick\",x:\"it's\"}";

    @TempDir
    Path folder;
    private CommentedFile kit;
    private String model;

    @BeforeEach
    void setUp() throws Exception {
        MockBukkit.mock();
        this.kit = CommentedFile.kit(MockBukkit.load(Essentials.class));
        this.model = Files.readString(Path.of("src/main/resources/idiomas/pt-BR/modelos/kit.yml")).replace("\r\n", "\n");
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static Map<String, Object> values(Object delay, List<String> items) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("nome", "vip");
        values.put("nome-exibido", "&6Kit VIP");
        values.put("permissao", "essentials.kit.vip");
        values.put("espera", delay);
        values.put("criado", 1790000000000L);
        values.put("itens", items);
        return values;
    }

    @Test
    void aNewFileIsTheModelWithTheValues() throws Exception {
        Path file = this.folder.resolve("vip.yml");
        String longItem = "A".repeat(5000);
        this.kit.write(file, values(86400L, List.of(longItem, SNBT)));
        assertEquals(this.model.replace("nome: \"\"", "nome: \"vip\"").replace("nome-exibido: \"\"", "nome-exibido: \"&6Kit VIP\"")
                .replace("permissao: \"\"", "permissao: \"essentials.kit.vip\"").replace("espera: 0", "espera: 86400")
                .replace("criado: 0", "criado: 1790000000000").replace("itens: []", "itens:\n  - \"" + longItem
                        + "\"\n  - '" + SNBT.replace("'", "''") + "'"), Files.readString(file));
    }

    @Test
    void commentsOfTheOwnerStayWhenAValueChanges() throws Exception {
        Path file = this.folder.resolve("vip.yml");
        Files.writeString(file, "# meu\nName: vip\nItems:\n- a\n- b\n\n# nota\nDelay: 5 \nMeu: 1\n");
        this.kit.write(file, values(10L, List.of("c")));
        String text = Files.readString(file);
        assertTrue(text.startsWith("# meu\nnome: \"vip\"\n"), text);
        assertTrue(text.contains("itens:\n  - \"c\"\n\n# nota\nespera: 10\n"), text);
        assertTrue(text.endsWith("criado: 1790000000000\n\nMeu: 1\n"), text);
        assertFalse(text.contains("- b"), text);
        assertEquals("&6Kit VIP", YamlConfiguration.loadConfiguration(file.toFile()).getString("nome-exibido"));
    }

    @Test
    void oldFilesGetTheCommentsWithTheSameValues() throws Exception {
        Path old = Files.writeString(this.folder.resolve("velho.yml"),
                "nome: velho\nDelay: 1d\nItems:\n- '" + SNBT.replace("'", "''") + "'\n- \"rO0AB\"\n");
        Path own = Files.writeString(this.folder.resolve("meu.yml"), "# meu\nName: meu\n");
        Path other = Files.writeString(this.folder.resolve("outro.yml"), "Name: outro\nExtra: 1\n");
        Path broken = Files.writeString(this.folder.resolve("ruim.yml"), "a: [");
        this.kit.update(this.folder.toFile(), NOPLogger.NOP_LOGGER);

        String text = Files.readString(old);
        assertTrue(text.contains("# Os itens, um por linha."), text);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(old.toFile());
        // What it did not have stays out: the plugin has its own default for it.
        assertEquals(List.of("nome", "espera", "itens"), List.copyOf(yaml.getKeys(false)));
        assertFalse(text.contains("Preenchido pelo plugin"), text);
        assertEquals("1d", yaml.getString("espera"));
        assertEquals(List.of(SNBT, "rO0AB"), yaml.getStringList("itens"));
        assertEquals("# meu\nnome: meu\n", Files.readString(own));
        assertEquals("nome: outro\nExtra: 1\n", Files.readString(other));
        assertEquals("a: [", Files.readString(broken));
        this.kit.update(this.folder.toFile(), NOPLogger.NOP_LOGGER);
        assertEquals(text, Files.readString(old));
    }
}
