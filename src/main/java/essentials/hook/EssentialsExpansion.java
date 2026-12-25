package essentials.hook;

import essentials.custom.CustomPlaceholders;
import java.util.function.Function;
import me.clip.placeholderapi.PlaceholderAPI;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;

/** Answers {@code %essentials_<name>%}. Only load this class when PlaceholderAPI is enabled. */
final class EssentialsExpansion extends PlaceholderExpansion {

    private final Plugin plugin;
    private final CustomPlaceholders custom;
    private final Function<OfflinePlayer, String> nick;

    EssentialsExpansion(Plugin plugin, CustomPlaceholders custom, Function<OfflinePlayer, String> nick) {
        this.plugin = plugin;
        this.custom = custom;
        this.nick = nick;
    }

    @Override
    public String getIdentifier() {
        return "essentials";
    }

    @Override
    public String getAuthor() {
        return String.join(", ", this.plugin.getPluginMeta().getAuthors());
    }

    @Override
    public String getVersion() {
        return this.plugin.getPluginMeta().getVersion();
    }

    /** Stays after "/papi reload". */
    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        // One of the server with the same name comes first: it may have been there before.
        String own = this.custom.resolve(params, text -> PlaceholderAPI.setPlaceholders(player, text));
        return own == null && params.equalsIgnoreCase("nick") ? this.nick.apply(player) : own;
    }
}
