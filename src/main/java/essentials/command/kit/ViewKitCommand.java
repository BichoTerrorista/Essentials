package essentials.command.kit;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.kit.Kit;
import essentials.kit.KitPreviewHolder;
import essentials.kit.KitService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Optional;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /verkit <name>}. */
public final class ViewKitCommand extends FeatureCommand {

    private final KitService kits;

    public ViewKitCommand(JavaPlugin plugin, KitService kits) {
        super(plugin, "kit", "verkit");
        this.kits = kits;
    }

    @Override
    protected String description() {
        return Language.of("Mostra o que tem em um kit", "See what a kit has");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player != null) {
                config().messages().send(player, "uso", Placeholder.unparsed("comando", config().name()));
            }
            return 0;
        }).then(Commands.argument(Language.argument("kit"), StringArgumentType.word())
                .suggests((context, builder) -> suggest(this.kits.names(), builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    if (player == null) {
                        return 0;
                    }
                    String name = StringArgumentType.getString(context, Language.argument("kit"));
                    Optional<Kit> kit = this.kits.find(name);
                    if (kit.isEmpty()) {
                        config().messages().send(player, "nao-encontrado", Placeholder.unparsed("nome", name));
                        return 0;
                    }
                    player.openInventory(new KitPreviewHolder(kit.get(), config().messages().component(
                            player, "titulo", Placeholder.component("kit", kit.get().displayName())))
                            .getInventory());
                    return Command.SINGLE_SUCCESS;
                }));
    }
}
