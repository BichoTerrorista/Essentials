package essentials.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import essentials.Essentials;
import essentials.config.Dictionary;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.slf4j.helpers.NOPLogger;

class MenuCommentsTest {

    @TempDir
    Path folder;
    private String example;
    private MenuComments comments;

    @BeforeEach
    void setUp() throws IOException {
        MockBukkit.mock();
        this.example = Files.readString(Path.of("src/main/resources/idiomas/antigo/personalizados/menus/MenuCash.yml"))
                .replace("\r\n", "\n");
        this.comments = new MenuComments(this.example,
                Files.readString(Path.of("src/main/resources/idiomas/antigo/modelos/menu-antigo.txt")),
                Dictionary.of(MockBukkit.load(Essentials.class), "personalizados/menus/MenuCash.yml"));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void theExampleWithoutCommentsBecomesTheExample() {
        String plain = String.join("\n", this.example.lines()
                .filter(line -> !line.isBlank() && !line.startsWith("#")).toList()) + "\n";
        assertEquals(this.example, this.comments.add(plain));
        assertEquals(this.example, this.comments.add(this.example));
        assertEquals(this.example.replace("\n", "\r\n"), this.comments.add(plain.replace("\n", "\r\n")));
    }

    @Test
    void oldCommentsAreReplacedAndTheOnesBetweenButtonsStay() {
        String text = this.comments.add("""
                # Cada arquivo desta pasta é um menu. Para criar outro, copie este com outro nome.

                #     'sudo {player} /comando' = o jogador executa. Sem "sudo {player}" = o console executa.
                # Permissão para abrir. '' = todos.
                permission: ""
                size: 9
                extra: 1
                facing:
                  # --- PRIMEIRA LINHA ---
                  a:
                    slot: 1
                    lore:
                    - "# texto"
                  # --- SEGUNDA LINHA ---
                  b:
                    slot: 2
                """);
        assertFalse(text.contains("copie este com outro nome.\n\n# Permissão para abrir. ''"), text);
        assertEquals(1, text.split("Permissão para abrir", -1).length - 1);
        assertTrue(text.contains("\nsize: 9\nextra: 1\n\n# ===="), text);
        assertTrue(text.endsWith("""
                facing:
                  # --- PRIMEIRA LINHA ---
                  a:
                    slot: 1
                    lore:
                    - "# texto"

                  # --- SEGUNDA LINHA ---
                  b:
                    slot: 2
                """), text);
        assertEquals(text, this.comments.add(text));
    }

    @Test
    void commandsOfEarlierVersionsAreWrittenInTheNewFormat() throws IOException {
        String buttons = """
                facing:
                  a:
                    left-command: "sudo {player} /tags"
                    right-command: "give {player} stone"
                  b:
                    left-command: "sudo {player} oi"
                    right-command: ""
                """;
        String rule = "# Nos comandos: \"sudo {player} /comando\" = o jogador executa; "
                + "sem \"sudo {player}\" = o console executa.\n";
        Path old = Files.writeString(this.folder.resolve("old.yml"), "# meu\n" + rule + buttons);
        Path plain = Files.writeString(this.folder.resolve("plain.yml"), buttons);
        this.comments.update(this.folder.toFile(), NOPLogger.NOP_LOGGER);

        // It said that a plain command was of the console, so it goes on being.
        String text = Files.readString(old);
        assertTrue(text.startsWith("# meu\n# Nos comandos: \"/comando\" = o jogador executa;"), text);
        assertTrue(text.contains("clique-esquerdo: \"/tags\"\n    clique-direito: \"console: give {player} stone\"\n"), text);
        assertTrue(text.contains("clique-esquerdo: \"sudo {player} oi\"\n    clique-direito: \"\"\n"), text);
        assertTrue(Files.readString(plain)
                .contains("clique-esquerdo: \"/tags\"\n    clique-direito: \"give {player} stone\"\n"));
        this.comments.update(this.folder.toFile(), NOPLogger.NOP_LOGGER);
        assertEquals(text, Files.readString(old));
    }

    @Test
    void commentedAndInvalidFilesAreLeftAsTheyAre() throws IOException {
        Path own = Files.writeString(this.folder.resolve("meu.yml"), "# meu\nsize: 9\n");
        Path broken = Files.writeString(this.folder.resolve("ruim.yml"), "size: [");
        Path plain = Files.writeString(this.folder.resolve("a.yml"), "size: 9\n");
        this.comments.update(this.folder.toFile(), NOPLogger.NOP_LOGGER);
        assertEquals("# meu\ntamanho: 9\n", Files.readString(own));
        assertEquals("size: [", Files.readString(broken));
        assertTrue(Files.readString(plain).endsWith("# Quantidade de espaços: 9, 18, 27, 36, 45 ou 54.\ntamanho: 9\n"));
    }
}
