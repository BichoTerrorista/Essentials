package essentials;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent;
import essentials.board.ScoreboardSettings;
import essentials.command.item.ItemInfoCommand;
import essentials.command.spawner.MobSpawnerCommand;
import java.net.InetAddress;
import java.util.UUID;
import org.bukkit.entity.EntityType;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import essentials.command.gamemode.GameModeCommand;
import essentials.config.DatabaseSettings;
import essentials.home.HomeService;
import essentials.kit.KitClaims;
import essentials.storage.BackgroundWriter;
import essentials.storage.Database;
import essentials.storage.PlayerPrefs;
import essentials.whitelist.WhitelistService;
import essentials.kit.Durations;
import essentials.nick.NickService;
import essentials.kit.KitEditorHolder;
import essentials.kit.KitService;
import essentials.message.MessageStyle;
import essentials.message.Messages;
import io.papermc.paper.entity.TeleportFlag;
import java.util.Arrays;
import essentials.spawner.SpawnerSettings;
import org.bukkit.entity.Item;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.FurnaceRecipe;
import java.io.File;
import java.lang.reflect.Field;
import essentials.config.FileLayout;
import java.sql.Statement;
import java.sql.ResultSet;
import java.sql.DriverManager;
import java.sql.Connection;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.GameMode;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EnderPearl;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffectType;
import essentials.hook.Money;
import essentials.listener.DeathLossListener;
import org.bukkit.ExplosionResult;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.block.BlockExplodeEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class EssentialsTest {

    private ServerMock server;
    private Essentials plugin;

    @BeforeEach
    void setUp() {
        this.server = MockBukkit.mock();
        this.plugin = MockBukkit.load(Essentials.class);
        // The welcome text would be in front of the messages the tests read.
        try {
            edit("config.yml", "boas-vindas-chat", "");
            edit("config.yml", "boas-vindas-comandos", List.of());
            // MockBukkit does not implement the number format of a sidebar, which the default file uses.
            edit("config.yml", "protecao-comandos-ativado", false);
            edit("sistemas/tab.yml", "ativado", false);
            edit("sistemas/scoreboard.yml", "ativado", false);
            edit("sistemas/scoreboard.yml", "ocultar-numeros", false);
        } catch (IOException | InvalidConfigurationException exception) {
            throw new IllegalStateException(exception);
        }
        this.plugin.reload();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private GameModeCommand gameMode() {
        return (GameModeCommand) this.plugin.commands().getFirst();
    }

    private void edit(String path, String key, Object value) throws IOException, InvalidConfigurationException {
        File file = new File(this.plugin.getDataFolder(), path);
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(file);
        yaml.set(key, value);
        yaml.save(file);
    }

    /** Puts in place a file as it came before the names were standardized. */
    private void legacy(String path) throws IOException {
        try (java.io.InputStream old = this.plugin.getResource("idiomas/antigo/" + path)) {
            Files.write(new File(this.plugin.getDataFolder(), path).toPath(), old.readAllBytes());
        }
    }

    private static String plain(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    @Test
    void createsOneFilePerCommand() {
        assertTrue(new File(this.plugin.getDataFolder(), "config.yml").exists());
        assertTrue(new File(this.plugin.getDataFolder(), "comandos/gamemode.yml").exists());
        assertEquals("gm", gameMode().config().name());
        assertEquals(List.of("gamemode"), gameMode().config().aliases());
        assertEquals(List.of("0", "1", "2", "3", "s", "c", "a", "sp"), gameMode().modes().suggestions());
        assertEquals(Optional.of(GameMode.CREATIVE), gameMode().modes().resolve("Criativo"));
    }

    @Test
    void reloadAppliesEditedValues() throws Exception {
        edit("comandos/gamemode.yml", "permissoes.usar", "staff.gm");
        edit("comandos/gamemode.yml", "mensagens.uso", "&cUse /{comando}");

        assertTrue(this.plugin.reload());

        assertEquals("staff.gm", gameMode().config().usePermission());
        assertTrue(plain(gameMode().config().messages().component(null, "uso")).startsWith("Use /"));
    }

    @Test
    void brokenFileKeepsPreviousConfiguration() throws Exception {
        edit("config.yml", "morte-item-vazio", "novo");
        Files.writeString(new File(this.plugin.getDataFolder(), "comandos/gamemode.yml").toPath(), "a: [");

        assertFalse(this.plugin.reload());

        assertEquals("as mãos", this.plugin.settings().rules().emptyHandName());
        assertEquals("gm", gameMode().config().name());
    }

    @Test
    void changesOwnGameModeThroughTheCommand() {
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);

        player.performCommand("gm 1");
        this.server.getScheduler().performTicks(1);

        assertEquals(GameMode.CREATIVE, player.getGameMode());
    }

    @Test
    void deniesPlayersWithoutPermission() {
        PlayerMock player = this.server.addPlayer();
        GameMode before = player.getGameMode();

        player.performCommand("gamemode 1");
        this.server.getScheduler().performTicks(1);

        assertEquals(before, player.getGameMode());
        assertTrue(plain(player.nextComponentMessage()).contains("Moderador"));
    }

    @Test
    void joinMessageIsHiddenWhenEmptyAndCustomOtherwise() throws Exception {
        PlayerMock player = this.server.addPlayer();

        PlayerJoinEvent hidden = new PlayerJoinEvent(player, Component.text("vanilla"));
        this.server.getPluginManager().callEvent(hidden);
        assertNull(hidden.joinMessage());

        edit("config.yml", "entrada-mensagem", "&a+ {player}");
        assertTrue(this.plugin.reload());

        PlayerJoinEvent custom = new PlayerJoinEvent(player, Component.text("vanilla"));
        this.server.getPluginManager().callEvent(custom);
        assertEquals("+ " + player.getName(), plain(custom.joinMessage()));
    }

    @Test
    void readsTheServerRules() {
        var rules = this.plugin.settings().rules();
        assertEquals(java.util.Map.of("pl", 5), rules.commandDelays());
        assertTrue(rules.bannedItems().contains(Material.BEDROCK));
        assertTrue(rules.blockedCrafts().contains(Material.TNT));
        assertEquals(5.0, rules.headDropChance());
    }

    @Test
    void delayedCommandIsCancelledOnTheSecondUse() {
        PlayerMock player = this.server.addPlayer();
        PlayerCommandPreprocessEvent first = new PlayerCommandPreprocessEvent(player, "/pl");
        PlayerCommandPreprocessEvent second = new PlayerCommandPreprocessEvent(player, "/pl");

        this.server.getPluginManager().callEvent(first);
        this.server.getPluginManager().callEvent(second);

        assertFalse(first.isCancelled());
        assertTrue(second.isCancelled());
    }

    @Test
    void hatMovesOneItemToTheHeadAndRespectsTheBlockedList() {
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);
        player.getInventory().setItemInMainHand(ItemStack.of(Material.STONE, 3));

        player.performCommand("hat");
        this.server.getScheduler().performTicks(1);

        assertEquals(Material.STONE, player.getInventory().getHelmet().getType());
        assertEquals(1, player.getInventory().getHelmet().getAmount());
        assertEquals(2, player.getInventory().getItemInMainHand().getAmount());

        player.getInventory().setItemInMainHand(ItemStack.of(Material.IRON_BOOTS));
        player.performCommand("hat");
        this.server.getScheduler().performTicks(1);

        assertEquals(Material.STONE, player.getInventory().getHelmet().getType());
    }
    @Test
    void emptyPermissionOpensTheCommandToEveryone() throws Exception {
        PlayerMock player = this.server.addPlayer();
        edit("comandos/gamemode.yml", "permissoes.usar", "");
        assertTrue(this.plugin.reload());

        player.performCommand("gm 1");
        this.server.getScheduler().performTicks(1);

        assertEquals(GameMode.CREATIVE, player.getGameMode());
    }

    /** Every command with every permission left blank, as a player that has none. */
    @Test
    void everyBlankPermissionOpensItsCommand() throws Exception {
        PlayerMock player = this.server.addPlayer();
        for (File file : new File(this.plugin.getDataFolder(), "comandos").listFiles()) {
            String text = Files.readString(file.toPath());
            Files.writeString(file.toPath(), text.replaceAll("\"essentials\\.[^\"]*\"", "\"\""));
        }
        List<String> closed = this.plugin.commands().stream().map(command -> command.config())
                .filter(config -> !essentials.command.CommandConfig.allowed(player, config.usePermission())).map(config -> config.name()).toList();
        assertFalse(closed.isEmpty());
        assertTrue(this.plugin.reload());
        assertEquals(List.of(), this.plugin.commands().stream().map(command -> command.config())
                .filter(config -> !essentials.command.CommandConfig.allowed(player, config.usePermission())).map(config -> config.name()).toList());
    }

    @Test
    void emptyMessageIsNotSent() throws Exception {
        PlayerMock player = this.server.addPlayer();
        edit("comandos/gamemode.yml", "mensagens.sem-permissao", "");
        assertTrue(this.plugin.reload());

        player.performCommand("gm 1");

        assertNull(player.nextComponentMessage());
    }

    @Test
    void lightIsOnAtJoinAndToggledByTheCommand() {
        PlayerMock player = this.server.addPlayer();
        assertTrue(player.getPotionEffect(PotionEffectType.NIGHT_VISION).isInfinite());

        player.performCommand("luz");
        this.server.getScheduler().performTicks(1);
        assertNull(player.getPotionEffect(PotionEffectType.NIGHT_VISION));

        player.performCommand("luz");
        this.server.getScheduler().performTicks(1);
        assertTrue(player.getPotionEffect(PotionEffectType.NIGHT_VISION).isInfinite());
    }

    @Test
    void nickChangesOnlyTheColorAndIsKept() throws Exception {
        PlayerMock player = this.server.addPlayer("Steve");
        player.setOp(true);

        player.performCommand("nick &e");
        assertEquals("§eSteve", shownName(player));
        player.performCommand("nick &eOutro");
        assertEquals("§eSteve", shownName(player));

        // Without the permission the normal name comes back, and the color returns with it.
        player.setOp(false);
        assertEquals("Steve", shownName(player));
        player.setOp(true);
        assertEquals("§eSteve", shownName(player));

        // Only the placeholder has the color.
        assertEquals("Steve", PlainTextComponentSerializer.plainText().serialize(player.displayName()));
        assertNull(player.displayName().color());

        this.plugin.onDisable();
        assertEquals("&e", storedNick());
    }

    @Test
    void nickResetIsForgotten() throws Exception {
        PlayerMock player = this.server.addPlayer("Steve");
        player.setOp(true);
        player.performCommand("nick <gradient:#FF0000:#0000FF>");
        assertNotEquals("Steve", shownName(player));

        player.performCommand("nick resetar");
        assertEquals("Steve", shownName(player));
        this.plugin.onDisable();
        assertNull(storedNick());
    }

    /** What %essentials_nick% answers. */
    private String shownName(PlayerMock player) throws ReflectiveOperationException {
        Field nicks = Essentials.class.getDeclaredField("nicks");
        nicks.setAccessible(true);
        return ((NickService) nicks.get(this.plugin)).placeholder(player);
    }

    private String storedNick() throws Exception {
        File file = new File(this.plugin.getDataFolder(), FileLayout.DATABASE);
        try (Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT color FROM nicks")) {
            return rows.next() ? rows.getString(1) : null;
        }
    }

    @Test
    void setSpawnIsSavedAndUsedBySpawn() {
        World world = this.server.addSimpleWorld("lobby");
        PlayerMock player = addTeleportingPlayer();
        player.setOp(true);
        player.teleport(new Location(world, 10, 70, -5));

        player.performCommand("setspawn");
        this.server.getScheduler().performTicks(5);
        this.plugin.onDisable();

        assertTrue(new File(this.plugin.getDataFolder(), "dados/locations.yml").exists());
        player.teleport(new Location(world, 100, 80, 100));
        player.performCommand("spawn");
        this.server.getScheduler().performTicks(5);
        assertEquals(10, player.getLocation().getBlockX());
    }

    private PlayerMock playerWith(String... permissions) {
        PlayerMock player = addTeleportingPlayer();
        for (String permission : permissions) {
            player.addAttachment(this.plugin, permission, true);
        }
        return player;
    }

    private int xAfter(PlayerMock player, String command) {
        player.teleport(new Location(player.getWorld(), 500, 80, 500));
        player.performCommand(command);
        this.server.getScheduler().performTicks(5);
        return player.getLocation().getBlockX();
    }

    @Test
    void thePlacesOfTheVipsAndTheShops() {
        World world = this.server.addSimpleWorld("lobby");
        PlayerMock admin = addTeleportingPlayer();
        admin.setOp(true);
        PlayerMock vip = playerWith("essentials.spawn.vip", "essentials.vip");
        PlayerMock normal = addTeleportingPlayer();

        assertEquals(500, xAfter(normal, "loja"), "not set yet");
        admin.teleport(new Location(world, 10, 70, 0));
        admin.performCommand("setspawn");
        assertEquals(10, xAfter(vip, "spawn"), "no VIP spawn yet");
        int x = 20;
        for (String command : List.of("setspawnvip", "setloja", "setlojavip")) {
            admin.teleport(new Location(world, x, 70, 0));
            admin.performCommand(command);
            normal.performCommand(command);
            x += 10;
        }
        this.server.getScheduler().performTicks(5);

        assertEquals(20, xAfter(vip, "spawn"));
        assertEquals(10, xAfter(normal, "spawn"));
        assertEquals(30, xAfter(normal, "loja"));
        assertEquals(30, xAfter(vip, "loja"));
        assertEquals(40, xAfter(vip, "vip"));
        assertEquals(500, xAfter(normal, "vip"), "needs the permission");

        this.plugin.onDisable();
        var saved = new essentials.place.PlaceService(this.plugin);
        saved.load();
        for (var place : essentials.place.Place.values()) {
            assertEquals(10 + 10 * place.ordinal(), saved.location(place).orElseThrow().getBlockX());
        }
    }

    @Test
    void theOldSpawnFilesBecomeOneWithTheSameValues() throws Exception {
        java.nio.file.Path folder = this.plugin.getDataFolder().toPath().resolve("comandos");
        java.nio.file.Path spawn = folder.resolve("spawn.yml");
        java.nio.file.Path setSpawn = folder.resolve("setspawn.yml");
        String fresh = Files.readString(spawn);
        // The names of before the standard in one, the current ones in the other.
        Files.writeString(spawn, """
                # minha nota
                ativado: true
                comando: "hub"
                aliases: ["a", "b"]
                permissoes:
                  usar: "meu.spawn"
                mensagens:
                  teleportado: "&aOi \\"tu\\" # sim"
                """);
        Files.writeString(setSpawn, """
                ativado: false
                comando: "setspawn"
                outros-nomes: []
                permissoes:
                  usar: "minha.permissao"
                mensagens:
                  spawn-definido: ""
                """);
        essentials.config.SpawnFiles.update(this.plugin);

        assertFalse(Files.exists(setSpawn));
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(spawn.toFile());
        assertEquals("hub", yaml.getString("spawn.comando"));
        assertEquals(List.of("a", "b"), yaml.getStringList("spawn.outros-nomes"));
        assertEquals("meu.spawn", yaml.getString("spawn.permissoes.usar"));
        assertEquals("essentials.spawn.vip", yaml.getString("spawn.permissoes.vip"));
        assertEquals("&aOi \"tu\" # sim", yaml.getString("spawn.mensagens.teleportado"));
        assertFalse(yaml.getBoolean("setspawn.ativado"));
        assertEquals(List.of(), yaml.getStringList("setspawn.outros-nomes"));
        assertEquals("minha.permissao", yaml.getString("setspawn.permissoes.usar"));
        assertEquals("", yaml.getString("setspawn.mensagens.spawn-definido"));
        assertTrue(yaml.getBoolean("setspawnvip.ativado"));
        String text = Files.readString(spawn);
        assertTrue(text.startsWith(fresh.substring(0, fresh.indexOf("spawn:\n"))), "keeps the comments of the file");

        // A second start changes nothing, and one on its own is enough.
        essentials.config.SpawnFiles.update(this.plugin);
        assertEquals(text, Files.readString(spawn));
        Files.delete(spawn);
        Files.writeString(setSpawn, "enabled: false\ncommand: \"setspawn\"\nmessages:\n  spawn-set: \"&aSpawn set at your position.\"\n");
        essentials.config.SpawnFiles.update(this.plugin);
        assertEquals(fresh.replace("setspawn:\n  ativado: true", "setspawn:\n  ativado: false"), Files.readString(spawn));
    }

    /** The names of the servers come with examples once; the ones the admin removed do not come back. */
    @Test
    void serverNamesAreAddedToAnOldFileOnlyOnce() throws Exception {
        java.nio.file.Path file = this.plugin.getDataFolder().toPath().resolve("comandos/online.yml");
        Files.writeString(file, "comando: \"online\"\nmensagens:\n  online: \"&eHá &f{quantidade} &ejogadores online.\"\n");
        var yaml = essentials.config.YamlFiles.load(this.plugin, "comandos/online.yml");
        assertEquals("&bLobby", yaml.getString("nomes-dos-servidores.lobby"));
        assertEquals("&eJogadores online: &f{quantidade}", yaml.getString("mensagens.online"));

        Files.writeString(file, Files.readString(file).replace("  lobby: \"&bLobby\"\n", "")
                .replace("survival: \"&aSurvival\"", "rankup: \"&cRank UP\""));
        String mine = Files.readString(file);
        essentials.config.YamlFiles.load(this.plugin, "comandos/online.yml");
        assertEquals(mine, Files.readString(file));
    }

    @Test
    void newOptionsAreAddedToOldFiles() throws Exception {
        edit("config.yml", "luz-ao-entrar", null);
        edit("config.yml", "morte-item-vazio", "meu punho");

        assertTrue(this.plugin.reload());

        String saved = Files.readString(new File(this.plugin.getDataFolder(), "config.yml").toPath());
        assertTrue(saved.contains("luz-ao-entrar: true"));
        assertTrue(saved.contains("meu punho"));
    }

    @Test
    void externalPlaceholdersKeepColorsButNotTags() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("mensagens.ola", "Oi %player_rank%!");
        Messages messages = Messages.from(yaml, "mensagens",
                new MessageStyle((viewer, token) -> "&c[<bold>VIP]"));

        assertEquals("Oi [<bold>VIP]!", plain(messages.component(null, "ola")));
    }

    @Test
    void tpAndTpHereMovePlayers() {
        World world = this.server.addSimpleWorld("arena");
        PlayerMock admin = addTeleportingPlayer();
        PlayerMock other = addTeleportingPlayer();
        admin.setOp(true);
        other.teleport(new Location(world, 30, 70, 30));

        admin.performCommand("tp " + other.getName());
        this.server.getScheduler().performTicks(2);
        assertEquals(30, admin.getLocation().getBlockX());

        admin.teleport(new Location(world, -8, 70, 0));
        admin.performCommand("tphere " + other.getName());
        this.server.getScheduler().performTicks(2);
        assertEquals(-8, other.getLocation().getBlockX());
    }

    @Test
    void warpsAreSavedListedAndUsedWithoutCase() {
        World world = this.server.addSimpleWorld("hub");
        PlayerMock admin = addTeleportingPlayer();
        admin.setOp(true);
        admin.teleport(new Location(world, 4, 70, 4));

        admin.performCommand("setwarp Loja");
        admin.performCommand("setwarp list");
        this.server.getScheduler().performTicks(2);
        this.plugin.onDisable();
        YamlConfiguration file = YamlConfiguration.loadConfiguration(
                new File(this.plugin.getDataFolder(), "warps/loja.yml"));
        assertEquals(List.of("nome", "permissao", "chat", "titulo", "actionbar", "local", "espera",
                "som", "particula"), List.copyOf(file.getKeys(false)));
        assertEquals("essentials.warp.loja", file.getString("permissao"));
        assertTrue(file.getString("local").startsWith("hub;4"));

        while (admin.nextComponentMessage() != null) {
            // Only the answer of the list matters.
        }
        admin.performCommand("warp list");
        assertTrue(plain(admin.nextComponentMessage()).endsWith("Warps: loja"));

        admin.teleport(new Location(world, 50, 70, 50));
        admin.performCommand("warp LOJA");
        this.server.getScheduler().performTicks(2);
        assertEquals(4, admin.getLocation().getBlockX());
    }

    @Test
    void enderPearlGetsTheConfiguredCooldown() {
        PlayerMock player = this.server.addPlayer();
        EnderPearl pearl = player.getWorld().spawn(player.getLocation(), EnderPearl.class);

        this.server.getPluginManager().callEvent(new PlayerLaunchProjectileEvent(
                player, ItemStack.of(Material.ENDER_PEARL), pearl));
        this.server.getScheduler().performTicks(1);

        assertEquals(100, player.getCooldown(Material.ENDER_PEARL));
    }

    @Test
    void delWarpRemovesTheWarpFromTheListAndTheFile() {
        PlayerMock admin = this.server.addPlayer();
        admin.setOp(true);
        admin.performCommand("setwarp loja");
        admin.performCommand("setwarp arena");

        PlayerMock visitor = this.server.addPlayer();
        visitor.performCommand("delwarp arena");
        admin.performCommand("delwarp LOJA");
        this.server.getScheduler().performTicks(2);
        this.plugin.onDisable();

        assertEquals(List.of("arena.yml"), List.of(new File(this.plugin.getDataFolder(), "warps").list()));
    }

    @Test
    void olderWarpSettingsStillMakeCompleteWarpFiles() throws IOException {
        File settings = new File(this.plugin.getDataFolder(), "comandos/warp.yml");
        YamlConfiguration old = YamlConfiguration.loadConfiguration(settings);
        old.set("modelo", null);
        old.save(settings);
        assertTrue(this.plugin.reload());

        PlayerMock admin = this.server.addPlayer();
        admin.setOp(true);
        admin.performCommand("setwarp loja");
        this.plugin.flushFiles();

        YamlConfiguration file = YamlConfiguration.loadConfiguration(
                new File(this.plugin.getDataFolder(), "warps/loja.yml"));
        assertEquals("essentials.warp.loja", file.getString("permissao"));
        assertFalse(file.getString("chat").isEmpty());
    }

    @Test
    void warpFilesSetPermissionMessagesAndWaiting() throws IOException {
        World world = this.server.addSimpleWorld("mapa");
        File folder = new File(this.plugin.getDataFolder(), "warps");
        Files.writeString(new File(folder, "arena.yml").toPath(), """
                Name: arena
                Permission: essentials.warp.arena
                Chat: \u00a7aVoc\u00ea foi teleportado para a warp arena
                Title: \u00a7aVoc\u00ea foi teleportado
                Actionbar: NONE
                Location: mapa;4002.499;117.0;3998.427;0.15191925;-1.4494824
                Sound: NONE
                Particula: NONE
                Tempo: 2
                """);
        assertTrue(this.plugin.reload());
        PlayerMock player = addTeleportingPlayer();
        player.teleport(new Location(world, 0, 70, 0));

        player.performCommand("warp arena");
        assertTrue(plain(player.nextComponentMessage()).contains("n\u00e3o tem permiss\u00e3o"));

        player.addAttachment(this.plugin, "essentials.warp.arena", true);
        player.performCommand("warp arena");
        assertTrue(plain(player.nextComponentMessage()).contains("2 segundos"));
        player.teleport(new Location(world, 5, 70, 0));
        this.server.getScheduler().performTicks(41);
        assertTrue(plain(player.nextComponentMessage()).contains("cancelado"));

        player.performCommand("warp arena");
        player.nextComponentMessage();
        this.server.getScheduler().performTicks(43);
        assertEquals(4002, player.getLocation().getBlockX());
        assertEquals("Voc\u00ea foi teleportado para a warp arena", plain(player.nextComponentMessage()));
    }

    @Test
    void tpTakesCoordinatesButNeverSendsAPlayerToThemselves() {
        World world = this.server.addSimpleWorld("coords");
        PlayerMock admin = addTeleportingPlayer();
        admin.setOp(true);
        admin.teleport(new Location(world, 1, 70, 1));

        admin.performCommand("tp 100 80 -20");
        this.server.getScheduler().performTicks(2);
        assertEquals(100, admin.getLocation().getBlockX());
        assertEquals(-20, admin.getLocation().getBlockZ());

        while (admin.nextComponentMessage() != null) {
            // Only the refusals matter.
        }
        for (String command : List.of("tp " + admin.getName(),
                "tp " + admin.getName() + " " + admin.getName(), "tphere " + admin.getName())) {
            admin.performCommand(command);
            assertTrue(plain(admin.nextComponentMessage()).contains("si mesmo"), command);
        }

        PlayerCommandPreprocessEvent vanilla = new PlayerCommandPreprocessEvent(
                admin, "/minecraft:tp " + admin.getName());
        this.server.getPluginManager().callEvent(vanilla);
        assertTrue(vanilla.isCancelled());
    }

    @Test
    void backReturnsToThePlaceBeforeATeleport() {
        World world = this.server.addSimpleWorld("voltar");
        PlayerMock admin = addTeleportingPlayer();
        admin.setOp(true);
        admin.teleport(new Location(world, 5, 70, 5));
        admin.teleport(new Location(world, 200, 70, 200));

        admin.performCommand("back");
        this.server.getScheduler().performTicks(2);

        assertEquals(5, admin.getLocation().getBlockX());
    }

    @Test
    void compactKeepsTheLeftoverAndRenamedItems() {
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);
        ItemStack named = ItemStack.of(Material.COAL, 20);
        named.editMeta(meta -> meta.displayName(Component.text("especial")));
        player.getInventory().addItem(ItemStack.of(Material.COAL, 20), named);

        player.performCommand("compactar");

        assertTrue(player.getInventory().contains(Material.COAL_BLOCK, 2));
        assertTrue(player.getInventory().containsAtLeast(ItemStack.of(Material.COAL), 2));
        assertTrue(player.getInventory().containsAtLeast(named, 20));
    }

    @Test
    void feedAndFlyChangeThePlayer() {
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);
        player.setFoodLevel(3);

        player.performCommand("feed");
        player.performCommand("fly");
        assertEquals(20, player.getFoodLevel());
        assertTrue(player.getAllowFlight());

        player.performCommand("fly");
        assertFalse(player.getAllowFlight());
    }

    @Test
    void editItemKeepsTypedTagsAsText() {
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);
        player.getInventory().setItemInMainHand(ItemStack.of(Material.STONE));

        player.performCommand("editaritem renomear &cRubi <click:run_command:/op>x");
        player.performCommand("editaritem addlore &aprimeira");
        player.performCommand("editaritem addlore segunda");
        player.performCommand("editaritem removelore 1");
        player.performCommand("editaritem quantia 10");

        ItemStack item = player.getInventory().getItemInMainHand();
        assertEquals("Rubi <click:run_command:/op>x", plain(item.getItemMeta().displayName()));
        assertEquals(List.of("segunda"), item.getItemMeta().lore().stream().map(line -> plain(line)).toList());
        assertEquals(10, item.getAmount());
    }

    @Test
    void enchantIgnoresTheLimitsOfTheGame() {
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);
        player.getInventory().setItemInMainHand(ItemStack.of(Material.STICK));

        player.performCommand("enchant sharpness 10");

        assertEquals(10, player.getInventory().getItemInMainHand().getEnchantmentLevel(Enchantment.SHARPNESS));
    }

    @Test
    void giveAllCopiesTheHeldItemToTheOthers() {
        PlayerMock admin = this.server.addPlayer();
        PlayerMock other = this.server.addPlayer();
        admin.setOp(true);
        admin.getInventory().setItemInMainHand(ItemStack.of(Material.DIAMOND, 3));

        admin.performCommand("giveall");
        this.server.getScheduler().performTicks(2);

        assertTrue(other.getInventory().containsAtLeast(ItemStack.of(Material.DIAMOND), 3));
        assertEquals(3, admin.getInventory().getItemInMainHand().getAmount());
    }

    @Test
    void smeltingUsesCoalOnlyWhenAsked() throws IOException {
        this.server.addRecipe(new FurnaceRecipe(new NamespacedKey(this.plugin, "teste"),
                ItemStack.of(Material.IRON_INGOT), Material.RAW_IRON, 0, 200));
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);
        player.getInventory().addItem(ItemStack.of(Material.RAW_IRON, 20), ItemStack.of(Material.COAL, 1));

        player.performCommand("derreter");
        assertTrue(player.getInventory().containsAtLeast(ItemStack.of(Material.IRON_INGOT), 8));
        assertTrue(player.getInventory().containsAtLeast(ItemStack.of(Material.RAW_IRON), 12));
        assertFalse(player.getInventory().contains(Material.COAL));

        File file = new File(this.plugin.getDataFolder(), "comandos/derreter.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        yaml.set("precisa-carvao", false);
        yaml.save(file);
        this.plugin.reload();
        player.performCommand("derreter");
        assertFalse(player.getInventory().contains(Material.RAW_IRON));
        assertTrue(player.getInventory().containsAtLeast(ItemStack.of(Material.IRON_INGOT), 20));
    }

    private PlayerMock addOperator() {
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);
        return player;
    }

    @Test
    void godBlocksDamageAndHealRestores() {
        PlayerMock player = addOperator();
        player.performCommand("god");
        player.simulateDamage(8, DamageSource.builder(DamageType.GENERIC).build());
        assertEquals(20, player.getHealth());

        player.performCommand("god");
        player.simulateDamage(8, DamageSource.builder(DamageType.GENERIC).build());
        assertEquals(12, player.getHealth());

        player.performCommand("heal");
        assertEquals(20, player.getHealth());
    }

    @Test
    void vanishHidesFromOthersAndFromCounts() {
        PlayerMock admin = addOperator();
        PlayerMock other = addOperator();

        admin.performCommand("vanish");
        this.server.getScheduler().performTicks(2);
        assertFalse(other.canSee(admin), "not even operators see without the permission");

        while (other.nextComponentMessage() != null) {
            // drop what was sent before
        }
        other.performCommand("online");
        assertTrue(plain(other.nextComponentMessage()).endsWith("Jogadores online: 1"));
        other.performCommand("ping " + admin.getName());
        assertTrue(plain(other.nextComponentMessage()).contains("não está online"));

        PlayerMock late = this.server.addPlayer();
        assertFalse(late.canSee(admin));

        admin.performCommand("vanish");
        this.server.getScheduler().performTicks(2);
        assertTrue(other.canSee(admin));
        assertTrue(late.canSee(admin));
    }

    @Test
    void invseeEditsTheInventoryOfTheTarget() {
        PlayerMock admin = addOperator();
        PlayerMock target = this.server.addPlayer("Alvo");
        target.getInventory().setItem(3, ItemStack.of(Material.DIAMOND, 10));
        target.getInventory().setHelmet(ItemStack.of(Material.IRON_HELMET));

        admin.performCommand("invsee Alvo");
        var menu = admin.getOpenInventory().getTopInventory();
        assertEquals(54, menu.getSize());
        assertEquals(ItemStack.of(Material.DIAMOND, 10), menu.getItem(3));
        assertEquals(Material.IRON_HELMET, menu.getItem(45).getType());
        assertEquals(Material.PLAYER_HEAD, menu.getItem(49).getType());

        click(admin, 3, ClickType.RIGHT);
        assertEquals(5, admin.getOpenInventory().getCursor().getAmount());
        assertEquals(5, target.getInventory().getItem(3).getAmount());

        // A diamond is not a helmet.
        click(admin, 45, ClickType.LEFT);
        assertEquals(Material.IRON_HELMET, target.getInventory().getHelmet().getType());

        // The target uses the items while the menu is open: the click must see that.
        click(admin, 3, ClickType.LEFT);
        target.getInventory().setItem(3, null);
        click(admin, 3, ClickType.LEFT);
        assertNull(target.getInventory().getItem(3));
        assertTrue(admin.getOpenInventory().getCursor().isEmpty());

        // The head and the icons stay where they are.
        click(admin, 49, ClickType.LEFT);
        click(admin, 50, ClickType.LEFT);
        assertTrue(admin.getOpenInventory().getCursor().isEmpty());

        click(admin, 45, ClickType.LEFT);
        var helmet = target.getInventory().getHelmet();
        assertTrue(helmet == null || helmet.isEmpty(), () -> "still wearing " + helmet);
        assertEquals(Material.IRON_HELMET, admin.getOpenInventory().getCursor().getType());
    }

    private void click(PlayerMock player, int slot, ClickType type) {
        this.server.getPluginManager().callEvent(new InventoryClickEvent(player.getOpenInventory(),
                InventoryType.SlotType.CONTAINER, slot, type, InventoryAction.UNKNOWN));
    }

    @Test
    void potionTakesLevelsAndSecondsAndStacks() {
        PlayerMock player = addOperator();
        player.performCommand("potion forca 2 60");
        ItemStack potion = player.getInventory().getItemInMainHand();
        if (potion.isEmpty()) {
            potion = player.getInventory().getItem(0);
        }
        PotionMeta meta = (PotionMeta) potion.getItemMeta();
        var effect = meta.getCustomEffects().getFirst();
        assertEquals(PotionEffectType.STRENGTH, effect.getType());
        assertEquals(1, effect.getAmplifier());
        assertEquals(1200, effect.getDuration());

        player.getInventory().clear();
        for (int slot = 0; slot < 5; slot++) {
            player.getInventory().setItem(slot, potion.clone());
        }
        player.performCommand("stack");
        assertEquals(5, player.getInventory().getItem(0).getAmount());
        assertNull(player.getInventory().getItem(1));
    }

    @Test
    void trashOpens() {
        PlayerMock player = addOperator();
        player.performCommand("trash");
        assertEquals(36, player.getOpenInventory().getTopInventory().getSize());
    }

    @Test
    void skullFromTextureAddress() {
        PlayerMock player = addOperator();
        player.performCommand("skull http://textures.minecraft.net/texture/" + "ab".repeat(32));
        assertEquals(Material.PLAYER_HEAD, player.getInventory().getItem(0).getType());

        player.getInventory().clear();
        player.performCommand("skull http://example.com/skin.png");
        assertNull(player.getInventory().getItem(0));
    }

    @Test
    void kitTimesUseSecondsDaysAndMonths() {
        assertEquals(30, Durations.parse("30s").getAsLong());
        assertEquals(30, Durations.parse("30").getAsLong());
        assertEquals(300, Durations.parse("5min").getAsLong());
        assertEquals(86400 + 12 * 3600, Durations.parse("1d12h").getAsLong());
        assertEquals(60 * 86400, Durations.parse("2M").getAsLong());
        assertTrue(Durations.parse("1x").isEmpty());
        assertTrue(Durations.parse("d1").isEmpty());
        assertTrue(Durations.parse("1d x").isEmpty());
        assertEquals("1 mes 2 dias 5 segundos",
                Durations.format(30 * 86400 + 2 * 86400 + 5, java.util.Map.of()));
    }

    @Test
    void kitIsEditedClaimedOncePerDelayAndKeptOnDisk() throws IOException {
        PlayerMock admin = addOperator();
        admin.performCommand("createkit vip &6Kit VIP 1d");
        admin.performCommand("kitedit items vip");
        var menu = admin.getOpenInventory().getTopInventory();
        assertEquals(36, menu.getSize());
        menu.setItem(4, ItemStack.of(Material.DIAMOND, 7));
        admin.closeInventory();

        PlayerMock player = addOperator();
        player.performCommand("kit vip");
        assertTrue(player.getInventory().containsAtLeast(ItemStack.of(Material.DIAMOND), 7));

        player.getInventory().clear();
        while (player.nextComponentMessage() != null) {
            // drop what was sent before
        }
        player.performCommand("kit vip");
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        String wait = plain(player.nextComponentMessage());
        assertTrue(wait.contains("Kit VIP") && (wait.contains("1 dia") || wait.contains("23 horas")), wait);
        this.plugin.flushFiles();
        KitService stored = new KitService(this.plugin, BackgroundWriter.inline());
        stored.load();
        var kit = stored.find("VIP").orElseThrow();
        assertEquals(86400, kit.delay());
        assertEquals("&6Kit VIP", kit.display());
        assertEquals("essentials.kit.vip", kit.permission());
        assertEquals(List.of(ItemStack.of(Material.DIAMOND, 7)), kit.items());

        File file = new File(this.plugin.getDataFolder(), "kits/vip.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        assertEquals(List.of("nome", "nome-exibido", "permissao", "espera", "criado", "itens"), List.copyOf(yaml.getKeys(false)));

        admin.performCommand("editarkit delay vip 0");
        player.performCommand("kit vip");
        assertTrue(player.getInventory().contains(Material.DIAMOND));
    }

    @Test
    void kitClaimsAreKeptInTheDatabaseAndTakenFromTheOldPlayerData() throws Exception {
        PlayerMock player = addOperator();
        // A claim made by an earlier version lives in the player's own data.
        org.bukkit.NamespacedKey legacy = new org.bukkit.NamespacedKey(this.plugin, "kit_vip");
        player.getPersistentDataContainer().set(legacy, org.bukkit.persistence.PersistentDataType.LONG, 1234L);
        KitClaims claims = new KitClaims(this.plugin);
        Database storage = Database.open(this.plugin, DatabaseSettings.sqlite());
        claims.open(storage);
        assertEquals(1234L, claims.last(player, "vip").getAsLong());
        assertFalse(player.getPersistentDataContainer().has(legacy));
        claims.record(player.getUniqueId(), "pro", 99L);
        storage.close();

        // Closing waited for the queued writes; a new start finds both.
        Database again = Database.open(this.plugin, DatabaseSettings.sqlite());
        KitClaims reopened = new KitClaims(this.plugin);
        reopened.open(again);
        assertEquals(1234L, reopened.last(player, "vip").getAsLong());
        assertEquals(99L, reopened.last(player, "pro").getAsLong());
        assertTrue(reopened.last(player, "outro").isEmpty());
        again.close();
    }
    @Test
    void playerChoicesAndTheWhitelistAreKeptInTheDatabaseAndTakenFromTheOldFiles() throws Exception {
        PlayerMock player = addOperator();
        org.bukkit.NamespacedKey legacy = new org.bukkit.NamespacedKey(this.plugin, "tpa_desativado");
        player.getPersistentDataContainer().set(legacy, org.bukkit.persistence.PersistentDataType.BOOLEAN, true);
        Files.writeString(new File(this.plugin.getDataFolder(), "whitelist.yml").toPath(),
                "jogadores:\n- Velho\n");

        PlayerPrefs prefs = new PlayerPrefs(this.plugin);
        WhitelistService whitelist = new WhitelistService(this.plugin, BackgroundWriter.inline());
        Database storage = Database.open(this.plugin, DatabaseSettings.sqlite());
        prefs.open(storage);
        whitelist.open(storage, false);
        assertTrue(prefs.is(player, "tpa_desativado"));
        assertFalse(player.getPersistentDataContainer().has(legacy));
        assertTrue(whitelist.listed("velho"));
        assertTrue(new File(this.plugin.getDataFolder(), "whitelist.yml.importado").exists());
        prefs.set(player.getUniqueId(), "luz", false);
        whitelist.add("Novo");
        whitelist.remove("Velho");
        storage.close();

        Database again = Database.open(this.plugin, DatabaseSettings.sqlite());
        PlayerPrefs reopened = new PlayerPrefs(this.plugin);
        WhitelistService reopenedList = new WhitelistService(this.plugin, BackgroundWriter.inline());
        reopened.open(again);
        reopenedList.open(again, false);
        assertTrue(reopened.is(player, "tpa_desativado"));
        assertEquals(Boolean.FALSE, reopened.get(player, "luz"));
        assertNull(reopened.get(player, "outra"));
        assertTrue(reopenedList.listed("NOVO"));
        assertFalse(reopenedList.listed("velho"));
        again.close();
    }
    @Test
    void kitNeedsItsPermissionAndRoom() {
        PlayerMock admin = addOperator();
        admin.performCommand("createkit vip VIP 0");
        admin.performCommand("editarkit items vip");
        admin.getOpenInventory().getTopInventory().setItem(0, ItemStack.of(Material.DIAMOND));
        admin.closeInventory();

        PlayerMock player = this.server.addPlayer();
        player.performCommand("kit vip");
        assertFalse(player.getInventory().contains(Material.DIAMOND));

        player.addAttachment(this.plugin, "essentials.kit.vip", true);
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, ItemStack.of(Material.DIRT, 64));
        }
        player.performCommand("kit vip");
        assertFalse(player.getInventory().contains(Material.DIAMOND));
        player.getInventory().setItem(0, null);
        player.performCommand("kit vip");
        assertTrue(player.getInventory().contains(Material.DIAMOND));
    }

    @Test
    void kitPreviewCannotBeTakenAndDeletedKitReturnsTheItems() {
        PlayerMock admin = addOperator();
        admin.performCommand("createkit vip VIP 0");
        admin.performCommand("verkit vip");
        var click = new InventoryClickEvent(admin.getOpenInventory(), InventoryType.SlotType.CONTAINER,
                0, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        this.server.getPluginManager().callEvent(click);
        assertTrue(click.isCancelled());

        admin.performCommand("editarkit items vip");
        admin.getOpenInventory().getTopInventory().setItem(0, ItemStack.of(Material.DIAMOND, 2));
        PlayerMock other = addOperator();
        other.performCommand("editarkit items vip");
        var opened = other.getOpenInventory().getTopInventory();
        assertFalse(opened != null && opened.getHolder() instanceof KitEditorHolder);
        other.performCommand("delkit vip");
        admin.closeInventory();
        assertTrue(admin.getInventory().containsAtLeast(ItemStack.of(Material.DIAMOND), 2));
    }

    @Test
    void tpaAsksWithClickableButtonsAndTeleportsOnAccept() {
        World world = this.server.addSimpleWorld("tpa");
        PlayerMock sender = addTeleportingPlayer();
        PlayerMock target = addTeleportingPlayer();
        target.teleport(new Location(world, 40, 70, 40));

        sender.performCommand("tpa " + sender.getName());
        assertEquals("Você não pode enviar solicitação de teleporte a si mesmo.",
                plain(sender.nextComponentMessage()));

        sender.performCommand("tpa " + target.getName());
        assertEquals("Solicitação de teleporte enviada para " + target.getName() + ".",
                plain(sender.nextComponentMessage()));
        Component request = target.nextComponentMessage();
        assertEquals(sender.getName() + " está pedindo para teletransportar até você.\n"
                + "Clique AQUI para aceitar e AQUI para negar.", plain(request));
        assertEquals(List.of("/tpaccept " + sender.getName(), "/tpdeny " + sender.getName()), clicks(request));

        sender.performCommand("tpa enviar " + target.getName());
        assertTrue(plain(sender.nextComponentMessage()).startsWith("Você já enviou"));

        target.performCommand("tpaccept");
        this.server.getScheduler().performTicks(2);
        assertEquals(40, sender.getLocation().getBlockX());
        assertTrue(plain(target.nextComponentMessage()).startsWith("Você aceitou"));
        assertTrue(plain(sender.nextComponentMessage()).contains("aceitou sua solicitação"));

        target.performCommand("tpaccept");
        assertEquals("Você não tem solicitação de teleporte pendente.", plain(target.nextComponentMessage()));
    }

    @Test
    void tpaCanBeDeniedSwitchedOffAndExpires() {
        PlayerMock sender = addTeleportingPlayer();
        PlayerMock target = addTeleportingPlayer();

        sender.performCommand("tpa enviar " + target.getName());
        sender.nextComponentMessage();
        target.nextComponentMessage();
        target.performCommand("tpdeny " + sender.getName());
        assertEquals("Você negou a solicitação de teleporte do jogador " + sender.getName() + ".",
                plain(target.nextComponentMessage()));
        assertTrue(plain(sender.nextComponentMessage()).contains("negou sua solicitação"));

        sender.performCommand("tpa " + target.getName());
        sender.nextComponentMessage();
        target.nextComponentMessage();
        this.server.getScheduler().performTicks(60 * 20 + 1);
        assertTrue(plain(sender.nextComponentMessage()).contains("expirou"));
        target.performCommand("tpaccept");
        assertTrue(plain(target.nextComponentMessage()).contains("não tem solicitação"));

        target.performCommand("tptoggle");
        target.nextComponentMessage();
        sender.performCommand("tpa " + target.getName());
        assertTrue(plain(sender.nextComponentMessage()).contains("não está recebendo"));
        assertNull(target.nextComponentMessage());

        target.performCommand("tptoggle");
        target.nextComponentMessage();
        sender.performCommand("tpa " + target.getName());
        assertTrue(plain(sender.nextComponentMessage()).startsWith("Solicitação de teleporte enviada"));
    }

    @Test
    void homesAreLimitedByPermissionAndKeptOnDisk() throws Exception {
        World world = this.server.addSimpleWorld("base");
        PlayerMock player = addTeleportingPlayer();
        player.teleport(new Location(world, 7, 70, 7));

        player.performCommand("home");
        assertEquals("Você não tem nenhuma home. Use /sethome <nome>.", plain(player.nextComponentMessage()));

        player.performCommand("sethome Casa");
        assertEquals("Home casa definida (1/1).", plain(player.nextComponentMessage()));
        player.performCommand("sethome mina");
        assertEquals("Você atingiu o seu limite de homes (1/1).", plain(player.nextComponentMessage()));
        player.performCommand("sethome casa");
        assertEquals("Home casa atualizada.", plain(player.nextComponentMessage()));

        player.addAttachment(this.plugin, "essentials.homes.vip", true);
        player.performCommand("sethome mina");
        assertEquals("Home mina definida (2/3).", plain(player.nextComponentMessage()));
        player.performCommand("homes");
        Component list = player.nextComponentMessage();
        assertEquals("Casas de " + player.getName() + ": (1-2 de 2)\n\n[casa] · [mina]\n\nPágina 1/1", plain(list));
        assertEquals(List.of("/home casa", "/home mina"), clicks(list));

        player.teleport(new Location(world, 90, 70, 90));
        player.performCommand("home CASA");
        this.server.getScheduler().performTicks(2);
        assertEquals(7, player.getLocation().getBlockX());
        player.nextComponentMessage();

        player.performCommand("delhome mina");
        assertEquals("Home mina deletada.", plain(player.nextComponentMessage()));
        player.performCommand("home mina");
        assertEquals("Você não tem uma home chamada mina.", plain(player.nextComponentMessage()));

        this.server.getPluginManager().disablePlugin(this.plugin);
        assertTrue(new File(this.plugin.getDataFolder(), "dados/database.db").exists());
        Database storage = Database.open(this.plugin, DatabaseSettings.sqlite());
        HomeService stored = new HomeService(this.plugin);
        stored.open(storage);
        assertEquals(List.of("casa"), stored.names(player.getUniqueId()));
        storage.close();
        // The journal and shared-memory files that keep a crash from losing what was saved.
        assertTrue(new File(this.plugin.getDataFolder(), "dados/database.db-wal").exists()
                || new File(this.plugin.getDataFolder(), "dados/database.db").length() > 0);
    }

    @Test
    void aHomeIsPrivateUntilItsOwnerOpensIt() throws Exception {
        World world = this.server.addSimpleWorld("base");
        PlayerMock owner = addTeleportingPlayer();
        PlayerMock guest = addTeleportingPlayer();
        owner.teleport(new Location(world, 7, 70, 7));
        owner.performCommand("sethome casa");
        owner.nextComponentMessage();
        String visit = "home " + owner.getName().toLowerCase(java.util.Locale.ROOT) + " casa";
        String refusal = owner.getName().toLowerCase(java.util.Locale.ROOT) + " não tem uma home pública chamada casa.";

        guest.performCommand(visit);
        this.server.getScheduler().performTicks(2);
        assertEquals(refusal, plain(guest.nextComponentMessage()));
        owner.performCommand("home");
        assertEquals("casa\nØ Privada", hover(owner.nextComponentMessage()));

        owner.performCommand("home publica casa");
        assertTrue(plain(owner.nextComponentMessage()).startsWith("A home casa agora é pública."));
        owner.performCommand("publica casa");
        assertEquals("A home casa já é pública.", plain(owner.nextComponentMessage()));
        // Moving it does not close it.
        owner.performCommand("sethome casa");
        owner.nextComponentMessage();
        owner.performCommand("home");
        assertEquals("casa\n✔ Pública", hover(owner.nextComponentMessage()));
        guest.performCommand(visit);
        this.server.getScheduler().performTicks(3);
        assertEquals(7, guest.getLocation().getBlockX());
        guest.nextComponentMessage();
        // Nobody opens the home of someone else.
        guest.performCommand("privar casa");
        assertEquals("Você não tem uma home chamada casa.", plain(guest.nextComponentMessage()));

        // The owner does not have to be online.
        // MockBukkit has no top inventory until one is opened.
        owner.openInventory(this.server.createInventory(null, 9));
        guest.openInventory(this.server.createInventory(null, 9));
        owner.disconnect();
        guest.performCommand(visit);
        this.server.getScheduler().performTicks(3);
        assertTrue(plain(guest.nextComponentMessage()).startsWith("Teleportado para a home casa de "));
        owner.reconnect();
        while (owner.nextComponentMessage() != null) {
            // Whatever joining says.
        }
        owner.performCommand("home privada casa");
        assertEquals("A home casa agora é privada.", plain(owner.nextComponentMessage()));
        guest.performCommand(visit);
        this.server.getScheduler().performTicks(3);
        assertEquals(refusal, plain(guest.nextComponentMessage()));
        owner.performCommand("home publica");
        assertEquals("Use: /home publica <nome>", plain(owner.nextComponentMessage()));
    }

    @Test
    void theHomeListHasPages() throws Exception {
        edit("comandos/home.yml", "homes.por-pagina", 2);
        edit("comandos/home.yml", "limites", List.of(java.util.Map.of("Nome", "x", "Quantidade", -1, "Permissao", "")));
        assertTrue(this.plugin.reload());
        PlayerMock player = this.server.addPlayer();
        for (String name : List.of("a", "b", "c")) {
            player.performCommand("sethome " + name);
            player.nextComponentMessage();
        }

        player.performCommand("home");
        Component first = player.nextComponentMessage();
        assertTrue(plain(first).endsWith("(1-2 de 3)\n\n[a] · [b]\n\nPágina 1/2 [»]"), plain(first));
        assertEquals(List.of("/home a", "/home b", "/homes 2"), clicks(first));
        player.performCommand("homes 9");
        Component last = player.nextComponentMessage();
        assertTrue(plain(last).endsWith("(3-3 de 3)\n\n[c]\n\n[«] Página 2/2"), plain(last));
    }

    @Test
    void theHomesOfAnOlderDatabaseStayPrivate() throws Exception {
        this.server.getPluginManager().disablePlugin(this.plugin);
        java.util.UUID player = java.util.UUID.randomUUID();
        Database storage = Database.open(this.plugin, DatabaseSettings.sqlite());
        storage.call(connection -> {
            try (var statement = connection.createStatement()) {
                statement.execute("DROP TABLE homes");
                statement.execute("CREATE TABLE homes (player VARCHAR(36) NOT NULL, name VARCHAR(32) NOT NULL, "
                        + "world VARCHAR(255) NOT NULL, x DOUBLE NOT NULL, y DOUBLE NOT NULL, z DOUBLE NOT NULL, "
                        + "yaw DOUBLE NOT NULL, pitch DOUBLE NOT NULL, PRIMARY KEY (player, name))");
                return statement.executeUpdate("INSERT INTO homes VALUES ('" + player + "', 'casa', 'w', 1, 2, 3, 0, 0)");
            }
        });
        HomeService old = new HomeService(this.plugin);
        old.open(storage);
        assertEquals(1, old.find(player, "casa").x());
        assertFalse(old.isPublic(player, "casa"));
        old.setPublic(player, "casa", "Dono");
        storage.close();

        storage = Database.open(this.plugin, DatabaseSettings.sqlite());
        HomeService again = new HomeService(this.plugin);
        again.open(storage);
        assertTrue(again.isPublic(player, "casa"));
        assertEquals(player, again.findOwner("DONO").join());
        storage.close();
    }

    private static String hover(Component component) {
        if (component.hoverEvent() != null && component.hoverEvent().value() instanceof Component text) {
            return plain(text);
        }
        return component.children().stream().map(EssentialsTest::hover)
                .filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    /** The commands run by the clickable parts of a message, in order. */
    private static List<String> clicks(Component component) {
        List<String> found = new java.util.ArrayList<>();
        if (component.clickEvent() != null
                && component.clickEvent().payload() instanceof ClickEvent.Payload.Text text) {
            found.add(text.value());
        }
        component.children().forEach(child -> found.addAll(clicks(child)));
        return found;
    }

    /** MockBukkit has no asynchronous teleport, so the test players finish it at once. */
    private PlayerMock addTeleportingPlayer() {
        PlayerMock player = new PlayerMock(this.server, "Tester" + this.server.getOnlinePlayers().size()) {
            @Override
            public CompletableFuture<Boolean> teleportAsync(
                    Location location, PlayerTeleportEvent.TeleportCause cause, TeleportFlag... flags) {
                return CompletableFuture.completedFuture(teleport(location, cause));
            }
        };
        this.server.addPlayer(player);
        return player;
    }

    @Test
    void homeBlacklistWorldComesFromTheGeneralConfig() throws Exception {
        World world = this.server.addSimpleWorld("proibido");
        edit("config.yml", "home-mundos-proibidos", List.of("Proibido"));
        assertTrue(this.plugin.reload());
        PlayerMock player = this.server.addPlayer();
        player.teleport(new Location(world, 0, 70, 0));

        player.performCommand("sethome casa");

        assertTrue(plain(player.nextComponentMessage()).contains("não pode marcar"));
    }

    @Test
    void sudoMakesThePlayerChatAndProtectsOperators() {
        PlayerMock staff = this.server.addPlayer("Staff");
        PlayerMock dono = this.server.addPlayer("Dono");
        dono.setOp(true);
        staff.addAttachment(this.plugin, "essentials.sudo", true);

        staff.performCommand("sudo Dono oi");

        assertTrue(plain(staff.nextComponentMessage()).contains("não pode usar"));
    }

    @Test
    void tagNeedsLuckPermsAndItsButtonsRunTheCommand() {
        PlayerMock staff = this.server.addPlayer("Staff");
        staff.addAttachment(this.plugin, "essentials.tag", true);

        staff.performCommand("tag Staff");

        assertTrue(plain(staff.nextComponentMessage()).contains("LuckPerms"));

        // The buttons: the hover and the click carry the player and the group.
        net.kyori.adventure.text.minimessage.MiniMessage mini = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage();
        String line = YamlConfiguration.loadConfiguration(
                new File(this.plugin.getDataFolder(), "comandos/tag.yml")).getString("mensagens.linha");
        Component button = mini.deserialize(essentials.message.LegacyFormat.toMiniMessage(line),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.parsed("jogador", "Zeca"),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.parsed("grupo", "vip"),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.parsed("comando", "tag"),
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.unparsed("nome", "VIP"));

        assertTrue(plain(button).contains("VIP"));
        assertTrue(button.toString().contains("/tag Zeca vip"));
    }

    @Test
    void commandProtectionOnlyLetsTheListedCommandsThrough() throws Exception {
        edit("config.yml", "protecao-comandos-ativado", true);
        edit("config.yml", "protecao-comandos-plugins", List.of());
        edit("config.yml", "protecao-comandos-bloqueados", List.of("home2*"));
        edit("config.yml", "protecao-comandos-permitidos", List.of("spawn", "home*"));
        edit("config.yml", "protecao-comandos-staff-permitidos", List.of("ban"));
        assertTrue(this.plugin.reload());
        PlayerMock player = this.server.addPlayer("Jogador");
        PlayerMock staff = this.server.addPlayer("Staff");
        staff.addAttachment(this.plugin, "essentials.comandos.staff", true);
        PlayerMock admin = this.server.addPlayer("Admin");
        admin.addAttachment(this.plugin, "essentials.admin", true);

        assertFalse(typed(player, "/spawn"));
        assertFalse(typed(player, "/HOMES casa"));
        assertTrue(typed(player, "/home2 casa"));
        assertTrue(typed(staff, "/home2 casa"));
        assertTrue(typed(player, "/pl"));
        assertTrue(typed(player, "/essentials:spawn"));
        assertTrue(typed(player, "/ban Fulano"));
        assertFalse(typed(staff, "/ban Fulano"));
        assertTrue(typed(staff, "/pl"));
        assertFalse(typed(admin, "/pl"));

        List<String> shown = new java.util.ArrayList<>(List.of("spawn", "pl", "essentials:spawn", "homeset", "ban"));
        this.server.getPluginManager().callEvent(new org.bukkit.event.player.PlayerCommandSendEvent(player, shown));
        assertEquals(List.of("spawn", "homeset"), shown);
        assertTrue(YamlConfiguration.loadConfiguration(new File(this.plugin.getDataFolder(), "config.yml"))
                .getStringList("protecao-comandos-bloqueados").contains("home2*"));
    }

    /** @return whether the command was cancelled */
    private boolean typed(PlayerMock player, String command) {
        var event = new org.bukkit.event.player.PlayerCommandPreprocessEvent(player, command);
        this.server.getPluginManager().callEvent(event);
        return event.isCancelled();
    }

    @Test
    void worldBorderIsSetFromTheCommand() {
        World world = this.server.addSimpleWorld("mina");
        PlayerMock admin = this.server.addPlayer();
        admin.setOp(true);

        admin.performCommand("worldborderset mina 500 10 -20 0");
        this.server.getScheduler().performOneTick();

        assertEquals(500, world.getWorldBorder().getSize());
        assertEquals(10, world.getWorldBorder().getCenter().getX());
        assertEquals(-20, world.getWorldBorder().getCenter().getZ());
    }

    @Test
    void whitelistKeepsStrangersOut() throws Exception {
        PlayerMock admin = this.server.addPlayer("Admin");
        admin.setOp(true);
        admin.performCommand("whitelist adicionar Amigo");
        admin.performCommand("whitelist on");

        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST, login("Estranho").getLoginResult());
        assertTrue(plain(login("Estranho").kickMessage()).contains("manutenção"));
        assertEquals(AsyncPlayerPreLoginEvent.Result.ALLOWED, login("AMIGO").getLoginResult());

        // Both the list and the state come back from the file.
        assertTrue(this.plugin.reload());
        assertEquals(AsyncPlayerPreLoginEvent.Result.KICK_WHITELIST, login("Estranho").getLoginResult());

        admin.performCommand("whitelist desligar");
        assertEquals(AsyncPlayerPreLoginEvent.Result.ALLOWED, login("Estranho").getLoginResult());
    }

    @Test
    void theWhitelistCommandLeavesTheRestOfTheConfigUntouched() throws Exception {
        File file = new File(this.plugin.getDataFolder(), "config.yml");
        // As the server owner would have it: untouched since the test setup.
        Files.writeString(file.toPath(), new String(
                this.plugin.getResource("idiomas/pt-BR/config.yml").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
                .replace("\r\n", "\n"));
        String before = Files.readString(file.toPath());
        PlayerMock admin = this.server.addPlayer("Admin");
        admin.setOp(true);

        admin.performCommand("whitelist on");
        this.plugin.flushFiles();

        assertEquals(before.replace("whitelist-ativado: false", "whitelist-ativado: true"),
                Files.readString(file.toPath()));
    }

    private AsyncPlayerPreLoginEvent login(String name) throws Exception {
        InetAddress address = InetAddress.getLoopbackAddress();
        AsyncPlayerPreLoginEvent event = new AsyncPlayerPreLoginEvent(name, address, UUID.randomUUID(), false);
        // The event must be fired away from the server thread, like the real login.
        CompletableFuture.runAsync(() -> this.server.getPluginManager().callEvent(event)).get();
        return event;
    }

    @Test
    void spawnerItemsFollowTheFileAndCanBeSwitchedOff() throws Exception {
        PlayerMock admin = this.server.addPlayer("Admin");
        admin.setOp(true);

        admin.performCommand("mobspawner Admin vaca 2");
        this.server.getScheduler().performOneTick();

        ItemStack item = admin.getInventory().getItem(0);
        assertEquals(Material.RECOVERY_COMPASS, item.getType());
        assertEquals(2, item.getAmount());
        assertEquals("Gerador de Vaca", plain(item.getItemMeta().displayName()));
        assertEquals("Tipo: Vaca.", plain(item.getItemMeta().lore().get(1)));
        assertTrue(plain(admin.nextComponentMessage()).contains("2x Spawners de Vaca"));

        edit("comandos/mobspawner.yml", "ativado", false);
        assertTrue(this.plugin.reload());
        assertFalse(mobSpawner().config().enabled());
    }

    @Test
    void clickingTheGroundWithASpawnerItemPlacesTheSpawnerDirectly() {
        World world = this.server.addSimpleWorld("chao");
        PlayerMock player = this.server.addPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        player.teleport(new Location(world, 5.5, 71, 5.5));
        Block ground = world.getBlockAt(0, 70, 0);
        ground.setType(Material.STONE);
        ItemStack item = mobSpawner().item(player, EntityType.COW);
        item.setAmount(2);
        player.getInventory().setItemInMainHand(item);

        new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, player.getInventory().getItemInMainHand(),
                ground, BlockFace.UP, EquipmentSlot.HAND).callEvent();

        Block placed = ground.getRelative(BlockFace.UP);
        assertEquals(Material.SPAWNER, placed.getType());
        assertEquals(EntityType.COW, ((CreatureSpawner) placed.getState()).getSpawnedType());
        assertEquals(1, player.getInventory().getItemInMainHand().getAmount());
    }

    @Test
    void silkTouchAlwaysDropsTheSpawnerUnlessTheChanceIsSwitchedOn() throws Exception {
        World world = this.server.addSimpleWorld("quebra");
        PlayerMock player = this.server.addPlayer();
        ItemStack pickaxe = ItemStack.of(Material.IRON_PICKAXE);
        pickaxe.addUnsafeEnchantment(Enchantment.SILK_TOUCH, 1);
        player.getInventory().setItemInMainHand(pickaxe);
        Block block = world.getBlockAt(0, 70, 0);
        block.setType(Material.SPAWNER);
        CreatureSpawner spawner = (CreatureSpawner) block.getState();
        spawner.setSpawnedType(EntityType.COW);
        spawner.update(true, false);

        new BlockBreakEvent(block, player).callEvent();

        assertEquals(1, world.getEntitiesByClass(Item.class).size());

        // Switched on, a player without any tier gets nothing.
        edit("sistemas/spawner.yml", "chances.ativado", true);
        assertTrue(this.plugin.reload());
        new BlockBreakEvent(block, player).callEvent();

        assertEquals(1, world.getEntitiesByClass(Item.class).size());

        // With a tier of 100%, the spawner is dropped on the ground, never put into the inventory.
        player.addAttachment(this.plugin, "essentials.spawnervipultra", true);
        new BlockBreakEvent(block, player).callEvent();

        assertEquals(2, world.getEntitiesByClass(Item.class).size());
        assertFalse(player.getInventory().contains(Material.RECOVERY_COMPASS));
    }

    @Test
    void everyMobHasAHeadAndAName() {
        PlayerMock player = this.server.addPlayer();
        List<EntityType> missing = Arrays.stream(EntityType.values())
                .filter(SpawnerSettings::spawnable)
                .filter(type -> !type.name().equals("MANNEQUIN"))
                .filter(type -> mobSpawner().item(player, type).getType() != Material.RECOVERY_COMPASS
                        || !mobSpawner().settings().names().containsKey(type))
                .toList();

        assertEquals(List.of(), missing);
    }

    @Test
    void placingASpawnerHeadMakesTheSpawnerOnTheNextTick() {
        World world = this.server.addSimpleWorld("plano");
        PlayerMock player = this.server.addPlayer();
        Block block = world.getBlockAt(0, 70, 0);
        block.setType(Material.PLAYER_HEAD);
        // A head of the previous version: a real head block, carrying the same mark.
        ItemStack item = ItemStack.of(Material.PLAYER_HEAD);
        item.editMeta(meta -> meta.getPersistentDataContainer()
                .set(new NamespacedKey(this.plugin, "spawner"), PersistentDataType.STRING, "COW"));
        this.server.getPluginManager().callEvent(new BlockPlaceEvent(block, block.getState(),
                block.getRelative(BlockFace.DOWN), item, player, true, EquipmentSlot.HAND));

        assertEquals(Material.PLAYER_HEAD, block.getType());
        this.server.getScheduler().performTicks(2);

        assertEquals(Material.SPAWNER, block.getType());
        assertEquals(EntityType.COW, ((CreatureSpawner) block.getState()).getSpawnedType());
    }

    @Test
    void spawnerChanceIsTheHighestTierThePlayerHas() {
        PlayerMock player = this.server.addPlayer();
        assertTrue(mobSpawner().settings().chance(player).isEmpty());

        player.addAttachment(this.plugin, "essentials.spawnermembro", true);
        player.addAttachment(this.plugin, "essentials.spawnervipmaster", true);

        assertEquals(90.0, mobSpawner().settings().chance(player).orElseThrow().percent());
        assertEquals(Optional.of(EntityType.ZOMBIFIED_PIGLIN), mobSpawner().settings().find("PIG_ZOMBIE"));
    }

    private MobSpawnerCommand mobSpawner() {
        return this.plugin.commands().stream()
                .filter(MobSpawnerCommand.class::isInstance)
                .map(MobSpawnerCommand.class::cast)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void itemTagsAreReadFromTheCustomData() {
        assertEquals(List.of("ySpawnersV2-Item", "with space", "nested"), ItemInfoCommand.customDataKeys(
                "[minecraft:damage=1,minecraft:custom_data={ySpawnersV2-Item:\"a,b:{c\",\"with space\":2b,"
                        + "nested:{inner:[1,2]},PublicBukkitValues:{\"essentials:spawner\":\"COW\"}}]"));
        assertEquals(List.of(), ItemInfoCommand.customDataKeys("[]"));
    }

    @Test
    void newcomersSeeTheWelcomeAndRunItsCommands() throws Exception {
        edit("config.yml", "boas-vindas-chat", "&fOi {player}");
        edit("config.yml", "boas-vindas-comandos", List.of("gm 1"));
        edit("comandos/gamemode.yml", "permissoes.usar", "");
        assertTrue(this.plugin.reload());

        PlayerMock player = this.server.addPlayer();
        this.server.getScheduler().performTicks(30);

        assertEquals("Oi " + player.getName(), plain(player.nextComponentMessage()));
        assertEquals(GameMode.CREATIVE, player.getGameMode());
    }

    @Test
    void theWelcomeOfAnEarlierVersionBecomesAList() throws Exception {
        File config = new File(this.plugin.getDataFolder(), "config.yml");
        String before = "Extra: 'x'\r\n# Mensagem no chat, só para quem entrou. '' (vazio) não mostra.\r\n"
                + "Boas vindas chat: ";
        String after = "\r\n\r\n# minha nota\r\nMeu: 1 # fica\r\n";
        String header = "config-version: 1\r\n";
        Files.writeString(config.toPath(), header + before + "|\r\n\r\n  &f Seja d'agua: &6&lMeu\r\n\r\n  # {player}"
                + after);
        assertTrue(this.plugin.reload());

        String saved = Files.readString(config.toPath());
        assertTrue(saved.contains("[] não mostra.\r\nboas-vindas-chat:\r\n  - \"\"\r\n"
                + "  - \"&f Seja d'agua: &6&lMeu\"\r\n  - \"\"\r\n  - \"# {player}\"\r\n"), saved);
        // The options this short file lacks go between the two.
        assertTrue(saved.contains(after), saved);
        PlayerMock player = this.server.addPlayer();
        assertEquals("\n Seja d'agua: Meu\n\n# " + player.getName(), plain(player.nextComponentMessage()));

        // Nothing changes from then on, and an empty text becomes an empty list.
        assertTrue(this.plugin.reload());
        assertEquals(saved, Files.readString(config.toPath()));
        Files.writeString(config.toPath(), header + before + "''" + after);
        assertTrue(this.plugin.reload());
        assertTrue(Files.readString(config.toPath()).contains("boas-vindas-chat: []\r\n"));
        assertNull(this.server.addPlayer().nextComponentMessage());
    }

    @Test
    void reservedPlacesAreKeptForTheBypass() throws Exception {
        edit("config.yml", "vagas-limite", 2);
        edit("config.yml", "vagas-reservadas", 1);
        assertTrue(this.plugin.reload());

        PlayerMock first = this.server.addPlayer("Primeiro");
        PlayerMock extra = this.server.addPlayer("Sobrando");
        PlayerMock vip = new PlayerMock(this.server, "Vip");
        vip.addAttachment(this.plugin, "essentials.vagas.bypass", true);
        this.server.addPlayer(vip);
        this.server.getScheduler().performTicks(3);

        assertTrue(first.isOnline());
        assertFalse(extra.isOnline());
        assertTrue(vip.isOnline());
    }

    @Test
    void flyingIsTakenAwayInForbiddenWorlds() throws Exception {
        World world = this.server.addSimpleWorld("mundo");
        edit("comandos/fly.yml", "permissoes.usar", "");
        assertTrue(this.plugin.reload());
        PlayerMock player = addTeleportingPlayer();
        player.setGameMode(GameMode.SURVIVAL);
        player.setAllowFlight(true);

        player.teleport(new Location(world, 0, 70, 0));
        this.server.getScheduler().performTicks(3);
        assertFalse(player.getAllowFlight());

        player.performCommand("fly");
        this.server.getScheduler().performTicks(3);
        assertFalse(player.getAllowFlight());
    }

    @Test
    void explosionsBreakNothingInTheProtectedWorlds() {
        for (String name : List.of("world2", "protegido")) {
            this.server.addSimpleWorld(name);
        }
        Block safe = this.server.addSimpleWorld("WORLD_X").getBlockAt(0, 70, 0);
        assertEquals(Set.of("world"), this.plugin.settings().server().noExplosionWorlds());
        List<Block> loose = new java.util.ArrayList<>(List.of(safe));
        new BlockExplodeEvent(safe, safe.getState(), loose, 1F, ExplosionResult.DESTROY).callEvent();
        assertEquals(1, loose.size());

        Block guarded = this.server.addSimpleWorld("world").getBlockAt(0, 70, 0);
        List<Block> kept = new java.util.ArrayList<>(List.of(guarded));
        new BlockExplodeEvent(guarded, guarded.getState(), kept, 1F, ExplosionResult.DESTROY).callEvent();
        assertEquals(0, kept.size());
    }

    @Test
    void anOldConfigurationIsReorganizedKeepingItsValues() throws Exception {
        File folder = this.plugin.getDataFolder();
        Files.writeString(new File(folder, "config.yml").toPath(), String.join("\n",
                "prefixo: '&aX '",
                "Morte item vazio: punho",
                "Home blacklist world: []",
                "mensagens:",
                "  manutencao: '&cVoltamos'",
                "  uso: '{prefix}&cUse'",
                ""));
        Files.writeString(new File(folder, "whitelist.yml").toPath(), "ativada: true\njogadores: []\n");
        legacy("comandos/hat.yml");
        edit("comandos/hat.yml", "bloqueados", List.of("STONE"));
        edit("comandos/gamemode.yml", "mensagens.uso", "{prefix}&cUse /{comando}");

        assertTrue(this.plugin.reload());

        String saved = Files.readString(new File(folder, "config.yml").toPath());
        assertFalse(saved.contains("prefix"));
        assertTrue(saved.indexOf("recarregado:") > saved.indexOf("espera-comandos:"));
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new File(folder, "config.yml"));
        assertEquals("punho", config.getString("morte-item-vazio"));
        assertEquals("&cUse", config.getString("mensagem-uso"));
        assertEquals("&cVoltamos", config.getString("whitelist-mensagem"));
        assertTrue(config.getBoolean("whitelist-ativado"));
        assertEquals(List.of("none"), config.getStringList("home-mundos-proibidos"));
        assertEquals(Set.of(Material.STONE), this.plugin.settings().server().hatBlocked());
        assertTrue(new File(folder, "config-antigo.yml").exists());
        assertFalse(Files.readString(new File(folder, "comandos/gamemode.yml").toPath()).contains("{prefix}"));
        assertFalse(Files.readString(new File(folder, "comandos/hat.yml").toPath()).contains("STONE"));
    }

    @Test
    void dyingCostsTheShareOfTheHighestTier() throws Exception {
        edit("config.yml", "perda-ao-morrer.ativado", true);
        edit("config.yml", "perda-ao-morrer.maximo", 40);
        assertTrue(this.plugin.reload());
        List<Double> taken = new java.util.ArrayList<>();
        Money money = new Money() {
            @Override
            public double balance(OfflinePlayer player) {
                return 1000;
            }

            @Override
            public boolean withdraw(OfflinePlayer player, double amount) {
                return taken.add(amount);
            }
        };
        var listener = new DeathLossListener(this.plugin::settings, () -> Optional.of(money));
        this.server.getPluginManager().registerEvents(listener, this.plugin);
        PlayerMock player = this.server.addPlayer();

        player.setHealth(0);
        PlayerMock vip = this.server.addPlayer();
        vip.addAttachment(this.plugin, "essentials.deathlose.vip", true);
        edit("config.yml", "perda-ao-morrer.maximo", 0);
        assertTrue(this.plugin.reload());
        vip.setHealth(0);

        assertEquals(List.of(40.0, 50.0), taken);
        assertTrue(plain(player.nextComponentMessage()).contains("40"));
    }

    @Test
    void anEarlierInstallGetsAliasesAndTheNewPermissionNamesOnce() throws Exception {
        File folder = this.plugin.getDataFolder();
        File config = new File(folder, "config.yml");
        for (String path : List.of("config.yml", "comandos/fly.yml", "comandos/luz.yml")) {
            legacy(path);
        }
        Files.writeString(config.toPath(), Files.readString(config.toPath())
                .replace("config-version: 1", "").replace("essentials.deathlose.vip", "yessentials.deathlose.vip"));
        edit("comandos/fly.yml", "aliases", List.of());
        edit("comandos/luz.yml", "aliases", List.of("lamp"));

        assertTrue(this.plugin.reload());

        assertEquals(List.of("voar"), YamlConfiguration
                .loadConfiguration(new File(folder, "comandos/fly.yml")).getStringList("outros-nomes"));
        assertEquals(List.of("lamp"), YamlConfiguration
                .loadConfiguration(new File(folder, "comandos/luz.yml")).getStringList("outros-nomes"));
        String saved = Files.readString(config.toPath());
        assertFalse(saved.contains("yessentials."));
        assertTrue(saved.contains("versao-config: 2"));
    }

    @Test
    void theCreationTimeOfAKitLivesInItsFile() throws Exception {
        File folder = this.plugin.getDataFolder();
        File kit = new File(folder, "kits/pedra.yml");
        File old = new File(folder, "kits-criados.yml");
        Files.writeString(kit.toPath(), "# meu kit\nName: pedra\nItems: []\n");
        Files.writeString(old.toPath(), "pedra: 1234\napagado: 99\n");

        assertTrue(this.plugin.reload());

        assertEquals("# meu kit\nName: pedra\nItems: []\ncriado: 1234\n", Files.readString(kit.toPath()));
        assertFalse(old.exists());
        assertTrue(this.plugin.reload());
        assertEquals("# meu kit\nName: pedra\nItems: []\ncriado: 1234\n", Files.readString(kit.toPath()));
    }

    @Test
    void theOldSpawnFileBecomesLocations() throws Exception {
        File folder = this.plugin.getDataFolder();
        File old = new File(folder, "spawn-local.yml");
        Files.writeString(old.toPath(), "mundo: minecraft:world\nx: 5.0\ny: 70.0\nz: 6.0\nyaw: 0.0\npitch: 0.0\n");

        var spawn = new essentials.place.PlaceService(this.plugin);
        spawn.load();

        assertFalse(old.exists());
        assertEquals(5.0, YamlConfiguration.loadConfiguration(new File(folder, "dados/locations.yml")).getDouble("spawn.x"));
    }

    @Test
    void aliasesWorkForCommandsAndSubcommands() {
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);
        player.getInventory().setItemInMainHand(ItemStack.of(Material.STONE));

        player.performCommand("edititem rename Pedra Nova");
        this.server.getScheduler().performTicks(1);

        assertEquals("Pedra Nova", plain(player.getInventory().getItemInMainHand().getItemMeta().displayName()));
    }

    @Test
    void anUncommentedConfigIsRewrittenWithItsValues() throws Exception {
        File folder = this.plugin.getDataFolder();
        File config = new File(folder, "config.yml");
        Files.writeString(config.toPath(), String.join("\n",
                "config-version: 2",
                "Enderpearl cooldown: 9",
                "Craft bloqueados: []",
                "Boas vindas:",
                "  Comandos: []",
                "Vagas:",
                "  Limite: 42",
                "mensagens:",
                "  uso: '&cAssim'",
                "lose-on-death:",
                "  percents:",
                "    mvp:",
                "      order: 3",
                "      permission: a.mvp",
                "      percent: 1.0",
                "      message: 'x'",
                ""));
        Files.writeString(new File(folder, "whitelist.yml").toPath(), "ativada: true\njogadores: []\n");

        assertTrue(this.plugin.reload());

        String saved = Files.readString(config.toPath());
        assertTrue(saved.contains("# Espera, em segundos, para jogar outra ender pearl."));
        assertTrue(saved.contains("versao-config: 2"));
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(config);
        assertEquals(9, yaml.getInt("enderpearl-espera"));
        assertEquals(List.of(), yaml.getStringList("craft-itens-bloqueados"));
        assertEquals(List.of(), yaml.getStringList("boas-vindas-comandos"));
        assertEquals(42, yaml.getInt("vagas-limite"));
        assertEquals("&cAssim", yaml.getString("mensagem-uso"));
        assertFalse(yaml.contains("Vagas"));
        assertEquals(Set.of("membro", "vip", "mvp"),
                yaml.getConfigurationSection("perda-ao-morrer.porcentagens").getKeys(false));
        // Nothing made Bukkit write the file again, which would lose the layout.
        assertTrue(saved.contains("    # Jogadores comuns."));
        assertTrue(saved.contains("espera-comandos:\n  - \"/pl::5\""));
        // The stale state of whitelist.yml belongs to the older layout only.
        assertFalse(yaml.getBoolean("whitelist-ativado"));
    }

    // Above level 10 the lines need the enchantment's description, which MockBukkit does not have.
    @Test
    void levelsTheGameCanNameLeaveTheItemAlone() {
        PlayerMock player = this.server.addPlayer();
        player.setOp(true);
        player.getInventory().setItemInMainHand(ItemStack.of(Material.NETHERITE_SWORD));

        player.performCommand("enchant sharpness 10");
        this.server.getScheduler().performTicks(1);

        assertNull(player.getInventory().getItemInMainHand().getItemMeta().lore());
    }

    @Test
    void anOptionMissingFromTheConfigIsAddedInItsPlace() throws Exception {
        File config = new File(this.plugin.getDataFolder(), "config.yml");
        edit("config.yml", "enderpearl-espera", 9);
        edit("config.yml", "encantamento-nivel", null);

        assertTrue(this.plugin.reload());

        String saved = Files.readString(config.toPath());
        assertTrue(saved.contains("#   desligado = não mexe no item\nencantamento-nivel: \"romano\"\n"));
        assertEquals(9, YamlConfiguration.loadConfiguration(config).getInt("enderpearl-espera"));
    }

    @Test
    void aWorldWithoutItsOwnScoreboardTakesTheDefaultOne() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(String.join("\n",
                "padrao:",
                "  titulo: 'Geral'",
                "  linhas: ['a', 'b']",
                "mundos:",
                "  Minas:",
                "    titulo: 'Das minas'",
                "  Vazio:",
                "    linhas: []",
                ""));
        ScoreboardSettings settings = ScoreboardSettings.from(yaml, this.plugin.getSLF4JLogger());

        assertEquals("Geral", settings.layout("qualquer").orElseThrow().title());
        assertEquals("Das minas", settings.layout("minas").orElseThrow().title());
        assertEquals(List.of("a", "b"), settings.layout("MINAS").orElseThrow().lines());
        assertTrue(settings.layout("vazio").isEmpty());
    }

    @Test
    void theTabListShowsTheHeaderAndSortsPlayersByGroup() throws Exception {
        edit("sistemas/tab.yml", "ativado", true);
        edit("sistemas/tab.yml", "grupos", null);
        edit("sistemas/tab.yml", "grupos.vip.tab-prefixo", "&6[VIP] &f");
        edit("sistemas/tab.yml", "grupos._DEFAULT_.tab-prefixo", "&7[Membro] &f");
        assertTrue(this.plugin.reload());
        PlayerMock vip = this.server.addPlayer("Zeca");
        vip.addAttachment(this.plugin, "group.vip", true);
        PlayerMock member = this.server.addPlayer("Ana");

        this.server.getScheduler().performTicks(25);

        assertEquals("[VIP] Zeca", plain(vip.playerListName()));
        assertEquals("[Membro] Ana", plain(member.playerListName()));
        assertTrue(vip.getScoreboard().getTeam("000zeca") != null);
        assertTrue(vip.getScoreboard().getTeam("001ana") != null);
    }

    @Test
    void turningTheBoardsOffGivesTheMainScoreboardBack() throws Exception {
        edit("sistemas/tab.yml", "ativado", true);
        assertTrue(this.plugin.reload());
        PlayerMock player = this.server.addPlayer();
        this.server.getScheduler().performTicks(25);
        assertTrue(player.getScoreboard() != this.server.getScoreboardManager().getMainScoreboard());

        edit("sistemas/tab.yml", "ativado", false);
        edit("sistemas/scoreboard.yml", "ativado", false);
        assertTrue(this.plugin.reload());

        assertEquals(this.server.getScoreboardManager().getMainScoreboard(), player.getScoreboard());
    }

    @Test
    void theSpawnerOptionMovesFromTheConfigToTheSpawnerFile() throws Exception {
        File folder = this.plugin.getDataFolder();
        File config = new File(folder, "config.yml");
        File spawner = new File(folder, "sistemas/spawner.yml");
        legacy("config.yml");
        legacy("sistemas/spawner.yml");
        String text = Files.readString(config.toPath()).replace("\r\n", "\n");
        Files.writeString(config.toPath(), text.replace("Delay commands:",
                "# Porcentagem antiga.\n# Segunda linha.\nSpawner silktouch: true\n\nDelay commands:"));
        Files.writeString(spawner.toPath(), Files.readString(spawner.toPath()).replace("\r\n", "\n")
                .replaceAll("(?s)  # false = o spawner sempre cai.*?Ativar: false\n\n", ""));
        assertFalse(Files.readString(spawner.toPath()).contains("\n  Ativar:"));

        assertTrue(this.plugin.reload());

        assertFalse(Files.readString(config.toPath()).contains("Spawner silktouch"));
        assertFalse(Files.readString(config.toPath()).contains("Porcentagem antiga"));
        String moved = Files.readString(spawner.toPath());
        assertTrue(moved.contains("chances:\n  # false = o spawner sempre cai no chão."));
        assertTrue(YamlConfiguration.loadConfiguration(spawner).getBoolean("chances.ativado"));
        assertTrue(mobSpawner().settings().chanceOnBreak());
        assertEquals(4, mobSpawner().settings().chances().size());
    }
}
