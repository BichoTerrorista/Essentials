package essentials.menu;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import essentials.command.CommandConfig;
import essentials.config.Dictionary;
import essentials.config.Language;
import essentials.config.YamlFiles;
import essentials.message.Messages;
import essentials.message.PlaceholderNames;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.java.JavaPlugin;

/** The menus made by the admin: one file each in "personalizados/menus", opened by the commands it names. */
public final class CustomMenuService implements Listener {

    /** Portuguese paths. */
    private static final String FOLDER = "personalizados/menus/";
    private static final String EXAMPLE = FOLDER + "MenuCash.yml";
    private static final String OLD_COMMENTS = "modelos/menu-antigo.txt";

    private final JavaPlugin plugin;
    private final Supplier<Messages> messages;
    private final Dictionary dictionary;
    private volatile Map<String, CustomMenu> byCommand = Map.of();
    /** Every menu by the name of its file, in lower case. */
    private volatile Map<String, CustomMenu> byFile = Map.of();
    /** Every command the server knows from this plugin; empty until they are registered. */
    private volatile Set<String> registered = Set.of();

    /** @param messages the general ones, also used to fill the placeholders */
    public CustomMenuService(JavaPlugin plugin, Supplier<Messages> messages) {
        this.plugin = plugin;
        this.messages = messages;
        this.dictionary = Dictionary.of(plugin, EXAMPLE);
    }

    /** Brings the menus of earlier versions up to date, and all of them to the language in use; call once on startup. */
    public void updateFiles() {
        new MenuComments(YamlFiles.earlier(this.plugin, EXAMPLE), YamlFiles.earlier(this.plugin, OLD_COMMENTS),
                this.dictionary).update(folder(), this.plugin.getSLF4JLogger());
    }

    private File folder() {
        return new File(this.plugin.getDataFolder(), Language.file(FOLDER));
    }

    /** Reads the folder again. A file with an error is left out and does not affect the others. */
    public void load() {
        File folder = folder();
        // Only with the folder, so that the example does not come back after being deleted.
        if (!folder.exists()) {
            YamlFiles.create(this.plugin, EXAMPLE);
        }
        File[] files = folder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) {
            return;
        }
        Arrays.sort(files);
        Map<String, CustomMenu> found = new HashMap<>();
        Map<String, CustomMenu> all = new HashMap<>();
        for (File file : files) {
            try {
                YamlConfiguration yaml = new YamlConfiguration();
                yaml.load(file);
                CustomMenu menu = new MenuReader(
                        file.getName(), this.messages.get(), this.plugin.getSLF4JLogger())
                        .read(this.dictionary.canonical(yaml));
                all.put(file.getName().toLowerCase(Locale.ROOT), menu);
                for (String command : menu.commands()) {
                    CustomMenu other = found.putIfAbsent(command, menu);
                    if (other != null) {
                        this.plugin.getSLF4JLogger().warn(Language.of("personalizados/menus/{}: /{} já abre {}.",
                    "custom/menus/{}: /{} already opens {}."),
                                file.getName(), command, other.file());
                    } else if (!this.registered.isEmpty() && !this.registered.contains(command)) {
                        this.plugin.getSLF4JLogger().warn(Language.of("personalizados/menus/{}: /{} é novo e funciona depois de reiniciar o servidor.",
                    "custom/menus/{}: /{} is new and works after a restart."),
                                file.getName(), command);
                    }
                }
            } catch (IOException | InvalidConfigurationException | RuntimeException exception) {
                this.plugin.getSLF4JLogger().error(Language.of("Não foi possível carregar personalizados/menus/{}.",
                    "Could not load custom/menus/{}."), file.getName(), exception);
            }
        }
        for (CustomMenu menu : all.values()) {
            menu.buttons().stream().flatMap(button -> Stream.of(button.left(), button.right())).distinct()
                    .filter(action -> action.type() == MenuAction.Type.OPEN && !all.containsKey(action.value()))
                    .forEach(action -> this.plugin.getSLF4JLogger().warn(
                            Language.of("personalizados/menus/{}: \"open: {}\" não existe.",
                    "custom/menus/{}: \"open: {}\" does not exist."), menu.file(), action.value()));
        }
        this.byFile = Map.copyOf(all);
        this.byCommand = Map.copyOf(found);
    }

    /** Registers the commands of the menus, except the ones the plugin itself already has. */
    public void register(Commands registrar, Set<String> taken) {
        Set<String> all = new HashSet<>(taken);
        for (String name : this.byCommand.keySet()) {
            if (all.add(name)) {
                registrar.register(Commands.literal(name)
                        // A menu removed on reload hides its command right away.
                        .requires(source -> source.getExecutor() instanceof Player && this.byCommand.containsKey(name))
                        .executes(context -> open(context, name))
                        .build(), Language.of("Abre um menu", "Open a menu"));
            }
        }
        this.registered = Set.copyOf(all);
    }

    /**
     * Lets a menu use the name of a command of the plugin: "/kit" opens the menu that asks for it,
     * and "/kit vip" is still the command.
     */
    public Command<CommandSourceStack> orMenu(Command<CommandSourceStack> original) {
        return context -> {
            String typed = context.getNodes().getFirst().getNode().getName();
            String name = typed.substring(typed.indexOf(':') + 1);
            return this.byCommand.containsKey(name) && context.getSource().getExecutor() instanceof Player
                    ? open(context, name) : original.run(context);
        };
    }

    private int open(CommandContext<CommandSourceStack> context, String name) {
        CustomMenu menu = this.byCommand.get(name);
        if (menu == null || !(context.getSource().getExecutor() instanceof Player player)) {
            return 0;
        }
        return open(player, menu) ? Command.SINGLE_SUCCESS : 0;
    }

    private boolean open(Player player, CustomMenu menu) {
        if (!CommandConfig.allowed(player, menu.permission())) {
            this.messages.get().send(player, "sem-permissao");
            return false;
        }
        player.openInventory(new CustomMenuHolder(menu, player, this.messages.get()).getInventory());
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof CustomMenuHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof CustomMenuHolder menu)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !event.isLeftClick() && !event.isRightClick()) {
            return;
        }
        // The raw slot of the player's own inventory is past the end of the menu.
        MenuAction action = menu.action(event.getRawSlot(), event.isRightClick());
        if (action.type() != MenuAction.Type.NONE && menu.use()) {
            // A menu cannot be opened or closed while the click is still being handled.
            player.getScheduler().run(this.plugin, task -> run(player, menu, action), () -> { });
        }
    }

    private void run(Player player, CustomMenuHolder menu, MenuAction action) {
        String line = PlaceholderNames.replace(action.value(), "jogador", player.getName());
        switch (action.type()) {
            case PLAYER -> runAs(player, line);
            case CHAT -> player.chat(line);
            case CONSOLE -> Bukkit.getGlobalRegionScheduler().execute(this.plugin,
                    () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line));
            case OPEN -> {
                CustomMenu target = this.byFile.get(action.value());
                if (target != null) {
                    open(player, target);
                }
            }
            case NONE -> { }
        }
        // Only now, so that going from one menu to another does not move the mouse.
        close(player, menu);
    }

    /**
     * Like typing it, for the plugins that watch or block commands, but without the line
     * "issued server command" that the server writes in the console for each typed one.
     */
    private static void runAs(Player player, String command) {
        PlayerCommandPreprocessEvent event = new PlayerCommandPreprocessEvent(player, "/" + command);
        if (event.callEvent()) {
            String line = event.getMessage();
            player.performCommand(line.startsWith("/") ? line.substring(1) : line);
        }
    }

    private static void close(Player player, CustomMenuHolder menu) {
        if (openMenu(player) == menu) {
            player.closeInventory();
        }
    }

    /** @return the custom menu the player has open, or {@code null} */
    private static CustomMenuHolder openMenu(Player player) {
        Inventory top = player.getOpenInventory().getTopInventory();
        return top != null && top.getHolder(false) instanceof CustomMenuHolder menu ? menu : null;
    }

    /** Nothing protects the items of a menu once the plugin is off. */
    public void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (openMenu(player) != null) {
                player.closeInventory();
            }
        }
    }
}
