package essentials.command.tpa;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.message.MessageStyle;
import essentials.tpa.TpaService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /tpa <player>}, also written {@code /tpa enviar <player>}: asks to teleport to someone. */
public final class TpaCommand extends FeatureCommand {

    private final TpaService requests;
    private final TpAnswerCommand accept;
    private final TpAnswerCommand deny;
    private final TpToggleCommand toggle;
    private volatile String sendWord = "enviar";
    private volatile long expiry = 60;

    public TpaCommand(JavaPlugin plugin, TpaService requests, TpAnswerCommand accept, TpAnswerCommand deny,
            TpToggleCommand toggle) {
        super(plugin, "tpa", "tpa");
        this.requests = requests;
        this.accept = accept;
        this.deny = deny;
        this.toggle = toggle;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        String word = yaml.getString("tpa.subcomando-enviar", "").trim().toLowerCase(Locale.ROOT);
        long seconds = Math.clamp(yaml.getLong("tpa.expira-segundos", 60), 5, 3600);
        return () -> {
            this.sendWord = word;
            this.expiry = seconds;
        };
    }

    @Override
    protected String description() {
        return Language.of("Pede para ir até um jogador", "Ask to teleport to a player");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player != null) {
                config().messages().send(player, "uso", Placeholder.unparsed("comando", config().name()));
            }
            return 0;
        });
        root.then(target());
        if (this.sendWord.matches("[a-z0-9_-]+")) {
            root.then(Commands.literal(this.sendWord).then(target()));
        }
    }

    private RequiredArgumentBuilder<CommandSourceStack, String> target() {
        return Commands.argument(Language.argument("jogador"), StringArgumentType.word())
                .suggests((context, builder) -> suggestPlayers(context, builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    return player == null ? 0 : ask(player, StringArgumentType.getString(context, Language.argument("jogador")));
                });
    }

    private int ask(Player sender, String name) {
        CommandConfig config = config();
        Player target = visiblePlayer(sender, name);
        if (target == null) {
            config.messages().send(sender, "jogador-offline", Placeholder.unparsed("jogador", name));
            return 0;
        }
        TagResolver to = Placeholder.unparsed("jogador", target.getName());
        if (target.equals(sender)) {
            config.messages().send(sender, "voce-mesmo");
            return 0;
        }
        if (this.toggle.blocks(target)) {
            config.messages().send(sender, "nao-recebe", to);
            return 0;
        }
        TpaService.Request request = this.requests.add(sender.getUniqueId(), target.getUniqueId());
        if (request == null) {
            config.messages().send(sender, "ja-enviado", to);
            return 0;
        }

        config.messages().send(sender, "enviado", to);
        config.messages().send(target, "pedido",
                Placeholder.unparsed("jogador", sender.getName()),
                Placeholder.component("aceitar", button(target, "botao-aceitar", this.accept, sender)),
                Placeholder.component("negar", button(target, "botao-negar", this.deny, sender)));

        // Runs on the sender; if they leave first, the quit listener removes the request.
        sender.getScheduler().runDelayed(this.plugin, task -> {
            if (this.requests.remove(request)) {
                config().messages().send(sender, "expirou", to);
            }
        }, () -> { }, this.expiry * 20);
        return Command.SINGLE_SUCCESS;
    }

    /** A word of the request that answers it when clicked. */
    private Component button(Player viewer, String key, TpAnswerCommand answer, Player sender) {
        Component text = config().messages().component(viewer, key);
        Component hint = config().messages().component(viewer, key + "-dica");
        return text.clickEvent(ClickEvent.runCommand("/" + answer.config().name() + " " + sender.getName()))
                .hoverEvent(hint.equals(Component.empty()) ? null : hint);
    }
}
