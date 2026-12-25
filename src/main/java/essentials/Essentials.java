package essentials;

import essentials.announcement.AnnouncementService;
import essentials.announcement.AnnouncementSettings;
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
import essentials.command.home.VisibilityCommand;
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
import essentials.command.nick.NickCommand;
import essentials.command.menu.WorkbenchCommand;
import essentials.command.place.PlaceCommand;
import essentials.command.place.SetPlaceCommand;
import essentials.command.player.FeedCommand;
import essentials.command.player.FlyCommand;
import essentials.command.player.GodCommand;
import essentials.command.player.HealCommand;
import essentials.command.potion.PotionCommand;
import essentials.command.potion.StackCommand;
import essentials.command.smelt.SmeltCommand;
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
import essentials.config.Dictionary;
import essentials.config.FileLayout;
import essentials.config.GeneralSettings;
import essentials.config.Language;
import essentials.config.LanguageFiles;
import essentials.config.Quotes;
import essentials.config.SpawnFiles;
import essentials.config.YamlFiles;
import essentials.custom.CustomCommandService;
import essentials.custom.CustomPlaceholders;
import essentials.home.HomeService;
import essentials.hook.PlaceholderApiHook;
import essentials.hook.VaultHook;
import essentials.hook.WorldGuardHook;
import essentials.kit.KitClaims;
import essentials.kit.KitService;
import essentials.light.LightService;
import essentials.listener.AdvancementListener;
import essentials.listener.AnnouncementListener;
import essentials.listener.BackListener;
import essentials.listener.CommandDelayListener;
import essentials.listener.CommandProtectionListener;
import essentials.listener.DeathLossListener;
import essentials.listener.ElevatorListener;
import essentials.listener.EnchantLevelListener;
import essentials.listener.EnderPearlListener;
import essentials.listener.EntityRulesListener;
import essentials.listener.ExplosionListener;
import essentials.listener.FlyRulesListener;
import essentials.listener.ForgeListener;
import essentials.listener.HeadDropListener;
import essentials.listener.InvseeListener;
import essentials.listener.ItemRulesListener;
import essentials.listener.ItemStackListener;
import essentials.listener.KitListener;
import essentials.listener.LightListener;
import essentials.listener.MobStackListener;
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
import essentials.menu.CustomMenuService;
import essentials.message.MessageStyle;
import essentials.message.PlaceholderResolver;
import essentials.nick.NickService;
import essentials.place.PlaceService;
import essentials.stack.ItemStackService;
import essentials.stack.MobStackService;
import essentials.stack.StackSettings;
import essentials.storage.BackgroundWriter;
import essentials.storage.Database;
import essentials.storage.PlayerPrefs;
import essentials.tpa.TpaService;
import essentials.vanish.VanishService;
import essentials.warp.WarpService;
import essentials.whitelist.WhitelistService;
import essentials.world.VoidGenerator;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.Location;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.Plugin;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Entry point: wiring and lifecycle only.
 *
 * <p>Not {@code final} on purpose: MockBukkit creates a proxy subclass of the main class in tests.
 */
public class Essentials extends JavaPlugin {

    private volatile GeneralSettings settings;
    private volatile StackSettings stackSettings;
    private List<FeatureCommand> commands = List.of();
    private PlaceholderResolver placeholders = PlaceholderResolver.NONE;
    private PlaceService places;
    private WarpService warps;
    private KitService kits;
    private CustomMenuService menus;
    private CustomCommandService customCommands;
    private CustomPlaceholders customPlaceholders;
    private AnnouncementService announcements;
    /** Withdraws our placeholders from PlaceholderAPI. */
    private Runnable withdrawPlaceholders = () -> { };
    private HomeService homes;
    private KitClaims kitClaims;
    private PlayerPrefs prefs;
    private NickService nicks;
    private BackgroundWriter files;
    private Database database;
    private WhitelistService whitelist;
    private WorldRulesListener worldRules;
    private EnchantLevelListener enchantLevels;
    private ElevatorListener elevators;
    private PlayerBoards boards;
    private TabService tab;
    private ScoreboardService sidebars;
    /** Null when the StackMobs plugin does it. */
    private MobStackService mobStacks;
    private ItemStackService itemStacks;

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
        YamlConfiguration config = Dictionary.of(this, "config.yml")
                .canonical(YamlConfiguration.loadConfiguration(config().toFile()));
        return voidId && config.getBoolean("gerador-mundo-vazio", true) ? new VoidGenerator() : null;
    }

    @Override
    public void onEnable() {
        // Before anything else: the console is already in this language.
        Language.use(Language.chosen(config()));
        printBanner();
        try {
            start();
        } catch (LinkageError | RuntimeException exception) {
            getComponentLogger().error(Component.text(Language.of("Essentials não foi carregado com sucesso", "Essentials was not loaded"), NamedTextColor.RED));
            getSLF4JLogger().error(Language.of("Não foi possível iniciar; desativando o plugin.",
                    "Could not start, disabling plugin."), exception);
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
                Language.of(" Por: ", " By: ") + String.join(", ", getPluginMeta().getAuthors()) + " - V " + getPluginMeta().getVersion(),
                NamedTextColor.GRAY));
        getComponentLogger().info(Component.empty());
    }

    private Path config() {
        return getDataFolder().toPath().resolve("config.yml");
    }

    /** Where each file is, how it is written and in which language, in this order: each step needs the one before. */
    private void updateFiles() {
        FileLayout.update(getDataFolder(), getSLF4JLogger());
        ConfigMigration.run(this);
        Quotes.update(getDataFolder(), getSLF4JLogger());
        LanguageFiles.update(getDataFolder(), getSLF4JLogger());
        SpawnFiles.update(this);
    }

    private void start() {
        updateFiles();
        this.customPlaceholders = new CustomPlaceholders(this);
        this.nicks = new NickService(this);
        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            PlaceholderApiHook hook = new PlaceholderApiHook();
            this.placeholders = hook;
            this.withdrawPlaceholders = hook.offer(this, this.customPlaceholders, this.nicks::placeholder);
        }
        this.places = new PlaceService(this);
        this.places.load();
        this.worldRules = new WorldRulesListener(this::settings);
        this.prefs = new PlayerPrefs(this);
        LightService light = new LightService(this.prefs);
        this.files = BackgroundWriter.start();
        this.warps = new WarpService(this, this.files);
        this.kits = new KitService(this, this.files);
        this.menus = new CustomMenuService(this, () -> settings().messages());
        this.customCommands = new CustomCommandService(this, () -> settings().messages());
        this.announcements = new AnnouncementService(this, () -> settings().messages());
        BackService back = new BackService(this);
        TpCommand tp = new TpCommand(this);
        VanishService vanish = new VanishService(this);
        WarpCommand warp = new WarpCommand(this, this.warps, vanish::isVanished);
        VanishCommand vanishCommand = new VanishCommand(this, vanish);
        InvseeCommand invsee = new InvseeCommand(this);
        GodCommand god = new GodCommand(this);
        LobbyCommand lobby = new LobbyCommand(this);
        OnlineCommand online = new OnlineCommand(this, vanish);
        TpaService requests = new TpaService();
        TpAnswerCommand tpAccept = TpAnswerCommand.accept(this, requests);
        TpAnswerCommand tpDeny = TpAnswerCommand.deny(this, requests);
        TpToggleCommand tpToggle = new TpToggleCommand(this, this.prefs);
        this.homes = new HomeService(this);
        this.kitClaims = new KitClaims(this);
        VisibilityCommand openHome = VisibilityCommand.open(this, this.homes);
        VisibilityCommand closeHome = VisibilityCommand.close(this, this.homes);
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
        this.elevators = new ElevatorListener(this, this::settings);
        this.boards = new PlayerBoards();
        BoardText boardText = new BoardText(this.placeholders);
        this.tab = new TabService(this, this.boards, boardText, new GroupSource(this));
        this.sidebars = new ScoreboardService(this, this.boards, boardText);
        this.tab.start();
        this.sidebars.start();

        // Every new command goes in this list.
        this.commands = List.of(
                new GameModeCommand(this),
                PlaceCommand.spawn(this, this.places),
                SetPlaceCommand.spawn(this, this.places),
                SetPlaceCommand.vipSpawn(this, this.places),
                PlaceCommand.shop(this, this.places),
                PlaceCommand.vipShop(this, this.places),
                SetPlaceCommand.shop(this, this.places),
                SetPlaceCommand.vipShop(this, this.places),
                new LightCommand(this, light),
                new NickCommand(this, this.nicks),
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
                online,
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
                new HomeCommand(this, this.homes, homeList, openHome, closeHome),
                openHome,
                closeHome,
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
            throw new IllegalStateException(Language.of("Não foi possível abrir o banco de dados: ",
                    "Could not open the database: ") + exception.getMessage(), exception);
        }
        this.homes.open(this.database);
        this.kitClaims.open(this.database);
        this.prefs.open(this.database);
        this.nicks.open(this.database);
        this.kits.updateFiles();
        this.warps.updateFiles();
        this.menus.updateFiles();
        // After the configuration, which says what a kit or warp file has by default.
        this.kits.load();
        this.warps.load();
        this.menus.load();
        this.whitelist.open(this.database, settings().server().whitelist());

        List<Listener> listeners = List.of(
                slots,
                fullServer,
                this.homes,
                this.kitClaims,
                this.prefs,
                this.nicks,
                new AnnouncementListener(this::settings, player -> vanish.isVanished(player) || slots.refused(player)),
                new WelcomeListener(this, this::settings, slots::refused),
                new ServerListListener(this::settings, this.whitelist),
                flyRules.get(),
                new ExplosionListener(this::settings),
                new DeathLossListener(this::settings, () -> VaultHook.find(getServer())),
                new SpawnListener(this.places, this::settings),
                new LightListener(light, this::settings),
                this.worldRules,
                new EntityRulesListener(this::settings),
                new ItemRulesListener(this::settings),
                new AdvancementListener(this::settings),
                new ForgeListener(this, this::settings),
                this.enchantLevels,
                this.elevators,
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
                this.menus,
                new TpaListener(requests),
                new WhitelistListener(this.whitelist, this::settings),
                new SpawnerListener(this, mobSpawner, this::settings),
                god);
        listeners.forEach(listener -> getServer().getPluginManager().registerEvents(listener, this));
        startStacks();
        applyWorldRules();

        lobby.openChannel();
        online.openChannel();

        // After a plugin reload, whoever was vanished is still online.
        getServer().getOnlinePlayers()
                .forEach(player -> player.getScheduler().run(this, task -> vanish.restore(player), () -> { }));

        // The handler runs again on /minecraft:reload, so it must be idempotent.
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            new EssentialsCommand(this).register(event.registrar());
            Set<String> names = new HashSet<>(Set.of("essentials"));
            for (FeatureCommand command : this.commands) {
                command.register(event.registrar(), this.menus::orMenu);
                if (command.config().enabled()) {
                    names.add(command.config().name());
                    names.addAll(command.config().aliases());
                }
            }
            this.customCommands.register(event.registrar(), names);
            this.menus.register(event.registrar(), names);
        });
    }

    private void startStacks() {
        if (getServer().getPluginManager().getPlugin("StackMobs") == null) {
            this.mobStacks = new MobStackService(() -> this.stackSettings, this::settings);
            getServer().getPluginManager().registerEvents(
                    new MobStackListener(this.mobStacks, () -> this.stackSettings), this);
        } else {
            getSLF4JLogger().warn(Language.of(
                    "O plugin StackMobs está instalado: os mobs do sistemas/stack.yml ficam por conta dele. "
                            + "Remova o StackMobs para usar os do Essentials.",
                    "The StackMobs plugin is installed: the mobs of systems/stack.yml are left to it. "
                            + "Remove StackMobs to use the ones of Essentials."));
        }
        this.itemStacks = new ItemStackService(this, () -> this.stackSettings, this::settings);
        getServer().getPluginManager().registerEvents(new ItemStackListener(this, this.itemStacks), this);
        refreshStacks();
    }

    /** What is in chunks that are not loaded is brought up to date when they load. */
    private void refreshStacks() {
        for (World world : getServer().getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Item item) {
                    item.getScheduler().run(this, task -> this.itemStacks.refresh(item), null);
                } else if (this.mobStacks != null && entity instanceof LivingEntity && !(entity instanceof Player)) {
                    entity.getScheduler().run(this, task -> this.mobStacks.refresh(entity), null);
                }
            }
        }
    }

    @Override
    public void onDisable() {
        this.withdrawPlaceholders.run();
        if (this.tab != null) {
            this.tab.shutdown();
            this.sidebars.shutdown();
            this.boards.releaseAll();
        }
        if (this.elevators != null) {
            this.elevators.hideAll();
        }
        if (this.kits != null) {
            this.kits.closeEditors();
        }
        if (this.menus != null) {
            this.menus.closeAll();
        }
        if (this.places != null) {
            this.places.save();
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
            // "/whitelist on" writes config.yml in the background: it has to be there before the file is read.
            this.files.flush();
            load();
        } catch (RuntimeException exception) {
            getSLF4JLogger().error(Language.of("Não foi possível recarregar; a configuração anterior continua valendo.",
                    "Reload failed, keeping the previous configuration."), exception);
            return false;
        }
        if (Language.chosen(config()) != Language.current()) {
            getSLF4JLogger().warn(Language.of(
                    "O idioma do config.yml mudou: reinicie o servidor para os arquivos e textos ficarem em inglês.",
                    "The language of config.yml changed: restart the server to have the files and texts in Portuguese."));
        }
        this.kits.load();
        this.warps.load();
        this.menus.load();
        this.whitelist.load(settings().server().whitelist());
        applyWorldRules();
        refreshStacks();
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
        TabSettings tabSettings = TabSettings.from(YamlFiles.loadCompleted(this, "sistemas/tab.yml"));
        ScoreboardSettings boardSettings = ScoreboardSettings.from(YamlFiles.loadCompleted(this, "sistemas/scoreboard.yml"), getSLF4JLogger());
        StackSettings newStacks = StackSettings.from(YamlFiles.load(this, "sistemas/stack.yml"), getSLF4JLogger());
        AnnouncementSettings newAnnouncements =
                AnnouncementSettings.from(YamlFiles.loadCompleted(this, "sistemas/anuncios.yml"), getSLF4JLogger());
        Runnable customChanges = this.customCommands.prepare();
        Runnable placeholderChanges = this.customPlaceholders.prepare();
        this.settings = general;
        this.stackSettings = newStacks;
        this.elevators.hideAll();
        changes.forEach(Runnable::run);
        customChanges.run();
        placeholderChanges.run();
        this.announcements.apply(newAnnouncements);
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