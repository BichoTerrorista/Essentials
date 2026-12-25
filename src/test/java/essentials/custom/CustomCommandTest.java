package essentials.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import essentials.Essentials;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/** Every test uses /fazenda, the one registered by the file that comes with the plugin. */
class CustomCommandTest {

    private ServerMock server;
    private Essentials plugin;
    /** MockBukkit only chats what a player is made to run; the server runs the lines that start with "/". */
    private final List<String> typed = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() throws IOException {
        this.server = MockBukkit.mock();
        this.plugin = MockBukkit.load(Essentials.class);
        // MockBukkit does not implement the number format of a sidebar.
        for (String name : List.of("sistemas/tab.yml", "sistemas/scoreboard.yml")) {
            File file = new File(this.plugin.getDataFolder(), name);
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            yaml.set("ativado", false);
            yaml.save(file);
        }
        assertTrue(this.plugin.reload());
        this.server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onChat(AsyncChatEvent event) {
                CustomCommandTest.this.typed.add(PlainTextComponentSerializer.plainText().serialize(event.message()));
            }
        }, this.plugin);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private boolean use(String text) throws IOException {
        Files.writeString(new File(this.plugin.getDataFolder(), "personalizados/comandos.yml").toPath(), text);
        return this.plugin.reload();
    }

    private PlayerMock player() {
        PlayerMock player = this.server.addPlayer();
        clear(player);
        return player;
    }

    private static void clear(PlayerMock player) {
        while (player.nextMessage() != null) {
            // Only what comes next matters.
        }
    }

    private List<String> typed() {
        this.server.getScheduler().performTicks(2);
        this.server.getScheduler().waitAsyncTasksFinished();
        this.server.getScheduler().waitAsyncEventsFinished();
        return this.typed;
    }

    @Test
    void theExampleMakesThePlayerRunAnotherCommand() {
        PlayerMock player = player();
        assertTrue(player.performCommand("fazenda"));
        assertEquals(List.of("/irwarp fazenda"), typed());
        assertNull(player.nextMessage());
    }

    @Test
    void sendsTheMessagesToThePlayerAndToEveryone() throws IOException {
        assertTrue(use("""
                Commands:
                  antigo:
                    Command: ''
                  c1:
                    Command: 'fazenda|roca'
                    Chat: |
                      &aOi {player}: {args}
                    broadcast:
                      Chat: '&e{player} usou'
                    Argumento: true
                    Uso: '&cUse: /fazenda <texto>'
                    ForceCommand: 'warp {args}'
                    Discord:
                      Ativar: true
                """));
        PlayerMock player = player();
        PlayerMock other = player();
        clear(player);

        player.performCommand("fazenda");
        assertTrue(player.nextMessage().endsWith("Use: /fazenda <texto>"));
        assertNull(other.nextMessage());

        // What the player writes is shown as it is, never as formatting.
        player.performCommand("fazenda <red>a &cb");
        assertTrue(player.nextMessage().endsWith("Oi " + player.getName() + ": <red>a &cb"));
        assertTrue(player.nextMessage().endsWith(player.getName() + " usou"));
        assertTrue(other.nextMessage().endsWith(player.getName() + " usou"));
        assertEquals(List.of("/warp <red>a &cb"), typed());
    }

    @Test
    void permissionIsRequiredAndCommandsWithoutEndAreIgnored() throws IOException {
        assertTrue(use("""
                Commands:
                  c1: {Command: fazenda, Permission: x.y, Chat: oi, ForceCommand: /Outro 1}
                  c2: {Command: outro, ForceCommand: /fazenda}
                """));
        PlayerMock player = player();
        player.performCommand("fazenda");
        assertTrue(player.nextMessage().contains("não tem permissão"));
        player.addAttachment(this.plugin, "x.y", true);
        player.performCommand("fazenda");
        assertTrue(player.nextMessage().endsWith("oi"));
        assertEquals(List.of(), typed());
    }

    @Test
    void brokenFileKeepsTheCommandsOfBefore() throws IOException {
        assertFalse(use("Commands: ["));
        player().performCommand("fazenda");
        assertEquals(List.of("/irwarp fazenda"), typed());
    }
}
