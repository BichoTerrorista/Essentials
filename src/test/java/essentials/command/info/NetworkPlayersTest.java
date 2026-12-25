package essentials.command.info;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

class NetworkPlayersTest {

    private final List<NetworkPlayers.Network> answers = new ArrayList<>();
    private ServerMock server;
    private NetworkPlayers network;
    private Player player;

    @BeforeEach
    void setUp() {
        this.server = MockBukkit.mock();
        JavaPlugin plugin = MockBukkit.createMockPlugin();
        this.server.getMessenger().registerOutgoingPluginChannel(plugin, NetworkPlayers.CHANNEL);
        this.network = new NetworkPlayers(plugin);
        this.player = this.server.addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void proxySays(Object... words) {
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        for (Object word : words) {
            if (word instanceof Integer number) {
                out.writeInt(number);
            } else {
                out.writeUTF((String) word);
            }
        }
        this.network.onPluginMessageReceived(NetworkPlayers.CHANNEL, this.player, out.toByteArray());
    }

    @Test
    void answersEveryoneOnceWithAllTheServers() {
        this.network.ask(this.player, this.answers::add);
        this.network.ask(this.player, this.answers::add);
        proxySays("PlayerCount", "ALL", 99);
        proxySays("GetServers", "survival, lobby");
        proxySays("GetServer", "survival");
        proxySays("PlayerCount", "lobby", 3);
        assertEquals(List.of(), this.answers, "one server is still missing");
        proxySays("PlayerCount", "survival", 12);
        var expected = new NetworkPlayers.Network("survival", Map.of("lobby", 3, "survival", 12));
        assertEquals(List.of(expected, expected), this.answers);

        // Asked again right away: the same answer, without the proxy.
        this.network.ask(this.player, this.answers::add);
        assertEquals(List.of(expected, expected, expected), this.answers);
    }

    @Test
    void namesAreShownWithCapitalLetters() {
        assertEquals("Survival", OnlineCommand.displayName("survival"));
        assertEquals("Sky Block 2", OnlineCommand.displayName("sky-block_2"));
        assertEquals("RankUP", OnlineCommand.displayName("rankUP"));
    }

    @Test
    void whatIsMissingDoesNotHoldTheAnswer() throws InterruptedException {
        this.network.ask(this.player, this.answers::add);
        proxySays("GetServers", "survival, lobby");
        proxySays("PlayerCount", "lobby", 3);
        for (int i = 0; i < 60 && this.answers.isEmpty(); i++) {
            Thread.sleep(50);
            this.server.getScheduler().performOneTick();
        }
        assertEquals(List.of(new NetworkPlayers.Network("", Map.of("lobby", 3))), this.answers);
    }
}
