package essentials.command.info;

import com.google.common.io.ByteArrayDataInput;
import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

/**
 * Asks the proxy which servers it has and how many players are in each, through the channel that Velocity and
 * BungeeCord have on their own. The questions travel with a player, so there must be one online.
 */
final class NetworkPlayers implements PluginMessageListener {

    static final String CHANNEL = "BungeeCord";
    private static final String CURRENT_SERVER = "GetServer";
    private static final String SERVERS = "GetServers";
    private static final String COUNT = "PlayerCount";
    private static final long WAIT_MILLIS = 1000;
    /** An answer is used again for this long, so that repeating the command does not reach the proxy. */
    private static final long FRESH_NANOS = TimeUnit.SECONDS.toNanos(3);

    /**
     * @param current name of this server; empty when the proxy did not say
     * @param counts  players of each server; empty when the proxy did not answer
     */
    record Network(String current, Map<String, Integer> counts) {
    }

    /** The question being asked, with everyone who waits for its answer. */
    private static final class Question {

        private final List<Consumer<Network>> waiting = new ArrayList<>();
        private final Map<String, Integer> counts = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        private String current = "";
        private Set<String> servers;

        private boolean answered() {
            return !this.current.isEmpty() && this.servers != null && this.counts.keySet().containsAll(this.servers);
        }
    }

    private final JavaPlugin plugin;
    private Question question;
    private Network last;
    private long lastAt;

    NetworkPlayers(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    static boolean available(Player player) {
        return player.getListeningPluginChannels().contains(CHANNEL);
    }

    /** @param answer called once, on any thread, at most a second later */
    void ask(Player carrier, Consumer<Network> answer) {
        Network known;
        synchronized (this) {
            known = this.last != null && System.nanoTime() - this.lastAt < FRESH_NANOS ? this.last : null;
            if (known == null) {
                if (this.question != null) {
                    this.question.waiting.add(answer);
                    return;
                }
                Question asked = new Question();
                asked.waiting.add(answer);
                this.question = asked;
                this.plugin.getServer().getAsyncScheduler().runDelayed(this.plugin, task -> finish(asked),
                        WAIT_MILLIS, TimeUnit.MILLISECONDS);
            }
        }
        if (known != null) {
            answer.accept(known);
            return;
        }
        send(carrier, CURRENT_SERVER);
        send(carrier, SERVERS);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        Question asked;
        Set<String> toCount = Set.of();
        synchronized (this) {
            asked = this.question;
            if (asked == null) {
                return;
            }
            ByteArrayDataInput in = ByteStreams.newDataInput(message);
            switch (in.readUTF()) {
                case CURRENT_SERVER -> asked.current = in.readUTF();
                case SERVERS -> {
                    if (asked.servers == null) {
                        asked.servers = names(in.readUTF());
                        toCount = asked.servers;
                    }
                }
                case COUNT -> {
                    String server = in.readUTF();
                    if (asked.servers != null && asked.servers.contains(server)) {
                        asked.counts.put(server, in.readInt());
                    }
                }
                default -> {
                    return;
                }
            }
            if (!asked.answered()) {
                asked = null;
            }
        }
        toCount.forEach(server -> send(player, COUNT, server));
        if (asked != null) {
            finish(asked);
        }
    }

    private static Set<String> names(String list) {
        Set<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String name : list.split(",")) {
            if (!name.isBlank()) {
                names.add(name.trim());
            }
        }
        return names;
    }

    /** Answers with what is known by now; does nothing the second time. */
    private void finish(Question asked) {
        Network network;
        synchronized (this) {
            if (this.question != asked) {
                return;
            }
            this.question = null;
            network = new Network(asked.current, asked.counts);
            if (asked.answered()) {
                this.last = network;
                this.lastAt = System.nanoTime();
            }
        }
        asked.waiting.forEach(answer -> answer.accept(network));
    }

    private void send(Player player, String... words) {
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        for (String word : words) {
            out.writeUTF(word);
        }
        player.sendPluginMessage(this.plugin, CHANNEL, out.toByteArray());
    }
}
