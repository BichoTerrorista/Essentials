package essentials.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import essentials.Essentials;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class CustomPlaceholdersTest {

    private JavaPlugin plugin;
    private CustomPlaceholders custom;

    @BeforeEach
    void setUp() {
        MockBukkit.mock();
        this.plugin = MockBukkit.load(Essentials.class);
        this.custom = new CustomPlaceholders(this.plugin);
        this.custom.prepare().run();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private String tag(String has) {
        return this.custom.resolve("status_voo",
                text -> text.replace("%player_is_flying%", has));
    }

    @Test
    void theExampleChoosesBetweenTheTwoTexts() {
        for (String empty : new String[] {"", " ", "false", "No", "&cNão", "§x§f§f§0§0§0§0", "%player_is_flying%"}) {
            assertEquals("§7No chão", tag(empty), empty);
        }
        for (String has : new String[] {"true", "yes", "Sim", "ABC"}) {
            assertEquals("§aVoando", tag(has), has);
        }
        assertNull(this.custom.resolve("outro", text -> text));
    }

    @Test
    void readsColorsAndStopsPlaceholdersThatUseThemselves() throws IOException {
        Files.writeString(new File(this.plugin.getDataFolder(), "personalizados/placeholders.yml").toPath(), """
                custom-placeholders:
                  a: {placeholder: Cor, from: x, return-empty: '&#ff00AAoi &lx'}
                  b: {placeholder: volta, from: '%essentials_volta%', return-empty: fim, return-has: erro}
                  c: {placeholder: '%errado%', return-empty: x}
                  d: {placeholder: ''}
                """);
        this.custom.prepare().run();

        assertEquals("§x§f§f§0§0§A§Aoi §lx", this.custom.resolve("cor", text -> text));
        assertEquals("fim", this.custom.resolve("volta", this::loop));
        assertNull(this.custom.resolve("%errado%", text -> text));
    }

    private String loop(String text) {
        return text.equals("%essentials_volta%") ? this.custom.resolve("volta", this::loop) : text;
    }
}
