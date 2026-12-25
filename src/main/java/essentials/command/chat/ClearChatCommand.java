package essentials.command.chat;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /clearchat}. */
public final class ClearChatCommand extends FeatureCommand {

    private volatile int lines;

    public ClearChatCommand(JavaPlugin plugin) {
        super(plugin, "clearchat");
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        // The client keeps about 100 lines; far more than that only wastes packets.
        int loaded = Math.clamp(yaml.getInt("linhas"), 1, 500);
        return () -> this.lines = loaded;
    }

    @Override
    protected String description() {
        return Language.of("Limpa o chat de todos", "Clear the chat for everyone");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            CommandSender sender = context.getSource().getSender();
            CommandConfig config = config();
            if (!CommandConfig.allowed(sender, config.usePermission())) {
                config.messages().send(sender, "sem-permissao");
                return 0;
            }
            TagResolver who = Placeholder.unparsed("player", sender.getName());
            for (Player player : Bukkit.getOnlinePlayers()) {
                for (int i = 0; i < this.lines; i++) {
                    player.sendMessage(Component.empty());
                }
                config.messages().send(player, "limpo", who);
            }
            if (!(sender instanceof Player)) {
                config.messages().send(sender, "limpo", who);
            }
            return Command.SINGLE_SUCCESS;
        });
    }
}
