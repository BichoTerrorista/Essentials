package essentials.command.warp;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.message.LegacyFormat;
import essentials.message.MessageStyle;
import essentials.warp.Warp;
import essentials.warp.WarpService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Keyed;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /warp <name>} and {@code /warp list}. What happens on arrival is in the file of each warp. */
public final class WarpCommand extends FeatureCommand {

    private final WarpService warps;
    private final Predicate<Player> vanished;
    /** The teleport each waiting player asked for last; an older one is dropped. */
    private final Map<UUID, Object> waiting = new ConcurrentHashMap<>();
    private volatile CommandConfig list;
    private volatile boolean cancelOnMove = true;

    public WarpCommand(JavaPlugin plugin, WarpService warps, Predicate<Player> vanished) {
        super(plugin, "warp", "warp");
        this.warps = warps;
        this.vanished = vanished;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        // The subcommand word and its aliases are read once, like the command names.
        CommandConfig loaded = section(yaml, "list", style);
        boolean cancel = yaml.getBoolean("cancelar-ao-mover", true);
        Warp template = new Warp("", text(yaml, "modelo.Permission").trim(), text(yaml, "modelo.Chat"),
                text(yaml, "modelo.Title"), text(yaml, "modelo.Actionbar"), "", text(yaml, "modelo.Sound"),
                text(yaml, "modelo.Particula"), Math.clamp(yaml.getInt("modelo.Tempo", 0), 0, 3600));
        return () -> {
            this.list = loaded;
            this.cancelOnMove = cancel;
            this.warps.template(template);
        };
    }

    /** A key the file of an older version lacks has the value the plugin ships. */
    private static String text(YamlConfiguration yaml, String path) {
        return Objects.toString(yaml.getString(path), "");
    }

    @Override
    protected String description() {
        return "Teleport to a warp";
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            CommandSender sender = context.getSource().getSender();
            CommandConfig config = config();
            String key = CommandConfig.allowed(sender, config.usePermission()) ? "uso" : "sem-permissao";
            config.messages().send(sender, key, Placeholder.unparsed("comando", config.name()));
            return 0;
        });
        List<String> words = new ArrayList<>(this.list.aliases());
        words.addFirst(this.list.name());
        for (String word : words) {
            root.then(Commands.literal(word)
                    .requires(source -> this.list.enabled())
                    .executes(context -> showList(context.getSource().getSender())));
        }
        root.then(Commands.argument("name", StringArgumentType.word())
                .suggests((context, builder) -> suggest(available(context.getSource().getSender()), builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    return player == null ? 0 : go(player, StringArgumentType.getString(context, "name"));
                }));
    }

    private List<String> available(CommandSender sender) {
        return this.warps.names().stream()
                .filter(name -> this.warps.find(name)
                        .map(warp -> CommandConfig.allowed(sender, warp.permission())).orElse(false))
                .toList();
    }

    private int go(Player player, String name) {
        Optional<Warp> found = this.warps.find(name);
        TagResolver tag = Placeholder.unparsed("warp", WarpService.normalize(name));
        if (found.isEmpty()) {
            config().messages().send(player, "nao-encontrada", tag);
            return 0;
        }
        Warp warp = found.get();
        if (!CommandConfig.allowed(player, warp.permission())) {
            config().messages().send(player, "sem-permissao-warp", tag);
            return 0;
        }
        Optional<Location> target = WarpService.location(warp);
        if (target.isEmpty()) {
            config().messages().send(player, "mundo-indisponivel", tag);
            return 0;
        }

        Object request = new Object();
        this.waiting.put(player.getUniqueId(), request);
        Location start = player.getLocation();
        Consumer<Object> teleport = task -> {
            if (!this.waiting.remove(player.getUniqueId(), request)) {
                return;
            }
            if (warp.delay() > 0 && this.cancelOnMove && moved(start, player.getLocation())) {
                config().messages().send(player, "cancelado", tag);
                return;
            }
            player.teleportAsync(target.get()).thenAccept(done -> {
                if (done) {
                    player.getScheduler().run(this.plugin, arrival -> arrived(player, warp), () -> { });
                }
            });
        };
        Runnable left = () -> this.waiting.remove(player.getUniqueId(), request);
        if (warp.delay() > 0) {
            config().messages().send(player, "aguarde", tag,
                    Placeholder.unparsed("tempo", Integer.toString(warp.delay())));
            player.getScheduler().runDelayed(this.plugin, teleport::accept, left, warp.delay() * 20L);
        } else {
            player.getScheduler().run(this.plugin, teleport::accept, left);
        }
        return Command.SINGLE_SUCCESS;
    }

    private static boolean moved(Location from, Location to) {
        return !from.getWorld().equals(to.getWorld()) || from.distanceSquared(to) > 0.25;
    }

    /** The messages, sound and particles of the warp. An empty or "NONE" field does nothing. */
    private void arrived(Player player, Warp warp) {
        line(player, warp, warp.chat()).ifPresent(player::sendMessage);
        line(player, warp, warp.title()).ifPresent(text -> player.showTitle(Title.title(text, Component.empty())));
        line(player, warp, warp.actionbar()).ifPresent(player::sendActionBar);
        sound(player, warp);
        particles(player, warp);
    }

    private static boolean none(String value) {
        return value.isBlank() || value.equalsIgnoreCase("NONE");
    }

    /** Accepts {@code §} and {@code &} colors, and placeholders like any other message. */
    private Optional<Component> line(Player player, Warp warp, String text) {
        if (none(text)) {
            return Optional.empty();
        }
        return Optional.of(config().messages().render(player, LegacyFormat.toMiniMessage(text.replace('§', '&')),
                Placeholder.unparsed("warp", warp.name()), Placeholder.unparsed("jogador", player.getName())));
    }

    /** Takes "ENTITY_ENDERMAN_TELEPORT" as well as "minecraft:entity.enderman.teleport". */
    private void sound(Player player, Warp warp) {
        if (none(warp.sound())) {
            return;
        }
        String wanted = warp.sound().trim().toLowerCase(Locale.ROOT);
        String sound = wanted.contains(".") || wanted.contains(":") ? wanted : Registry.SOUNDS.stream()
                .map(Keyed::getKey)
                .filter(key -> key.getKey().replace('.', '_').equals(wanted))
                .findFirst()
                .map(NamespacedKey::toString)
                .orElse(null);
        if (sound == null) {
            this.plugin.getSLF4JLogger().warn("Warp {}: unknown sound '{}'.", warp.name(), warp.sound());
            return;
        }
        player.playSound(player.getLocation(), sound, 1f, 1f);
    }

    private void particles(Player player, Warp warp) {
        if (none(warp.particle())) {
            return;
        }
        Particle particle;
        try {
            particle = Particle.valueOf(warp.particle().trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException unknown) {
            particle = null;
        }
        // Some need extra data, such as a color, that the file cannot give.
        if (particle == null || particle.getDataType() != Void.class) {
            this.plugin.getSLF4JLogger().warn("Warp {}: particle '{}' cannot be used.", warp.name(), warp.particle());
            return;
        }
        Location center = player.getLocation().add(0, 1, 0);
        if (this.vanished.test(player)) {
            // Others must not see where a vanished player arrived.
            player.spawnParticle(particle, center, 40, 0.4, 0.8, 0.4, 0.01);
        } else {
            player.getWorld().spawnParticle(particle, center, 40, 0.4, 0.8, 0.4, 0.01);
        }
    }

    /** Also works from the console. */
    private int showList(CommandSender sender) {
        CommandConfig current = this.list;
        if (!CommandConfig.allowed(sender, current.usePermission())) {
            current.messages().send(sender, "sem-permissao");
            return 0;
        }
        List<String> names = available(sender);
        current.messages().send(sender, names.isEmpty() ? "vazia" : "lista",
                Placeholder.unparsed("warps", String.join(", ", names)));
        return Command.SINGLE_SUCCESS;
    }

    /** Words that /setwarp must refuse, because typing them runs the list instead. */
    boolean reserved(String name) {
        String word = WarpService.normalize(name);
        return word.equals(this.list.name()) || this.list.aliases().contains(word);
    }
}