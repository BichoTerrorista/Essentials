package essentials.command.lobby;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

class ProxyLobbyTest {

    private ServerMock server;
    private final List<String> answers = new ArrayList<>();
    private ProxyLobby proxy;
    private Player player;

    @BeforeEach
    void setUp() {
        this.server = MockBukkit.mock();
        JavaPlugin plugin = MockBukkit.createMockPlugin();
        this.server.getMessenger().registerOutgoingPluginChannel(plugin, ProxyLobby.CHANNEL);
        this.proxy = new ProxyLobby(plugin, (who, message) -> this.answers.add(message));
        this.player = this.server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void proxySays(String current) {
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF("GetServer");
        out.writeUTF(current);
        this.proxy.onPluginMessageReceived(ProxyLobby.CHANNEL, this.player, out.toByteArray());
    }

    @Test
    void whoIsAlreadyInALobbyStays() {
        this.proxy.send(this.player, List.of("lobby", "lobby2"));
        proxySays("Lobby2");
        this.server.getScheduler().performTicks(400);
        assertEquals(List.of("conectando", "ja-no-lobby"), this.answers);
    }

    @Test
    void saysSoWhenNoLobbyAcceptsThePlayer() {
        this.proxy.send(this.player, List.of("lobby", "lobby2"));
        this.proxy.send(this.player, List.of("lobby", "lobby2"));
        proxySays("survival");
        this.server.getScheduler().performTicks(150);
        assertEquals(List.of("conectando"), this.answers);
        this.server.getScheduler().performTicks(100);
        assertEquals(List.of("conectando", "cheio"), this.answers);
    }
}
