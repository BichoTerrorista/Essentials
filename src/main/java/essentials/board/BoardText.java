package essentials.board;

import essentials.message.LegacyFormat;
import essentials.message.PlaceholderResolver;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Fills in and formats the texts of the tab list and the scoreboard. */
public final class BoardText {

    /** Gradient as in the TAB plugin: {@code <#FFA600>text</#DBDBDB>} fades from the first color to the second. */
    private static final Pattern GRADIENT = Pattern.compile("<#([0-9a-fA-F]{6})>(.*?)</#([0-9a-fA-F]{6})>");

    private final PlaceholderResolver placeholders;

    public BoardText(PlaceholderResolver placeholders) {
        this.placeholders = placeholders;
    }

    /** {player}, {online}, {ping}, {world} and the %placeholders% of PlaceholderAPI, for this player. */
    public String fill(Player player, String text) {
        String out = text.replace("{player}", player.getName())
                .replace("{online}", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("{ping}", String.valueOf(player.getPing()))
                .replace("{world}", player.getWorld().getName());
        if (out.indexOf('%') >= 0) {
            try {
                out = this.placeholders.resolve(player, out);
            } catch (RuntimeException broken) {
                // A placeholder that fails leaves its text as written, and the next line still works.
                return out;
            }
        }
        return out;
    }

    /** A filled-in line as text, with the formats of the configuration files. */
    public Component parse(String filled) {
        String mini = GRADIENT.matcher(filled).replaceAll("<gradient:#$1:#$3>$2</gradient>");
        return MiniMessage.miniMessage().deserialize(LegacyFormat.toMiniMessage(mini));
    }
}
