package essentials.command.lobby;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.Messenger;

/** {@code /lobby}: asks the proxy to move the player to the first lobby that lets them in. */
public final class LobbyCommand extends FeatureCommand {

    private final ProxyLobby proxy;
    private volatile List<String> lobbies = List.of();

    public LobbyCommand(JavaPlugin plugin) {
        super(plugin, "lobby");
        this.proxy = new ProxyLobby(plugin, (player, message) -> config().messages().send(player, message));
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        // A single name may also be written without the list.
        String single = yaml.isString("lobbies") ? yaml.getString("lobbies", "") : "";
        List<String> names = single.isBlank() ? yaml.getStringList("lobbies") : List.of(single);
        List<String> loaded = names.stream().map(String::trim).filter(name -> !name.isEmpty()).toList();
        return () -> this.lobbies = loaded;
    }

    @Override
    protected String description() {
        return Language.of("Volta para o lobby", "Go back to the lobby");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            List<String> wanted = this.lobbies;
            if (wanted.isEmpty()) {
                this.plugin.getSLF4JLogger().warn(Language.of("comandos/lobby.yml: \"lobbies\" não tem nenhum servidor.",
                    "commands/lobby.yml: \"lobbies\" has no server."));
                config().messages().send(player, "indisponivel");
                return 0;
            }
            if (!ProxyLobby.available(player)) {
                this.plugin.getSLF4JLogger().warn(Language.of(
                        "/lobby: {} não entrou por um proxy que aceite isso. "
                                + "No velocity.toml, use \"bungee-plugin-message-channel = true\" e reinicie o proxy.",
                        "/lobby: {} did not come through a proxy that accepts it. "
                                + "In velocity.toml, use \"bungee-plugin-message-channel = true\" and restart the proxy."),
                        player.getName());
                config().messages().send(player, "indisponivel");
                return 0;
            }
            this.proxy.send(player, wanted);
            return Command.SINGLE_SUCCESS;
        });
    }

    /** Opens the channel to the proxy. */
    public void openChannel() {
        Messenger messenger = this.plugin.getServer().getMessenger();
        messenger.registerOutgoingPluginChannel(this.plugin, ProxyLobby.CHANNEL);
        messenger.registerIncomingPluginChannel(this.plugin, ProxyLobby.CHANNEL, this.proxy);
    }
}
