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
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /setwarp <name>}. */
public final class SetWarpCommand extends FeatureCommand {

    private final WarpService warps;
    private final WarpCommand warpCommand;

    public SetWarpCommand(JavaPlugin plugin, WarpService warps, WarpCommand warpCommand) {
        super(plugin, "warp", "setwarp");
        this.warps = warps;
        this.warpCommand = warpCommand;
    }

    @Override
    protected String description() {
        return Language.of("Cria ou move uma warp", "Create or move a warp");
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
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    if (player == null) {
                        return 0;
                    }
                    String name = StringArgumentType.getString(context, Language.argument("name"));
                    if (!WarpService.validName(name) || this.warpCommand.reserved(name)) {
                        config().messages().send(player, "nome-invalido");
                        return 0;
                    }
                    if (!this.warps.set(name, player.getLocation())) {
                        config().messages().send(player, "erro",
                                Placeholder.unparsed("warp", WarpService.normalize(name)));
                        return 0;
                    }
                    config().messages().send(player, "definida",
                            Placeholder.unparsed("warp", WarpService.normalize(name)));
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
