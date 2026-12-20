package essentials.command.kit;

import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.kit.KitService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** Shared by the commands that manage kits; most of them also work from the console. */
abstract class KitAdminCommand extends FeatureCommand {

    protected final KitService kits;

    KitAdminCommand(JavaPlugin plugin, KitService kits, String section) {
        super(plugin, "kit", section);
        this.kits = kits;
    }

    /** @return the sender, or {@code null} when they lack the permission */
    protected final CommandSender allowedSender(CommandSourceStack source) {
        CommandSender sender = source.getSender();
        CommandConfig config = config();
        if (!CommandConfig.allowed(sender, config.usePermission())) {
            config.messages().send(sender, "sem-permissao");
            return null;
        }
        return sender;
    }
}
