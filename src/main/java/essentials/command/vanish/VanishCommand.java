package essentials.command.vanish;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.message.MessageStyle;
import essentials.message.Messages;
import essentials.vanish.VanishService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /vanish}. What being vanished prevents is in {@code VanishListener}. */
public final class VanishCommand extends FeatureCommand {

    private final VanishService vanish;
    private volatile boolean blockChat = true;

    public VanishCommand(JavaPlugin plugin, VanishService vanish) {
        super(plugin, "vanish");
        this.vanish = vanish;
    }

    public boolean blocksChat() {
        return this.blockChat;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        boolean chat = yaml.getBoolean("bloquear-chat");
        String use = yaml.getString("permissoes.usar", "").trim();
        String see = yaml.getString("permissoes.outros", "").trim();
        Messages messages = Messages.from(yaml, "mensagens", style);
        return () -> {
            this.blockChat = chat;
            this.vanish.configure(use, see, player -> player.sendActionBar(messages.component(player, "barra",
                    Placeholder.unparsed("outros", Integer.toString(Math.max(0, this.vanish.count() - 1))))));
        };
    }

    @Override
    protected String description() {
        return Language.of("Fica invisível para os outros jogadores", "Become invisible to other players");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            boolean on = !this.vanish.isVanished(player);
            this.vanish.set(player, on);
            config().messages().send(player, on ? "ativado" : "desativado");
            return Command.SINGLE_SUCCESS;
        });
    }
}
