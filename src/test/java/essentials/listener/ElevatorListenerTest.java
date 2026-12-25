package essentials.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import essentials.Essentials;
import io.papermc.paper.entity.TeleportFlag;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class ElevatorListenerTest {

    private ServerMock server;
    private Essentials plugin;
    private World world;
    private PlayerMock player;
    private final List<String> titles = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        this.server = MockBukkit.mock();
        this.world = this.server.addSimpleWorld("world");
        this.plugin = MockBukkit.load(Essentials.class);
        for (String file : List.of("sistemas/tab.yml", "sistemas/scoreboard.yml")) {
            replace(file, "ativado: true", "ativado: false");
            this.plugin.reload();
        }
        // MockBukkit does not have the asynchronous teleport.
        this.player = new PlayerMock(this.server, "Steve") {
            @Override
            public CompletableFuture<Boolean> teleportAsync(Location to, PlayerTeleportEvent.TeleportCause cause,
                    TeleportFlag... flags) {
                return CompletableFuture.completedFuture(teleport(to, cause));
            }

            @Override
            public void showTitle(Title title) {
                titles.add(plain(title.title()) + "/" + plain(title.subtitle()));
            }
        };
        this.server.addPlayer(this.player);
        this.world.getBlockAt(0, 10, 0).setType(Material.IRON_BLOCK);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void replace(String file, String from, String to) throws Exception {
        File path = new File(this.plugin.getDataFolder(), file);
        String text = Files.readString(path.toPath());
        assertTrue(text.contains(from));
        Files.writeString(path.toPath(), text.replace(from, to));
    }

    private void walk(double x, double y, double z) {
        Location from = this.player.getLocation();
        Location to = new Location(this.world, x, y, z);
        this.player.setLocation(to);
        this.server.getPluginManager().callEvent(new PlayerMoveEvent(this.player, from, to));
    }

    private void jump() {
        Location at = this.player.getLocation();
        this.server.getPluginManager().callEvent(new PlayerJumpEvent(this.player, at, at.clone().add(0, 0.42, 0)));
        this.server.getScheduler().performTicks(2);
    }

    private void sneak() {
        this.server.getPluginManager().callEvent(new PlayerToggleSneakEvent(this.player, true));
        this.server.getScheduler().performTicks(2);
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private List<String> bars() {
        List<String> texts = new ArrayList<>();
        for (BossBar bar : this.player.activeBossBars()) {
            texts.add(plain(bar.name()));
        }
        return texts;
    }

    @Test
    void theBarNeedsAnotherFloor() {
        walk(0.5, 11, 0.5);
        assertEquals(List.of(), bars());

        this.world.getBlockAt(0, 20, 0).setType(Material.IRON_BLOCK);
        walk(3.5, 11, 0.5);
        walk(0.5, 11, 0.5);
        assertEquals(List.of("Andar: 1 de 2"), bars());

        // Still there during a jump, gone after leaving the block.
        walk(0.5, 12.2, 0.5);
        assertEquals(1, bars().size());
        walk(1.5, 11, 0.5);
        assertEquals(List.of(), bars());
    }

    @Test
    void aFloorWithoutRoomDoesNotCount() {
        this.world.getBlockAt(0, 11 + 2, 0).setType(Material.IRON_BLOCK);
        this.world.getBlockAt(0, 11 + 4, 0).setType(Material.STONE);
        walk(0.5, 11, 0.5);
        assertEquals(List.of(), bars());
    }

    @Test
    void jumpingGoesUpAndSneakingDown() throws Exception {
        replace("config.yml", "elevador-espera: 0.7", "elevador-espera: 0");
        assertTrue(this.plugin.reload());
        this.world.getBlockAt(0, 20, 0).setType(Material.IRON_BLOCK);
        this.world.getBlockAt(0, 30, 0).setType(Material.IRON_BLOCK);
        walk(0.3, 11, 0.7);

        jump();
        assertEquals(21, this.player.getLocation().getY());
        assertEquals(0.5, this.player.getLocation().getX());
        assertEquals(List.of("Andar: 2 de 3"), bars());
        assertEquals("▲ SUBINDO ▲/Elevador acionado!", this.titles.getLast());

        jump();
        assertEquals(31, this.player.getLocation().getY());
        jump();
        assertEquals(31, this.player.getLocation().getY());
        sneak();
        assertEquals(21, this.player.getLocation().getY());
        assertEquals(List.of("Andar: 2 de 3"), bars());
    }

    @Test
    void tooFarOrTooSoonOrTurnedOffDoesNothing() throws Exception {
        this.world.getBlockAt(0, 71, 0).setType(Material.IRON_BLOCK);
        walk(0.5, 11, 0.5);
        jump();
        assertEquals(11, this.player.getLocation().getY());

        this.world.getBlockAt(0, 20, 0).setType(Material.IRON_BLOCK);
        jump();
        assertEquals(21, this.player.getLocation().getY());
        sneak();
        assertEquals(21, this.player.getLocation().getY());

        replace("config.yml", "elevador-ativado: true", "elevador-ativado: false");
        assertTrue(this.plugin.reload());
        assertEquals(List.of(), bars());
        walk(3.5, 11, 0.5);
        walk(0.5, 11, 0.5);
        assertEquals(List.of(), bars());
    }

    @Test
    void anOldConfigGetsTheOptionsAndKeepsTheRest() throws Exception {
        File file = new File(this.plugin.getDataFolder(), "config.yml");
        String full = Files.readString(file.toPath());
        int start = full.indexOf("# ====", full.indexOf("home-mundos-proibidos:"));
        int end = full.indexOf("# ====", full.indexOf("elevador-som:"));
        String old = (full.substring(0, start) + full.substring(end))
                .replace("vagas-limite: 300", "# minha nota\nvagas-limite:   42 # meu limite");
        Files.writeString(file.toPath(), old);

        assertTrue(this.plugin.reload());

        String expected = full.replace("vagas-limite: 300", "# minha nota\nvagas-limite:   42 # meu limite");
        assertEquals(expected, Files.readString(file.toPath()));
        assertFalse(new File(this.plugin.getDataFolder(), "config-antigo.yml").exists());
        assertTrue(this.plugin.settings().elevator().enabled());
    }
}
