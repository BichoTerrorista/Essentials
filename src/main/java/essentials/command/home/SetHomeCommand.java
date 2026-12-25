package essentials.command.home;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.home.HomeService;
import essentials.location.StoredLocation;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /sethome [name]}. Moving an existing home does not count against the limit. */
public final class SetHomeCommand extends FeatureCommand {

    private final HomeService homes;
    private final HomesCommand list;
    private volatile String defaultName = "home";

    public SetHomeCommand(JavaPlugin plugin, HomeService homes, HomesCommand list) {
        super(plugin, "home", "sethome");
        this.homes = homes;
        this.list = list;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        String name = yaml.getString("sethome.nome-padrao", "home").trim();
        String valid = HomeService.validName(name) ? name : "home";
        return () -> this.defaultName = valid;
    }

    @Override
    protected String description() {
        return Language.of("Marca uma home onde você está", "Set a home where you are");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            return player == null ? 0 : set(player, this.defaultName);
        }).then(Commands.argument(Language.argument("nome"), StringArgumentType.word())
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    return player == null ? 0 : set(player, StringArgumentType.getString(context, Language.argument("nome")));
                }));
    }

    private int set(Player player, String name) {
        if (!HomeService.validName(name)) {
            config().messages().send(player, "nome-invalido");
            return 0;
        }
        TagResolver tag = Placeholder.unparsed("home", HomeService.normalize(name));
        if (this.list.blocked(player.getWorld())) {
            config().messages().send(player, "mundo-bloqueado", tag);
            return 0;
        }
        boolean exists = this.homes.find(player.getUniqueId(), name) != null;
        if (!exists && this.homes.names(player.getUniqueId()).size() >= this.list.limit(player)) {
            config().messages().send(player, "limite", tag, this.list.counts(player));
            return 0;
        }
        this.homes.set(player.getUniqueId(), name, StoredLocation.of(player.getLocation()));
        config().messages().send(player, exists ? "atualizada" : "definida", tag, this.list.counts(player));
        return Command.SINGLE_SUCCESS;
    }
}
