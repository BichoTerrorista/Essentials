package essentials.message;

import org.bukkit.entity.Player;

/** Resolves one external placeholder such as {@code %player_name%}. */
@FunctionalInterface
public interface PlaceholderResolver {

    /** Used when PlaceholderAPI is not installed: the text stays as written. */
    PlaceholderResolver NONE = (viewer, placeholder) -> placeholder;

    /**
     * @param viewer      who receives the message, or {@code null} for the console
     * @param placeholder the whole token, percent signs included
     */
    String resolve(Player viewer, String placeholder);
}
