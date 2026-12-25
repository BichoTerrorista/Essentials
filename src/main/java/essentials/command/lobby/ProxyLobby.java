package essentials.command.lobby;

import com.google.common.io.ByteArrayDataInput;
import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

/**
 * Moves players through the channel that Velocity and BungeeCord have on their own: nothing is installed on the
 * proxy. It does not say whether a lobby is full, so the next one is tried while the player is still here.
 */
final class ProxyLobby implements PluginMessageListener {

    static final String CHANNEL = "BungeeCord";
    private static final String CURRENT_SERVER = "GetServer";
    /** The time Velocity waits for a server that does not answer. */
    private static final long WAIT_TICKS = 5 * 20L;

    private final JavaPlugin plugin;
    private final BiConsumer<Player, String> answer;
    /** The lobbies wanted by whoever is waiting for the proxy to say where they are. */
    private final Map<UUID, List<String>> asking = new ConcurrentHashMap<>();
    /** Who is being moved: typing the command again does not start over. */
    private final Map<UUID, Boolean> moving = new ConcurrentHashMap<>();

    /** @param answer sends one of the messages of lobby.yml */
    ProxyLobby(JavaPlugin plugin, BiConsumer<Player, String> answer) {
        this.plugin = plugin;
        this.answer = answer;
    }

    static boolean available(Player player) {
        return player.getListeningPluginChannels().contains(CHANNEL);
    }

    void send(Player player, List<String> lobbies) {
        UUID id = player.getUniqueId();
        if (this.moving.putIfAbsent(id, true) != null) {
            return;
        }
        this.asking.put(id, lobbies);
        send(player, CURRENT_SERVER);
        this.answer.accept(player, "conectando");
        later(player, () -> {
            // The proxy did not say where the player is: try anyway.
            if (this.asking.remove(id) != null) {
                connect(player, lobbies, 0);
            }
        });
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (this.asking.isEmpty()) {
            return;
        }
        ByteArrayDataInput in = ByteStreams.newDataInput(message);
        if (!in.readUTF().equals(CURRENT_SERVER)) {
            return;
        }
        List<String> lobbies = this.asking.remove(player.getUniqueId());
        if (lobbies == null) {
            return;
        }
        if (lobbies.stream().anyMatch(in.readUTF()::equalsIgnoreCase)) {
            this.moving.remove(player.getUniqueId());
            this.answer.accept(player, "ja-no-lobby");
            return;
        }
        connect(player, lobbies, 0);
    }

    private void connect(Player player, List<String> lobbies, int index) {
        if (index >= lobbies.size()) {
            this.moving.remove(player.getUniqueId());
            this.answer.accept(player, "cheio");
            return;
        }
        send(player, "Connect", lobbies.get(index));
        later(player, () -> connect(player, lobbies, index + 1));
    }

    /** Does nothing when the player left, which is what happens when the lobby lets them in. */
    private void later(Player player, Runnable action) {
        Runnable left = () -> {
            this.asking.remove(player.getUniqueId());
            this.moving.remove(player.getUniqueId());
        };
        if (player.getScheduler().runDelayed(this.plugin, task -> action.run(), left, WAIT_TICKS) == null) {
            left.run();
        }
    }

    private void send(Player player, String... words) {
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        for (String word : words) {
            out.writeUTF(word);
        }
        player.sendPluginMessage(this.plugin, CHANNEL, out.toByteArray());
    }
}
