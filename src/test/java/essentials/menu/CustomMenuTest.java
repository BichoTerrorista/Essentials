package essentials.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import essentials.Essentials;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class CustomMenuTest {

    private ServerMock server;
    private Essentials plugin;

    @BeforeEach
    void setUp() throws IOException {
        this.server = MockBukkit.mock();
        this.plugin = MockBukkit.load(Essentials.class);
        // /lojacash is registered by the example, which this file replaces.
        Files.delete(menus().resolve("MenuCash.yml"));
        write("Kits.yml", """
                command: 'lojacash|kit'
                permission: ''
                name: '&8[&3Kits&8] &nMenu'
                size: 27
                facing:
                  gm:
                    slot: 11
                    left-command: 'sudo {player} /gm 1'
                    right-command: 'console: gm 2 {player}'
                    material: STONE_PICKAXE
                    glow: true
                    name: '&7Oi {player}'
                    lore:
                    - ''
                    - '&a▸ Use &f/kit <nome>'
                  parado:
                    slot: 12
                    left-command: ''
                    right-command: ''
                    material: 'BLAZE_POWDER'
                    name: '&eEm breve'
                  cabeca:
                    slot: 13
                    material: '70d969cd8c8b2916b26a197253e3adfe9853720494f22be19a083bf184f9c2bc'
                    name: '&aVIP'
                  fora:
                    slot: 27
                    material: STONE
                  errado:
                    slot: 1
                    material: NAO_EXISTE
                """);
        // MockBukkit does not implement the number format of a sidebar.
        for (String name : List.of("sistemas/tab.yml", "sistemas/scoreboard.yml")) {
            File file = new File(this.plugin.getDataFolder(), name);
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            yaml.set("ativado", false);
            yaml.save(file);
        }
        assertTrue(this.plugin.reload());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private Path menus() {
        return new File(this.plugin.getDataFolder(), "personalizados/menus").toPath();
    }

    private void write(String name, String text) throws IOException {
        Files.writeString(menus().resolve(name), text);
    }

    private PlayerMock player(String command) {
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);
        while (player.nextMessage() != null) {
            // Leaves only what the command answers.
        }
        player.performCommand(command);
        return player;
    }

    private static Inventory open(PlayerMock player) {
        return player.getOpenInventory().getTopInventory();
    }

    private static boolean inMenu(PlayerMock player) {
        return open(player) != null && open(player).getHolder() instanceof CustomMenuHolder;
    }

    private boolean clickCancelled(PlayerMock player, int slot, ClickType type) {
        var event = new InventoryClickEvent(player.getOpenInventory(), InventoryType.SlotType.CONTAINER,
                slot, type, InventoryAction.PICKUP_ALL);
        this.server.getPluginManager().callEvent(event);
        return event.isCancelled();
    }

    @Test
    void showsTheItemsOfTheFile() {
        PlayerMock player = player("lojacash");
        assertTrue(inMenu(player));
        assertEquals(27, open(player).getSize());

        ItemStack item = open(player).getItem(11);
        assertNotNull(item);
        assertEquals(Material.STONE_PICKAXE, item.getType());
        var meta = item.getItemMeta();
        var plain = PlainTextComponentSerializer.plainText();
        assertEquals("Oi " + player.getName(), plain.serialize(meta.displayName()));
        assertEquals(TextDecoration.State.FALSE, meta.displayName().decoration(TextDecoration.ITALIC));
        assertEquals(List.of("", "▸ Use /kit <nome>"), meta.lore().stream().map(plain::serialize).toList());
        assertTrue(meta.getEnchantmentGlintOverride());
        assertEquals(Material.PLAYER_HEAD, open(player).getItem(13).getType());
        // A mistake in an item leaves only that item out.
        assertNull(open(player).getItem(1));
    }

    @Test
    void clicksRunTheCommandOnceAndCloseTheMenu() {
        List<String> typed = new CopyOnWriteArrayList<>();
        this.server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onCommand(PlayerCommandPreprocessEvent event) {
                // MockBukkit also calls the event, without the "/", for performCommand; the server does not.
                if (event.getMessage().startsWith("/")) {
                    typed.add(event.getMessage());
                }
            }
        }, this.plugin);
        PlayerMock player = player("lojacash");
        assertTrue(clickCancelled(player, 11, ClickType.LEFT));
        assertTrue(clickCancelled(player, 11, ClickType.LEFT));
        this.server.getScheduler().performTicks(2);
        assertEquals(List.of("/gm 1"), typed);
        assertEquals(GameMode.CREATIVE, player.getGameMode());
        assertFalse(inMenu(player));

        player.performCommand("lojacash");
        assertTrue(clickCancelled(player, 11, ClickType.RIGHT));
        this.server.getScheduler().performTicks(5);
        assertEquals(GameMode.ADVENTURE, player.getGameMode());
        assertEquals(1, typed.size());
        assertFalse(inMenu(player));
    }

    @Test
    void nothingCanBeTakenAndAButtonWithoutCommandKeepsTheMenuOpen() {
        PlayerMock player = player("lojacash");
        assertTrue(clickCancelled(player, 12, ClickType.LEFT));
        assertTrue(clickCancelled(player, 30, ClickType.SHIFT_LEFT));
        assertTrue(clickCancelled(player, 11, ClickType.NUMBER_KEY));
        this.server.getScheduler().performTicks(2);
        assertTrue(inMenu(player));

        this.server.getPluginManager().disablePlugin(this.plugin);
        assertFalse(inMenu(player));
    }

    @Test
    void aButtonOpensAnotherMenuThatNeedsNoCommand() throws IOException {
        write("Kits.yml", """
                command: "lojacash"
                size: 9
                facing:
                  a:
                    slot: 0
                    left-command: "open: Outro.yml"
                    right-command: "OPEN:outro"
                    material: "STONE"
                  b:
                    slot: 1
                    left-command: "open: naoexiste.yml"
                    material: "STONE"
                """);
        write("Outro.yml", "command: \"\"\npermission: \"menu.outro\"\nsize: 18\n");
        assertTrue(this.plugin.reload());
        PlayerMock player = player("lojacash");
        for (ClickType type : List.of(ClickType.LEFT, ClickType.RIGHT)) {
            clickCancelled(player, 0, type);
            this.server.getScheduler().performTicks(2);
            assertTrue(inMenu(player));
            assertEquals(18, open(player).getSize());
            player.performCommand("lojacash");
            assertEquals(9, open(player).getSize());
        }
        clickCancelled(player, 1, ClickType.LEFT);
        this.server.getScheduler().performTicks(2);
        assertFalse(inMenu(player));

        player.setOp(false);
        player.performCommand("lojacash");
        clickCancelled(player, 0, ClickType.LEFT);
        this.server.getScheduler().performTicks(2);
        assertFalse(inMenu(player));
        assertTrue(player.nextMessage().contains("não tem permissão"));
    }

    @Test
    void sharesTheNameOfACommandOfThePlugin() {
        PlayerMock player = player("kit");
        assertTrue(inMenu(player));
        player.closeInventory();

        player.performCommand("kit naoexiste");
        assertFalse(inMenu(player));
        assertTrue(player.nextMessage().contains("não existe"));
        // Another name of the same command, which no menu asked for.
        player.performCommand("kits");
        assertFalse(inMenu(player));
    }

    @Test
    void permissionAndBrokenFilesAreRespected() throws IOException {
        write("Kits.yml", "command: lojacash\npermission: menu.x\nsize: 9\n");
        write("Ruim.yml", "a: [");
        write("SemComando.yml", "name: x\n");
        assertTrue(this.plugin.reload());

        PlayerMock player = player("lojacash");
        assertTrue(inMenu(player));
        player.closeInventory();
        player.setOp(false);
        player.performCommand("lojacash");
        assertFalse(inMenu(player));
        assertTrue(player.nextMessage().contains("não tem permissão"));
        // The example was deleted by the admin and stays that way.
        assertFalse(Files.exists(menus().resolve("MenuCash.yml")));
    }
}
