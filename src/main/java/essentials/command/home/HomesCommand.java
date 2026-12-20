package essentials.command.home;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.GeneralSettings;
import essentials.home.HomeService;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /homes}, and the owner of the home limits of "home.yml". */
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

    public HomesCommand(JavaPlugin plugin, HomeService homes, Supplier<GeneralSettings> settings) {
        super(plugin, "home", "homes");
        this.homes = homes;
        this.settings = settings;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        List<Limit> loaded = new ArrayList<>();
        for (Map<?, ?> entry : yaml.getMapList("limites")) {
            Object amount = entry.get("Quantidade");
            Object permission = entry.containsKey("Permissao") ? entry.get("Permissao") : entry.get("Permissão");
            if (amount instanceof Number number) {
                loaded.add(new Limit(number.intValue(), permission == null ? "" : permission.toString().trim()));
            } else {
                this.plugin.getSLF4JLogger().warn(
                        "comandos/home.yml: limit '{}' ignored, Quantidade must be a number.", entry.get("Nome"));
            }
        }
        List<String> blocked = yaml.getStringList("mundos-bloqueados").stream()
                .map(world -> world.trim().toLowerCase(Locale.ROOT))
                .toList();
        if (!blocked.isEmpty()) {
            this.plugin.getSLF4JLogger().warn(
                    "comandos/home.yml: move \"mundos-bloqueados\" to \"Home blacklist world\" in config.yml.");
        }
        String word = yaml.getString("ilimitado", "∞");
        String set = yaml.getString("sethome.comando", "sethome");
        return () -> {
            this.limits = List.copyOf(loaded);
            this.oldBlockedWorlds = blocked;
            this.unlimited = word;
            this.setCommand = set;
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

    void show(Player player) {
        List<String> names = this.homes.names(player.getUniqueId());
        config().messages().send(player, names.isEmpty() ? "vazia" : "lista", counts(player),
                Placeholder.unparsed("homes", String.join(", ", names)),
                Placeholder.unparsed("comando", this.setCommand));
    }

    @Override
    protected String description() {
        return "List your homes";
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            show(player);
            return Command.SINGLE_SUCCESS;
        });
    }
}
