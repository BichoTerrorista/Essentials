package essentials.command.tpa;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.tpa.TpaService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /tpaccept [player]} and {@code /tpdeny [player]}; without a name, the latest request. */
public final class TpAnswerCommand extends FeatureCommand {

    private final TpaService requests;
    private final boolean accept;

    private TpAnswerCommand(JavaPlugin plugin, TpaService requests, String section, boolean accept) {
        super(plugin, "tpa", section);
        this.requests = requests;
        this.accept = accept;
    }

    public static TpAnswerCommand accept(JavaPlugin plugin, TpaService requests) {
        return new TpAnswerCommand(plugin, requests, "tpaccept", true);
    }

    public static TpAnswerCommand deny(JavaPlugin plugin, TpaService requests) {
        return new TpAnswerCommand(plugin, requests, "tpdeny", false);
    }

    @Override
    protected String description() {
        return this.accept ? Language.of("Aceita um pedido de teleporte", "Accept a teleport request") : Language.of("Recusa um pedido de teleporte", "Deny a teleport request");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            return player == null ? 0 : answer(player, null);
        }).then(Commands.argument(Language.argument("jogador"), StringArgumentType.word())
                .suggests((context, builder) -> suggest(context.getSource().getSender() instanceof Player player
                        ? waiting(player).stream().map(Player::getName).toList() : List.of(), builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    return player == null ? 0
                            : answer(player, StringArgumentType.getString(context, Language.argument("jogador")));
                }));
    }

    private List<Player> waiting(Player target) {
        return this.requests.senders(target.getUniqueId()).stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .toList();
    }

    private int answer(Player target, String name) {
        List<Player> waiting = waiting(target);
        Player sender = name == null
                ? (waiting.isEmpty() ? null : waiting.getLast())
                : waiting.stream().filter(one -> one.getName().equalsIgnoreCase(name)).findFirst().orElse(null);
        UUID id = sender == null ? null : sender.getUniqueId();
        if (id == null || this.requests.take(target.getUniqueId(), id) == null) {
            config().messages().send(target, "sem-pedido");
            return 0;
        }

        TagResolver from = Placeholder.unparsed("jogador", sender.getName());
        TagResolver to = Placeholder.unparsed("jogador", target.getName());
        if (this.accept) {
            Location destination = target.getLocation();
            sender.getScheduler().run(this.plugin, task -> sender.teleportAsync(destination), () -> { });
            config().messages().send(target, "aceitou", from);
            config().messages().send(sender, "aceito", to);
        } else {
            config().messages().send(target, "negou", from);
            config().messages().send(sender, "negado", to);
        }
        return Command.SINGLE_SUCCESS;
    }
}
