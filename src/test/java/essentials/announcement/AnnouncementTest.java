package essentials.announcement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import essentials.Essentials;
import essentials.announcement.AnnouncementSettings.Announcement;
import essentials.message.Links;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.SplittableRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class AnnouncementTest {

    private ServerMock server;
    private Essentials plugin;

    @BeforeEach
    void setUp() throws Exception {
        this.server = MockBukkit.mock();
        this.plugin = MockBukkit.load(Essentials.class);
        for (String file : List.of("sistemas/tab.yml", "sistemas/scoreboard.yml")) {
            // MockBukkit has no list names nor scoreboards of its own.
            File target = new File(this.plugin.getDataFolder(), file);
            Files.writeString(target.toPath(), Files.readString(target.toPath()).replace("ativado: true", "ativado: false"));
        }
        assertTrue(this.plugin.reload());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private AnnouncementSettings read(String text) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return AnnouncementSettings.from(yaml, this.plugin.getSLF4JLogger());
    }

    private Announcement one(String options) throws Exception {
        return read("anuncios:\n  a:\n    " + options.replace("\n", "\n    ")).announcements().getFirst();
    }

    private void use(String text) throws IOException {
        Files.writeString(new File(this.plugin.getDataFolder(), "sistemas/anuncios.yml").toPath(), text);
        assertTrue(this.plugin.reload());
    }

    private static String plain(Component text) {
        return text == null ? null : PlainTextComponentSerializer.plainText().serialize(text);
    }

    private static List<String> chat(PlayerMock player) {
        List<String> all = new ArrayList<>();
        for (Component text = player.nextComponentMessage(); text != null; text = player.nextComponentMessage()) {
            all.add(plain(text));
        }
        return all;
    }

    @Test
    void theTitleBreaksIntoTheSubtitleHoweverItIsWritten() throws Exception {
        for (String title : List.of("'Um\\nl dois'", "\"Um\\nl dois\"", "'Um/nl dois'", "'Um /nl dois'", "'Um<nl>dois'",
                "'Um\\ndois'", "\"Um\\ndois\"")) {
            Announcement read = one("titulo: " + title);
            assertEquals("Um", read.title(), title);
            assertEquals("dois", read.subtitle(), title);
        }
        assertEquals("Use /nlogin", one("titulo: 'Use /nlogin'").title());
        assertEquals("a b", one("actionbar: 'a\\nl b'").actionbar());
    }

    @Test
    void aBlankLineIsSentButAnEmptyListIsNot() throws Exception {
        assertEquals("", one("chat:\n  - ''").chat());
        assertEquals("<newline>oi<newline>", one("chat:\n  - ''\n  - 'oi'\n  - ''").chat());
        assertNull(one("chat: []\ntitulo: 'x'").chat());
        assertNull(one("chat: ''\ntitulo: 'x'").chat());
        assertTrue(read("anuncios:\n  a:\n    chat: []\n    titulo: ''").announcements().isEmpty());
    }

    @Test
    void addressesOpenWhenClicked() {
        String json = GsonComponentSerializer.gson().serialize(
                Links.clickable(Component.text("Loja: https://exemplo.com/x aqui")));
        assertTrue(json.contains("open_url"), json);
    }

    @Test
    void theOrderIsTheOneOfTheFile() throws Exception {
        List<Announcement> all = read("""
                anuncios:
                  a: {ordem: 3, titulo: a}
                  b: {ordem: 1, titulo: b}
                  c: {ordem: 2, titulo: c}
                  d: {titulo: d}
                """).announcements();
        AnnouncementQueue queue = new AnnouncementQueue(new SplittableRandom(1));
        StringBuilder order = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            order.append(queue.next(all, false).id());
        }
        assertEquals("bcadbcad", order.toString());
    }

    @Test
    void randomNeverRepeatsBeforeAllAppeared() throws Exception {
        List<Announcement> all = read("anuncios: {a: {titulo: a}, b: {titulo: b}, c: {titulo: c}, d: {titulo: d}}")
                .announcements();
        AnnouncementQueue queue = new AnnouncementQueue(new SplittableRandom(7));
        String last = "";
        HashSet<String> rounds = new HashSet<>();
        for (int round = 0; round < 500; round++) {
            StringBuilder order = new StringBuilder();
            for (int i = 0; i < all.size(); i++) {
                String id = queue.next(all, true).id();
                assertNotEquals(last, id);
                assertFalse(order.toString().contains(id));
                order.append(id);
                last = id;
            }
            rounds.add(order.toString());
        }
        assertEquals(24, rounds.size(), "every order comes up");
        // The only one left after a reload still appears.
        assertEquals("a", queue.next(all.subList(0, 1), true).id());
        assertEquals("a", queue.next(all.subList(0, 1), true).id());
    }

    @Test
    void itComesOffAndOnceOnEveryoneGetsItEveryDelay() throws Exception {
        PlayerMock player = this.server.addPlayer("Steve");
        chat(player);
        this.server.getScheduler().performTicks(7000);
        assertEquals(List.of(), chat(player), "the file comes switched off");

        String text = """
                ativado: true
                aleatorio: false
                intervalo: 10
                anuncios:
                  a:
                    ordem: 1
                    chat:
                      - ''
                      - 'Oi {player}, somos {online}'
                    titulo: 'Cima\\nl baixo'
                    actionbar: ''
                  b:
                    ordem: 2
                    actionbar: 'barra'
                """;
        use(text);
        while (player.nextActionBar() != null) {
            // What joining showed.
        }
        this.server.getScheduler().performTicks(195);
        assertEquals(List.of(), chat(player));
        // A reload that keeps the time does not start the countdown over.
        assertTrue(this.plugin.reload());
        this.server.getScheduler().performTicks(10);
        assertEquals(List.of("\nOi Steve, somos 1"), chat(player));
        assertNull(player.nextActionBar(), "an empty action bar is not sent");

        this.server.getScheduler().performTicks(200);
        assertEquals(List.of(), chat(player));
        assertEquals("barra", plain(player.nextActionBar()));
    }
}
