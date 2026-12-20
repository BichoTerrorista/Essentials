package essentials.hook;

import essentials.message.PlaceholderResolver;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.entity.Player;

/** Only load this class when PlaceholderAPI is enabled. */
public final class PlaceholderApiHook implements PlaceholderResolver {

    @Override
    public String resolve(Player viewer, String placeholder) {
        return PlaceholderAPI.setPlaceholders(viewer, placeholder);
    }
}
