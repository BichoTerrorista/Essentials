package essentials.command.warp;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.warp.WarpService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /delwarp <name>}. Also works from the console. */
public final class DelWarpCommand extends FeatureCommand {

    private final WarpService warps;

    public DelWarpCommand(JavaPlugin plugin, WarpService warps) {
        super(plugin, "warp", "delwarp");
        this.warps = warps;
    }

    @Override
    protected String description() {
        return Language.of("Apaga uma warp", "Delete a warp");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            CommandSender sender = context.getSource().getSender();
            CommandConfig config = config();
            String key = CommandConfig.allowed(sender, config.usePermission()) ? "uso" : "sem-permissao";
            config.messages().send(sender, key, Placeholder.unparsed("comando", config.name()));
            return 0;
        }).then(Commands.argument(Language.argument("name"), StringArgumentType.word())
                .suggests((context, builder) -> suggest(this.warps.names(), builder))
                .executes(context -> {
                    CommandSender sender = context.getSource().getSender();
                    CommandConfig config = config();
                    if (!CommandConfig.allowed(sender, config.usePermission())) {
                        config.messages().send(sender, "sem-permissao");
                        return 0;
                    }
                    String name = StringArgumentType.getString(context, Language.argument("name"));
                    boolean removed = this.warps.remove(name);
                    config.messages().send(sender, removed ? "removida" : "nao-encontrada",
                            Placeholder.unparsed("warp", WarpService.normalize(name)));
                    return removed ? Command.SINGLE_SUCCESS : 0;
                }));
    }
}
