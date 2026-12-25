package essentials.board;

import essentials.config.Language;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

/**
 * Header and footer of the player list, group prefixes and sorting, set by sistemas/tab.yml. A team for each
 * player on every viewer's scoreboard sorts the list and puts the prefix above the head.
 */
public final class TabService implements Listener {

    /** @param color of the name above the head; null = the one of the game */
    private record Look(int order, String prefix, String suffix, NamedTextColor color) {
    }

    private record Shown(Look look, String team) {
    }

    /** What one player currently sees, so that packets are only sent when something changed. */
    private static final class View {
        final Map<UUID, Shown> shown = new HashMap<>();
        /** The looks that {@link #shown} is already up to date with. */
        Map<UUID, Look> synced;
        Scoreboard board;
        String header;
        String footer;
        String listName;
    }

    /** The clock beats every 5 ticks, the shortest time between two redraws that the file allows. */
    private static final long PULSE = 5L;
    private static final NamedTextColor[] LEGACY = {
            NamedTextColor.BLACK, NamedTextColor.DARK_BLUE, NamedTextColor.DARK_GREEN, NamedTextColor.DARK_AQUA,
            NamedTextColor.DARK_RED, NamedTextColor.DARK_PURPLE, NamedTextColor.GOLD, NamedTextColor.GRAY,
            NamedTextColor.DARK_GRAY, NamedTextColor.BLUE, NamedTextColor.GREEN, NamedTextColor.AQUA,
            NamedTextColor.RED, NamedTextColor.LIGHT_PURPLE, NamedTextColor.YELLOW, NamedTextColor.WHITE};

    private final JavaPlugin plugin;
    private final PlayerBoards boards;
    private final BoardText text;
    private final GroupSource groupSource;
    private final Map<UUID, View> views = new ConcurrentHashMap<>();
    /** What everyone looked like in the last redraw; replaced only when something changed. */
    private Map<UUID, Look> looks = Map.of();
    private volatile TabSettings settings = TabSettings.off();
    /** Ticks since the last redraw. */
    private long elapsed;
    /** Someone joined: the next pulse redraws once, however many joined meanwhile. */
    private volatile boolean dirty;
    /** Whether the settings are in use: switched on, and the server has per-player scoreboards. */
    private boolean working;

    public TabService(JavaPlugin plugin, PlayerBoards boards, BoardText text, GroupSource groupSource) {
        this.plugin = plugin;
        this.boards = boards;
        this.text = text;
        this.groupSource = groupSource;
    }

    /** Whether this puts anything on the players' scoreboards. */
    public boolean active() {
        return this.working;
    }

    /** Starts the clock that redraws the list; it runs as long as the plugin does and does nothing while off. */
    public void start() {
        this.plugin.getServer().getGlobalRegionScheduler()
                .runAtFixedRate(this.plugin, scheduled -> pulse(), PULSE, PULSE);
    }

    private void pulse() {
        if (!this.working) {
            return;
        }
        this.elapsed += PULSE;
        if (this.dirty || this.elapsed >= this.settings.period()) {
            this.elapsed = 0;
            this.dirty = false;
            tick();
        }
    }

    /** Puts the new settings in use for everyone online. */
    public void apply(TabSettings next) {
        shutdown();
        this.settings = next;
        if (!next.enabled()) {
            return;
        }
        if (!PlayerBoards.supported()) {
            this.plugin.getSLF4JLogger().warn(Language.of("Este servidor não tem scoreboard por jogador: sistemas/tab.yml não é usado",
                    "This server has no per-player scoreboards: systems/tab.yml is not used"));
            return;
        }
        this.groupSource.refresh();
        this.working = true;
        tick();
    }

    /** Takes everything this put on the players away: teams, list names, header and footer. */
    public void shutdown() {
        this.working = false;
        this.elapsed = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            View view = this.views.get(player.getUniqueId());
            if (view == null) {
                continue;
            }
            view.shown.values().forEach(shown -> unregister(view, shown.team()));
            player.playerListName(null);
            player.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
        }
        this.views.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        // Redrawing at once for each of many joins costs as much as the players squared.
        this.dirty = true;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        // Whoever comes back looking the same still needs a new team on every scoreboard.
        this.looks = Map.of();
        this.views.remove(id);
        for (View other : this.views.values()) {
            Shown gone = other.shown.remove(id);
            if (gone != null) {
                unregister(other, gone.team());
            }
        }
    }

    private void tick() {
        TabSettings current = this.settings;
        boolean teams = current.names() || current.sort();
        Map<UUID, Look> looks = new HashMap<>();
        Map<UUID, Integer> indexes = new HashMap<>();
        if (teams) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                int index = groupOf(current, player);
                indexes.put(player.getUniqueId(), index);
                looks.put(player.getUniqueId(), look(current, player, index));
            }
        }
        // The same object while nothing changes, so that most redraws do not compare everyone with everyone.
        if (!looks.equals(this.looks)) {
            this.looks = looks;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            View view = this.views.computeIfAbsent(player.getUniqueId(), id -> new View());
            Scoreboard board = this.boards.of(player);
            if (view.board != board) {
                view.board = board;
                view.shown.clear();
                view.synced = null;
                view.listName = null;
            }
            if (teams && view.synced != this.looks) {
                syncTeams(current, view, this.looks);
                view.synced = this.looks;
            }
            refresh(current, player, view, indexes.get(player.getUniqueId()));
        }
    }

    private Look look(TabSettings current, Player player, int index) {
        TabSettings.Group group = current.groups().get(index);
        int order = current.sort() ? index : 0;
        if (!current.names()) {
            return new Look(order, "", "", null);
        }
        String prefix = this.text.fill(player, group.tagPrefix());
        TextColor color = lastColor(prefix);
        // Above the head only the 16 classic colors exist.
        return new Look(order, prefix, this.text.fill(player, group.tagSuffix()),
                color == null ? null : NamedTextColor.nearestTo(color));
    }

    /**
     * One team per player on each viewer's scoreboard: its name sorts the tab list (group first, then nick)
     * and its prefix and suffix show above the head. The tab list has its own name, set in refresh().
     */
    private void syncTeams(TabSettings current, View view, Map<UUID, Look> looks) {
        view.shown.entrySet().removeIf(entry -> {
            if (looks.containsKey(entry.getKey())) {
                return false;
            }
            unregister(view, entry.getValue().team());
            return true;
        });
        for (Map.Entry<UUID, Look> entry : looks.entrySet()) {
            Shown shown = view.shown.get(entry.getKey());
            Look look = entry.getValue();
            if (shown != null && shown.look().equals(look)) {
                continue;
            }
            Player target = Bukkit.getPlayer(entry.getKey());
            if (target == null) {
                continue;
            }
            if (shown != null) {
                unregister(view, shown.team());
            }
            String name = uniqueTeamName(view, look.order(), target.getName());
            Team team = view.board.registerNewTeam(name);
            team.addEntry(target.getName());
            if (current.names()) {
                team.prefix(this.text.parse(look.prefix()));
                team.suffix(this.text.parse(look.suffix()));
                if (look.color() != null) {
                    team.color(look.color());
                }
            }
            view.shown.put(entry.getKey(), new Shown(look, name));
        }
    }

    private static void unregister(View view, String team) {
        if (view.board == null) {
            return;
        }
        Team existing = view.board.getTeam(team);
        if (existing != null) {
            existing.unregister();
        }
    }

    /** Group number and nick (16 characters at most), so that the list stays sorted by group and then by nick. */
    private static String uniqueTeamName(View view, int order, String nick) {
        String base = String.format("%03d", order) + nick.toLowerCase(Locale.ROOT);
        if (base.length() > 16) {
            base = base.substring(0, 16);
        }
        String candidate = base;
        for (int n = 0; view.board.getTeam(candidate) != null && n < 100; n++) {
            String tail = "~" + n;
            candidate = base.substring(0, Math.min(base.length(), 16 - tail.length())) + tail;
        }
        return candidate;
    }

    /** Last color written in the prefix (&b, &#rrggbb), like the TAB plugin; null after &r or when there is none. */
    private static TextColor lastColor(String raw) {
        TextColor result = null;
        for (int i = 0; i < raw.length() - 1; i++) {
            if (raw.charAt(i) != '&') {
                continue;
            }
            char code = Character.toLowerCase(raw.charAt(i + 1));
            if (code == '#' && i + 8 <= raw.length() && raw.substring(i + 2, i + 8).matches("[0-9a-fA-F]{6}")) {
                result = TextColor.fromHexString("#" + raw.substring(i + 2, i + 8));
                i += 7;
            } else if (code == 'r') {
                result = null;
            } else {
                int index = "0123456789abcdef".indexOf(code);
                if (index >= 0) {
                    result = LEGACY[index];
                }
            }
        }
        return result;
    }

    /** Index of the group of the player's primary group in the permission plugin, or else of its group.&lt;name&gt; permission. */
    private int groupOf(TabSettings current, Player player) {
        List<TabSettings.Group> groups = current.groups();
        int fallback = groups.size() - 1;
        String primary = this.groupSource.primary(player);
        if (primary != null) {
            for (int i = 0; i < fallback; i++) {
                if (groups.get(i).key().equalsIgnoreCase(primary)) {
                    return i;
                }
            }
            return fallback;
        }
        // No permission plugin: the group.<name> permission, in the order of the file
        for (int i = 0; i < fallback; i++) {
            if (player.hasPermission("group." + groups.get(i).key().toLowerCase(Locale.ROOT))) {
                return i;
            }
        }
        return fallback;
    }

    /** @param known the group of the player when this tick already found it, or null */
    private void refresh(TabSettings current, Player player, View view, Integer known) {
        String head = this.text.fill(player, current.header());
        String foot = this.text.fill(player, current.footer());
        if (!head.equals(view.header) || !foot.equals(view.footer)) {
            view.header = head;
            view.footer = foot;
            player.sendPlayerListHeaderAndFooter(lines(head), lines(foot));
        }
        if (!current.names()) {
            return;
        }
        TabSettings.Group group = current.groups().get(known != null ? known : groupOf(current, player));
        String prefix = this.text.fill(player, group.tabPrefix());
        String raw = prefix + "\u0000" + this.text.fill(player, group.tabSuffix());
        if (raw.equals(view.listName)) {
            return;
        }
        view.listName = raw;
        String[] parts = raw.split("\u0000", -1);
        TextColor color = lastColor(prefix);
        player.playerListName(Component.empty()
                .append(this.text.parse(parts[0]))
                .append(Component.text(player.getName(), color != null ? color : NamedTextColor.WHITE))
                .append(this.text.parse(parts[1])));
    }

    private Component lines(String joined) {
        List<Component> lines = new ArrayList<>();
        for (String line : joined.split("\n", -1)) {
            lines.add(this.text.parse(line));
        }
        return Component.join(JoinConfiguration.newlines(), lines);
    }
}
