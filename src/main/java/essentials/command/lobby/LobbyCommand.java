package essentials.command.lobby;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.lobby.LobbyChannel;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

/** {@code /lobby}: asks the Velocity side of this plugin to move the player. */
public final class LobbyCommand extends FeatureCommand implements PluginMessageListener {

    private volatile List<String> lobbies = List.of();

    public LobbyCommand(JavaPlugin plugin) {
        super(plugin, "lobby");
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        List<String> loaded = List.copyOf(yaml.getStringList("Lobbies"));
        return () -> this.lobbies = loaded;
    }

    @Override
    protected String description() {
        return "Go back to the lobby";
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            List<String> wanted = this.lobbies;
            // The proxy announces the channel only when the plugin is installed on it.
            if (wanted.isEmpty() || !player.getListeningPluginChannels().contains(LobbyChannel.ID)) {
                config().messages().send(player, "indisponivel");
                return 0;
            }
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            out.writeInt(wanted.size());
            wanted.forEach(out::writeUTF);
            player.sendPluginMessage(this.plugin, LobbyChannel.ID, out.toByteArray());
            config().messages().send(player, "conectando");
            return Command.SINGLE_SUCCESS;
        });
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!channel.equals(LobbyChannel.ID)) {
            return;
        }
        String answer = ByteStreams.newDataInput(message).readUTF();
        if (answer.equals(LobbyChannel.FULL) || answer.equals(LobbyChannel.ALREADY_THERE)) {
            config().messages().send(player, answer);
        }
    }
}
