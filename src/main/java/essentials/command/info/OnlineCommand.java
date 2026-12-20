package essentials.command.info;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.vanish.VanishService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /online}. */
public final class OnlineCommand extends FeatureCommand {

    private final VanishService vanish;

    public OnlineCommand(JavaPlugin plugin, VanishService vanish) {
        super(plugin, "online");
        this.vanish = vanish;
    }

    @Override
    protected String description() {
        return "Show how many players are online";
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
            int visible = Math.max(0, Bukkit.getOnlinePlayers().size() - this.vanish.count());
            config.messages().send(sender, "online",
                    Placeholder.unparsed("quantidade", Integer.toString(visible)));
            return Command.SINGLE_SUCCESS;
        });
    }
}
