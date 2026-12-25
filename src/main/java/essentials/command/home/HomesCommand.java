package essentials.command.home;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.GeneralSettings;
import essentials.config.Language;
import essentials.home.HomeService;
import essentials.message.Messages;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /homes [page]}, and the owner of the home limits of "home.yml". */
public final class HomesCommand extends FeatureCommand {

    /** One entry of "limites"; a negative amount means no limit. */
    private record Limit(int amount, String permission) {
    }

    private final HomeService homes;
    private volatile List<Limit> limits = List.of();
    private final Supplier<GeneralSettings> settings;
    /** The list older versions kept in "home.yml"; still obeyed so nothing opens up on update. */
    private volatile List<String> oldBlockedWorlds = List.of();
    private volatile String unlimited = "";
    private volatile String setCommand = "sethome";
    private volatile String homeCommand = "home";
    private volatile int pageSize = 20;

    public HomesCommand(JavaPlugin plugin, HomeService homes, Supplier<GeneralSettings> settings) {
        super(plugin, "home", "homes");
        this.homes = homes;
        this.settings = settings;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        List<Limit> loaded = new ArrayList<>();
        for (Map<?, ?> entry : yaml.getMapList("limites")) {
            Object amount = entry.get("quantidade");
            Object permission = entry.containsKey("permissao") ? entry.get("permissao") : entry.get("Permissão");
            if (amount instanceof Number number) {
                loaded.add(new Limit(number.intValue(), permission == null ? "" : permission.toString().trim()));
            } else {
                this.plugin.getSLF4JLogger().warn(
                        Language.of("comandos/home.yml: limite '{}' ignorado, quantidade precisa ser um número.",
                    "commands/home.yml: limit '{}' ignored, amount must be a number."), entry.get("nome"));
            }
        }
        List<String> blocked = yaml.getStringList("mundos-bloqueados").stream()
                .map(world -> world.trim().toLowerCase(Locale.ROOT))
                .toList();
        if (!blocked.isEmpty()) {
            this.plugin.getSLF4JLogger().warn(
                    Language.of(
                    "comandos/home.yml: passe \"mundos-bloqueados\" para \"home-mundos-proibidos\" no config.yml.",
                    "commands/home.yml: move \"mundos-bloqueados\" to \"home-blocked-worlds\" in config.yml."));
        }
        String word = yaml.getString("ilimitado", "∞");
        String set = yaml.getString("sethome.comando", "sethome");
        String home = yaml.getString("home.comando", "home");
        int size = Math.max(1, yaml.getInt("homes.por-pagina", 20));
        return () -> {
            this.limits = List.copyOf(loaded);
            this.oldBlockedWorlds = blocked;
            this.unlimited = word;
            this.setCommand = set;
            this.homeCommand = home;
            this.pageSize = size;
        };
    }

    /** Whether homes are forbidden there; the list takes "world_nether" or "minecraft:the_nether". */
    boolean blocked(World world) {
        return Stream.of(world.getName().toLowerCase(Locale.ROOT), world.getKey().toString(), world.getKey().getKey())
                .anyMatch(name -> this.settings.get().homeBlockedWorlds().contains(name)
                        || this.oldBlockedWorlds.contains(name));
    }

    /** The largest amount among the entries the player has; 0 when none. */
    int limit(Player player) {
        int best = 0;
        for (Limit limit : this.limits) {
            if (CommandConfig.allowed(player, limit.permission())) {
                if (limit.amount() < 0) {
                    return Integer.MAX_VALUE;
                }
                best = Math.max(best, limit.amount());
            }
        }
        return best;
    }

    /** {@code {quantidade}} and {@code {limite}} of the player. */
    TagResolver counts(Player player) {
        int limit = limit(player);
        return TagResolver.resolver(
                Placeholder.unparsed("quantidade", Integer.toString(this.homes.names(player.getUniqueId()).size())),
                Placeholder.unparsed("limite", limit == Integer.MAX_VALUE ? this.unlimited : Integer.toString(limit)));
    }

    /** @param wanted from 1; one that does not exist shows the closest */
    void show(Player player, int wanted) {
        List<String> names = this.homes.names(player.getUniqueId());
        Messages messages = config().messages();
        if (names.isEmpty()) {
            messages.send(player, "vazia", counts(player), Placeholder.unparsed("comando", this.setCommand));
            return;
        }
        // The other pages are opened with this command.
        int size = config().enabled() ? this.pageSize : names.size();
        int pages = (names.size() + size - 1) / size;
        int page = Math.clamp(wanted, 1, pages);
        int first = (page - 1) * size;
        List<String> shown = names.subList(first, Math.min(first + size, names.size()));
        messages.send(player, "lista-de-homes", counts(player),
                Placeholder.unparsed("jogador", player.getName()),
                Placeholder.unparsed("inicio", Integer.toString(first + 1)),
                Placeholder.unparsed("fim", Integer.toString(first + shown.size())),
                Placeholder.unparsed("pagina", Integer.toString(page)),
                Placeholder.unparsed("paginas", Integer.toString(pages)),
                Placeholder.component("homes", Component.join(
                        JoinConfiguration.separator(messages.component(player, "separador")),
                        shown.stream().map(name -> entry(player, name)).toList())),
                Placeholder.component("anterior", arrow(player, "anterior", page - 1, page > 1)),
                Placeholder.component("proxima", arrow(player, "proxima", page + 1, page < pages)));
    }

    private Component entry(Player player, String name) {
        Messages messages = config().messages();
        TagResolver home = Placeholder.unparsed("home", name);
        boolean open = this.homes.isPublic(player.getUniqueId(), name);
        Component details = messages.component(player, "informacoes", home, Placeholder.component("visibilidade",
                messages.component(player, open ? "visibilidade-publica" : "visibilidade-privada", home)));
        return messages.component(player, "item-da-lista", home)
                .hoverEvent(details.equals(Component.empty()) ? null : HoverEvent.showText(details))
                .clickEvent(ClickEvent.runCommand("/" + this.homeCommand + " " + name));
    }

    private Component arrow(Player player, String message, int page, boolean exists) {
        return exists ? config().messages().component(player, message)
                .clickEvent(ClickEvent.runCommand("/" + config().name() + " " + page)) : Component.empty();
    }

    @Override
    protected String description() {
        return Language.of("Mostra as suas homes", "List your homes");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            show(player, 1);
            return Command.SINGLE_SUCCESS;
        }).then(Commands.argument(Language.argument("pagina"), IntegerArgumentType.integer(1)).executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            show(player, IntegerArgumentType.getInteger(context, Language.argument("pagina")));
            return Command.SINGLE_SUCCESS;
        }));
    }
}
