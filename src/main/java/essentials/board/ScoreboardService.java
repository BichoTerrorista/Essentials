package essentials.board;

import essentials.config.Language;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

/** The sidebar scoreboard, which is the one of the world the player is in (sistemas/scoreboard.yml). */
public final class ScoreboardService implements Listener {

    private static final String OBJECTIVE = "essentials";
    /** The clock beats every 5 ticks, the shortest time between two redraws that the file allows. */
    private static final long PULSE = 5L;

    /** What one player currently sees, so that packets are only sent when something changed. */
    private static final class View {
        Scoreboard board;
        Objective objective;
        String title;
        List<String> lines = List.of();
    }

    private final JavaPlugin plugin;
    private final PlayerBoards boards;
    private final BoardText text;
    private final Map<UUID, View> views = new ConcurrentHashMap<>();
    private volatile ScoreboardSettings settings = ScoreboardSettings.off();
    /** Ticks since the last redraw. */
    private long elapsed;
    /** Whether the settings are in use: switched on, and the server has per-player scoreboards. */
    private boolean working;

    public ScoreboardService(JavaPlugin plugin, PlayerBoards boards, BoardText text) {
        this.plugin = plugin;
        this.boards = boards;
        this.text = text;
    }

    /** Whether this puts anything on the players' scoreboards. */
    public boolean active() {
        return this.working;
    }

    /** Starts the clock that redraws the sidebar; it runs as long as the plugin does and does nothing while off. */
    public void start() {
        this.plugin.getServer().getGlobalRegionScheduler()
                .runAtFixedRate(this.plugin, scheduled -> pulse(), PULSE, PULSE);
    }

    private void pulse() {
        if (!this.working) {
            return;
        }
        this.elapsed += PULSE;
        if (this.elapsed >= this.settings.period()) {
            this.elapsed = 0;
            tick();
        }
    }

    /** Puts the new settings in use for everyone online. */
    public void apply(ScoreboardSettings next) {
        shutdown();
        this.settings = next;
        if (!next.enabled()) {
            return;
        }
        if (!PlayerBoards.supported()) {
            this.plugin.getSLF4JLogger().warn(Language.of("Este servidor não tem scoreboard por jogador: sistemas/scoreboard.yml não é usado",
                    "This server has no per-player scoreboards: systems/scoreboard.yml is not used"));
            return;
        }
        this.working = true;
        tick();
    }

    /** Takes the sidebar away from everyone. */
    public void shutdown() {
        this.working = false;
        this.elapsed = 0;
        for (View view : this.views.values()) {
            clear(view);
        }
        this.views.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (this.working) {
            refresh(event.getPlayer());
        }
    }

    /** At once, so that the scoreboard of the new world shows when the player arrives. */
    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        if (this.working) {
            refresh(event.getPlayer());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.views.remove(event.getPlayer().getUniqueId());
    }

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player);
        }
    }

    private void refresh(Player player) {
        ScoreboardSettings current = this.settings;
        View view = this.views.computeIfAbsent(player.getUniqueId(), id -> new View());
        ScoreboardSettings.Layout layout = current.layout(player.getWorld().getName()).orElse(null);
        if (layout == null) {
            clear(view);
            return;
        }
        Scoreboard board = this.boards.of(player);
        String title = this.text.fill(player, layout.title());
        if (view.board != board || view.objective == null || board.getObjective(OBJECTIVE) == null) {
            clear(view);
            view.board = board;
            view.title = title;
            view.objective = board.registerNewObjective(OBJECTIVE, Criteria.DUMMY, this.text.parse(view.title));
            view.objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            if (current.hideNumbers()) {
                view.objective.numberFormat(NumberFormat.blank());
            }
        }
        if (!title.equals(view.title)) {
            view.objective.displayName(this.text.parse(title));
            view.title = title;
        }

        List<String> lines = new ArrayList<>();
        for (String line : layout.lines()) {
            lines.add(this.text.fill(player, line));
        }
        List<String> old = view.lines;
        if (lines.equals(old)) {
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            if (lines.size() == old.size() && lines.get(i).equals(old.get(i))) {
                continue;
            }
            var score = view.objective.getScore(entry(i));
            score.setScore(lines.size() - i);
            score.customName(this.text.parse(lines.get(i).isEmpty() ? " " : lines.get(i)));
        }
        for (int i = lines.size(); i < old.size(); i++) {
            view.board.resetScores(entry(i));
        }
        view.lines = lines;
    }

    /** Removes the sidebar of one player, leaving the rest of the scoreboard (the tab list teams) as it is. */
    private static void clear(View view) {
        if (view.objective != null && view.board != null && view.board.getObjective(OBJECTIVE) != null) {
            view.objective.unregister();
        }
        view.objective = null;
        view.board = null;
        view.title = null;
        view.lines = List.of();
    }

    /** A holder name for each line that no player can have, so that the lines never clash with a nick. */
    private static String entry(int index) {
        return "\u00a7" + Integer.toHexString(index) + "\u00a7r";
    }
}
