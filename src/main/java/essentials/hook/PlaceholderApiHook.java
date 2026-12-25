package essentials.hook;

import essentials.config.Language;
import essentials.custom.CustomPlaceholders;
import essentials.message.PlaceholderResolver;
import java.util.function.Function;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/** Only load this class when PlaceholderAPI is enabled. */
public final class PlaceholderApiHook implements PlaceholderResolver {

    @Override
    public String resolve(Player viewer, String placeholder) {
        return PlaceholderAPI.setPlaceholders(viewer, placeholder);
    }

    /**
     * Offers the placeholders of this plugin to all the others.
     *
     * @param nick value of %essentials_nick%
     * @return the action that withdraws them
     */
    public Runnable offer(Plugin plugin, CustomPlaceholders custom, Function<OfflinePlayer, String> nick) {
        EssentialsExpansion expansion = new EssentialsExpansion(plugin, custom, nick);
        if (!expansion.register()) {
            plugin.getSLF4JLogger().warn(Language.of("O PlaceholderAPI recusou os placeholders %essentials_...%.",
                    "PlaceholderAPI refused the %essentials_...% placeholders."));
            return () -> { };
        }
        return expansion::unregister;
    }
}
