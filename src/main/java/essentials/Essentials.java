package essentials;

import essentials.back.BackService;
import essentials.board.BoardText;
import essentials.board.GroupSource;
import essentials.board.PlayerBoards;
import essentials.board.ScoreboardService;
import essentials.board.ScoreboardSettings;
import essentials.board.TabService;
import essentials.board.TabSettings;
import essentials.command.admin.SudoCommand;
import essentials.command.admin.WhitelistCommand;
import essentials.command.admin.WorldBorderCommand;
import essentials.command.anvil.AnvilCommand;
import essentials.command.back.BackCommand;
import essentials.command.chat.ClearChatCommand;
import essentials.command.chest.EnderChestCommand;
import essentials.command.compact.CompactCommand;
import essentials.command.EssentialsCommand;
import essentials.command.FeatureCommand;
import essentials.command.gamemode.GameModeCommand;
import essentials.command.hat.HatCommand;
import essentials.command.home.DelHomeCommand;
import essentials.command.home.HomeCommand;
import essentials.command.home.HomesCommand;
import essentials.command.home.SetHomeCommand;
import essentials.command.info.OnlineCommand;
import essentials.command.info.PingCommand;
import essentials.command.invsee.InvseeCommand;
import essentials.command.item.EditItemCommand;
import essentials.command.item.EnchantCommand;
import essentials.command.item.GiveAllCommand;
import essentials.command.item.ItemInfoCommand;
import essentials.command.item.SkullCommand;
import essentials.command.kit.CreateKitCommand;
import essentials.command.kit.DeleteKitCommand;
import essentials.command.kit.EditKitCommand;
import essentials.command.kit.KitCommand;
import essentials.command.kit.ViewKitCommand;
import essentials.command.light.LightCommand;
import essentials.command.lobby.LobbyCommand;
import essentials.command.menu.TrashCommand;
import essentials.command.menu.WorkbenchCommand;
import essentials.command.player.FeedCommand;
import essentials.command.player.FlyCommand;
import essentials.command.player.GodCommand;
import essentials.command.player.HealCommand;
import essentials.command.potion.PotionCommand;
import essentials.command.potion.StackCommand;
import essentials.command.smelt.SmeltCommand;
import essentials.command.spawn.SetSpawnCommand;
import essentials.command.spawn.SpawnCommand;
import essentials.command.spawner.MobSpawnerCommand;
import essentials.command.tag.TagCommand;
import essentials.command.teleport.TpCommand;
import essentials.command.teleport.TpHereCommand;
import essentials.command.tpa.TpaCommand;
import essentials.command.tpa.TpAnswerCommand;
import essentials.command.tpa.TpToggleCommand;
import essentials.command.vanish.VanishCommand;
import essentials.command.warp.DelWarpCommand;
import essentials.command.warp.SetWarpCommand;
import essentials.command.warp.WarpCommand;
import essentials.compat.Compat;
import essentials.config.ConfigMigration;
import essentials.config.DatabaseSettings;
import essentials.config.GeneralSettings;
import essentials.config.YamlFiles;
import essentials.home.HomeService;
import essentials.hook.PlaceholderApiHook;
import essentials.hook.VaultHook;
import essentials.hook.WorldGuardHook;
import essentials.kit.KitClaims;
import essentials.kit.KitService;
import essentials.light.LightService;
import essentials.listener.AnnouncementListener;
import essentials.listener.BackListener;
import essentials.listener.CommandDelayListener;
import essentials.listener.CommandProtectionListener;
import essentials.listener.DeathLossListener;
import essentials.listener.EnchantLevelListener;
import essentials.listener.EnderPearlListener;
import essentials.listener.EntityRulesListener;
import essentials.listener.ExplosionListener;
import essentials.listener.FlyRulesListener;
import essentials.listener.ForgeListener;
import essentials.listener.HeadDropListener;
import essentials.listener.InvseeListener;
import essentials.listener.ItemRulesListener;
import essentials.listener.KitListener;
import essentials.listener.LightListener;
import essentials.listener.SelfTeleportListener;
import essentials.listener.ServerListListener;
import essentials.listener.SlotsListener;
import essentials.listener.SpawnerListener;
import essentials.listener.SpawnListener;
import essentials.listener.TpaListener;
import essentials.listener.VanishListener;
import essentials.listener.WelcomeListener;
import essentials.listener.WhitelistListener;
import essentials.listener.WorldRulesListener;
import essentials.message.MessageStyle;
import essentials.message.PlaceholderResolver;
import essentials.spawn.SpawnService;
import essentials.storage.BackgroundWriter;
import essentials.storage.Database;
import essentials.storage.PlayerPrefs;
import essentials.tpa.TpaService;
import essentials.vanish.VanishService;
import essentials.warp.WarpService;
import essentials.whitelist.WhitelistService;
import essentials.world.VoidGenerator;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.Plugin;

/**
 * Entry point: wiring and lifecycle only.
 *
 * <p>Not {@code final} on purpose: MockBukkit creates a proxy subclass of the main class in tests.
 */
public class Essentials extends JavaPlugin {

    private volatile GeneralSettings settings;
    private List<FeatureCommand> commands = List.of();
    private PlaceholderResolver placeholders = PlaceholderResolver.NONE;
    private SpawnService spawn;
    private WarpService warps;
    private KitService kits;
    private HomeService homes;
    private KitClaims kitClaims;
    private PlayerPrefs prefs;
    private BackgroundWriter files;
    private Database database;
    private WhitelistService whitelist;
    private WorldRulesListener worldRules;
    private EnchantLevelListener enchantLevels;
    private PlayerBoards boards;
    private TabService tab;
    private ScoreboardService sidebars;

    @Override
    public void onLoad() {
        // Paper writes "Enabling <name>" through the plugin's own logger, so it can be left out there.
        getLogger().setFilter(record -> !record.getMessage().contains("Enabling "));
    }

    /** Worlds declared with "generator: Essentials" in bukkit.yml (or created with -g Essentials) are made empty. */
    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) {
        boolean voidId = id == null || id.isBlank() || id.equalsIgnoreCase("void");
        // Called while the worlds load, before onEnable: the file is read directly.
        return voidId && getConfig().getBoolean("Gerador de mundo vazio", true) ? new VoidGenerator() : null;
    }

    @Override
    public void onEnable() {
        printBanner();
        try {
            start();
        } catch (LinkageError | RuntimeException exception) {
            getComponentLogger().error(Component.text("Essentials não foi carregado com sucesso", NamedTextColor.RED));
            getSLF4JLogger().error("Could not start, disabling plugin.", exception);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    /** The same banner as the Lobby: the name in letters, then the author and the version. */
    private void printBanner() {
        TextColor orange = TextColor.color(0xFFA600);
        String[] art = {
            " _____  ____   ____   _____  _   _  _____  ___     _     _      ____",
            "| ____|/ ___| / ___| | ____|| \\ | ||_   _||_ _|   / \\   | |    / ___|",
            "|  _|  \\___ \\ \\___ \\ |  _|  |  \\| |  | |   | |   / _ \\  | |    \\___ \\",
            "| |___  ___) | ___) || |___ | |\\  |  | |   | |  / ___ \\ | |___  ___) |",
            "|_____||____/ |____/ |_____||_| \\_|  |_|  |___|/_/   \\_\\|_____||____/"
        };
        for (String line : art) {
            getComponentLogger().info(Component.text(line, orange));
        }
        getComponentLogger().info(Component.text(
                " Por: " + String.join(", ", getPluginMeta().getAuthors()) + " - V " + getPluginMeta().getVersion(),
                NamedTextColor.GRAY));
        getComponentLogger().info(Component.empty());
    }

    private void start() {
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            this.placeholders = new PlaceholderApiHook();
        }
        this.spawn = new SpawnService(this);
        this.spawn.load();
        this.worldRules = new WorldRulesListener(this::settings);
        this.prefs = new PlayerPrefs(this);
        LightService light = new LightService(this.prefs);
        this.files = BackgroundWriter.start();
        this.warps = new WarpService(this, this.files);
        this.kits = new KitService(this, this.files);
        BackService back = new BackService(this);
        TpCommand tp = new TpCommand(this);
        VanishService vanish = new VanishService(this);
        WarpCommand warp = new WarpCommand(this, this.warps, vanish::isVanished);
        VanishCommand vanishCommand = new VanishCommand(this, vanish);
        InvseeCommand invsee = new InvseeCommand(this);
        GodCommand god = new GodCommand(this);
        LobbyCommand lobby = new LobbyCommand(this);
        TpaService requests = new TpaService();
        TpAnswerCommand tpAccept = TpAnswerCommand.accept(this, requests);
        TpAnswerCommand tpDeny = TpAnswerCommand.deny(this, requests);
        TpToggleCommand tpToggle = new TpToggleCommand(this, this.prefs);
        this.homes = new HomeService(this);
        this.kitClaims = new KitClaims(this);
        HomesCommand homeList = new HomesCommand(this, this.homes, this::settings);
        this.whitelist = new WhitelistService(this, this.files);
        SlotsListener slots = new SlotsListener(this, this::settings);
        Listener fullServer = Compat.fullServer(slots::enabled);
        Plugin worldGuard = getServer().getPluginManager().getPlugin("WorldGuard");
        Function<Location, Set<String>> regions =
                worldGuard != null ? new WorldGuardHook(worldGuard, getSLF4JLogger()) : location -> Set.of();
        // The command and the rule need each other: the command is bound after both exist.
        AtomicReference<FlyRulesListener> flyRules = new AtomicReference<>();
        FlyCommand fly = new FlyCommand(this, player -> flyRules.get().forbidden(player, player.getLocation()));
        flyRules.set(new FlyRulesListener(this, this::settings, regions, fly::refuse));
        MobSpawnerCommand mobSpawner = new MobSpawnerCommand(this);
        this.enchantLevels = new EnchantLevelListener(this, this::settings);
        this.boards = new PlayerBoards();
        BoardText boardText = new BoardText(this.placeholders);
        this.tab = new TabService(this, this.boards, boardText, new GroupSource(this));
        this.sidebars = new ScoreboardService(this, this.boards, boardText);
        this.tab.start();
        this.sidebars.start();

        // Every new command goes in this list.
        this.commands = List.of(
                new GameModeCommand(this),
                new SpawnCommand(this, this.spawn),
                new SetSpawnCommand(this, this.spawn),
                new LightCommand(this, light),
                new HatCommand(this, () -> settings().server().hatBlocked()),
                tp,
                new TpHereCommand(this),
                warp,
                new SetWarpCommand(this, this.warps, warp),
                new DelWarpCommand(this, this.warps),
                new AnvilCommand(this),
                new BackCommand(this, back, this::settings),
                new ClearChatCommand(this),
                new CompactCommand(this, this::settings),
                new SmeltCommand(this, this::settings),
                new EnderChestCommand(this),
                new EditItemCommand(this, this.enchantLevels),
                new EnchantCommand(this, this.enchantLevels),
                new FeedCommand(this),
                fly,
                new GiveAllCommand(this),
                vanishCommand,
                god,
                new HealCommand(this),
                invsee,
                lobby,
                new OnlineCommand(this, vanish),
                new PingCommand(this),
                new PotionCommand(this),
                new StackCommand(this),
                new SkullCommand(this),
                new TrashCommand(this),
                new WorkbenchCommand(this),
                new KitCommand(this, this.kits, this.kitClaims),
                new ViewKitCommand(this, this.kits),
                new CreateKitCommand(this, this.kits),
                new EditKitCommand(this, this.kits),
                new DeleteKitCommand(this, this.kits),
                new TpaCommand(this, requests, tpAccept, tpDeny, tpToggle),
                tpAccept,
                tpDeny,
                tpToggle,
                new HomeCommand(this, this.homes, homeList),
                homeList,
                new SetHomeCommand(this, this.homes, homeList),
                new DelHomeCommand(this, this.homes),
                new SudoCommand(this),
                new TagCommand(this),
                new ItemInfoCommand(this),
                new WorldBorderCommand(this),
                new WhitelistCommand(this, this.whitelist),
                mobSpawner);
        load();

        try {
            this.database = Database.open(this, DatabaseSettings.from(YamlFiles.load(this, "config.yml")));
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not open the database: " + exception.getMessage(), exception);
        }
        this.homes.open(this.database);
        this.kitClaims.open(this.database);
        this.prefs.open(this.database);
        // After the configuration, which says what a kit or warp file has by default.
        this.kits.load();
        this.warps.load();
        this.whitelist.open(this.database, settings().server().whitelist());

        List<Listener> listeners = List.of(
                slots,
                fullServer,
                this.homes,
                this.kitClaims,
                this.prefs,
                new AnnouncementListener(this::settings, player -> vanish.isVanished(player) || slots.refused(player)),
                new WelcomeListener(this, this::settings, slots::refused),
                new ServerListListener(this::settings, this.whitelist),
                flyRules.get(),
                new ExplosionListener(this::settings),
                new DeathLossListener(this::settings, () -> VaultHook.find(getServer())),
                new SpawnListener(this.spawn, this::settings),
                new LightListener(light, this::settings),
                this.worldRules,
                new EntityRulesListener(this::settings),
                new ItemRulesListener(this::settings),
                new ForgeListener(this, this::settings),
                this.enchantLevels,
                this.boards,
                this.tab,
                this.sidebars,
                new HeadDropListener(this::settings),
                new CommandDelayListener(this::settings),
                new CommandProtectionListener(this::settings),
                new EnderPearlListener(this, this::settings),
                new BackListener(back, this::settings),
                new SelfTeleportListener(tp),
                new VanishListener(vanish, vanishCommand, this::settings, invsee::open),
                new InvseeListener(this),
                new KitListener(this.kits),
                new TpaListener(requests),
                new WhitelistListener(this.whitelist, this::settings),
                new SpawnerListener(this, mobSpawner, this::settings),
                god);
        listeners.forEach(listener -> getServer().getPluginManager().registerEvents(listener, this));
        applyWorldRules();

        getServer().getMessenger().registerOutgoingPluginChannel(this, "essentials:lobby");
        getServer().getMessenger().registerIncomingPluginChannel(this, "essentials:lobby", lobby);

        // After a plugin reload, whoever was vanished is still online.
        getServer().getOnlinePlayers()
                .forEach(player -> player.getScheduler().run(this, task -> vanish.restore(player), () -> { }));

        // The handler runs again on /minecraft:reload, so it must be idempotent.
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            new EssentialsCommand(this).register(event.registrar());
            this.commands.forEach(command -> command.register(event.registrar()));
        });
    }

    @Override
    public void onDisable() {
        if (this.tab != null) {
            this.tab.shutdown();
            this.sidebars.shutdown();
            this.boards.releaseAll();
        }
        if (this.kits != null) {
            this.kits.closeEditors();
        }
        if (this.spawn != null) {
            this.spawn.save();
        }
        // After everything that writes: the queued saves finish first.
        if (this.files != null) {
            this.files.close();
        }
        if (this.database != null) {
            this.database.close();
        }
    }

    /** Game rules belong to the global region. */
    private void applyWorldRules() {
        getServer().getGlobalRegionScheduler()
                .execute(this, () -> getServer().getWorlds().forEach(this.worldRules::apply));
    }

    /**
     * Reloads config.yml and every file in "comandos".
     *
     * @return false when some file is invalid; the previous configuration is then kept
     */
    public boolean reload() {
        try {
            load();
        } catch (RuntimeException exception) {
            getSLF4JLogger().error("Reload failed, keeping the previous configuration.", exception);
            return false;
        }
        this.kits.load();
        this.warps.load();
        this.whitelist.load(settings().server().whitelist());
        applyWorldRules();
        for (Player player : getServer().getOnlinePlayers()) {
            player.getScheduler().run(this, task -> {
                // Resend the command tree so enabled/disabled commands show up correctly.
                player.updateCommands();
                // The way levels are written may have changed.
                this.enchantLevels.update(player.getInventory());
            }, () -> { });
        }
        return true;
    }

    /** Reads every file first and only then applies them. */
    private void load() {
        ConfigMigration.run(this);
        GeneralSettings general = GeneralSettings.from(YamlFiles.load(this, "config.yml"), this.placeholders, getSLF4JLogger());
        MessageStyle style = new MessageStyle(this.placeholders);
        List<Runnable> changes = this.commands.stream().map(command -> command.prepare(style)).toList();
        TabSettings tabSettings = TabSettings.from(YamlFiles.loadAsWritten(this, "tab.yml"));
        ScoreboardSettings boardSettings = ScoreboardSettings.from(YamlFiles.loadAsWritten(this, "scoreboard.yml"), getSLF4JLogger());
        this.settings = general;
        changes.forEach(Runnable::run);
        this.tab.apply(tabSettings);
        this.sidebars.apply(boardSettings);
        // Whoever has neither a tab list nor a sidebar of ours gets the server scoreboard back.
        if (!this.tab.active() && !this.sidebars.active()) {
            this.boards.releaseAll();
        }
    }

    /** Waits for the files queued to be written; for tests, which read them right after a command. */
    public void flushFiles() {
        this.files.flush();
    }

    public GeneralSettings settings() {
        return Objects.requireNonNull(this.settings, "configuration not loaded");
    }

    public List<FeatureCommand> commands() {
        return this.commands;
    }
}