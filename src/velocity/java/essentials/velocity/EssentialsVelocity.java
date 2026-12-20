package essentials.velocity;

import com.google.common.io.ByteArrayDataInput;
import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.player.ServerPostConnectEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import essentials.lobby.LobbyChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The proxy half of /lobby: connects the player to the first lobby with room. */
public final class EssentialsVelocity {

    private static final MinecraftChannelIdentifier CHANNEL =
            MinecraftChannelIdentifier.create(LobbyChannel.NAMESPACE, LobbyChannel.NAME);

    private static final MinecraftChannelIdentifier REGISTER =
            MinecraftChannelIdentifier.create("minecraft", "register");

    private final ProxyServer proxy;

    @Inject
    public EssentialsVelocity(ProxyServer proxy) {
        this.proxy = proxy;
    }

    @Subscribe
    public void onStart(ProxyInitializeEvent event) {
        this.proxy.getChannelRegistrar().register(CHANNEL);
    }

    /**
     * The server only sends on channels that were registered for the player, so the proxy
     * registers ours every time someone arrives on a server.
     */
    @Subscribe
    public void onConnected(ServerPostConnectEvent event) {
        event.getPlayer().getCurrentServer().ifPresent(server -> server.sendPluginMessage(
                REGISTER, LobbyChannel.ID.getBytes(StandardCharsets.UTF_8)));
    }

    @Subscribe
    public void onMessage(PluginMessageEvent event) {
        if (!event.getIdentifier().equals(CHANNEL)) {
            return;
        }
        // Never forwarded, and only a backend server is obeyed: a modified client could send it too.
        event.setResult(PluginMessageEvent.ForwardResult.handled());
        if (!(event.getSource() instanceof ServerConnection origin)) {
            return;
        }
        ByteArrayDataInput in = ByteStreams.newDataInput(event.getData());
        int count = Math.min(in.readInt(), 100);
        List<String> lobbies = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            lobbies.add(in.readUTF());
        }

        String current = origin.getServerInfo().getName();
        if (lobbies.stream().anyMatch(current::equalsIgnoreCase)) {
            answer(origin, LobbyChannel.ALREADY_THERE);
            return;
        }
        connect(origin, lobbies, 0);
    }

    /** Tries the lobbies in order, skipping the ones that are off, full or refuse the player. */
    private void connect(ServerConnection origin, List<String> lobbies, int index) {
        if (index >= lobbies.size()) {
            answer(origin, LobbyChannel.FULL);
            return;
        }
        Optional<RegisteredServer> server = this.proxy.getServer(lobbies.get(index));
        if (server.isEmpty()) {
            connect(origin, lobbies, index + 1);
            return;
        }
        Player player = origin.getPlayer();
        server.get().ping().whenComplete((ping, offline) -> {
            boolean full = offline == null && ping.getPlayers()
                    .map(players -> players.getOnline() >= players.getMax())
                    .orElse(false);
            if (offline != null || full) {
                connect(origin, lobbies, index + 1);
                return;
            }
            player.createConnectionRequest(server.get()).connect().whenComplete((result, failed) -> {
                if (failed != null || !result.isSuccessful()) {
                    connect(origin, lobbies, index + 1);
                }
            });
        });
    }

    private static void answer(ServerConnection origin, String answer) {
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF(answer);
        origin.sendPluginMessage(CHANNEL, out.toByteArray());
    }
}
