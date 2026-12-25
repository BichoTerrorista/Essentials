package essentials.board;

import essentials.message.LegacyFormat;
import essentials.message.PlaceholderNames;
import essentials.message.PlaceholderResolver;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Fills in and formats the texts of the tab list and the scoreboard. */
public final class BoardText {

    private final PlaceholderResolver placeholders;

    public BoardText(PlaceholderResolver placeholders) {
        this.placeholders = placeholders;
    }

    /** {player}, {online}, {ping}, {world} and the %placeholders% of PlaceholderAPI, for this player. */
    public String fill(Player player, String text) {
        // Runs for every line of every player: most texts have nothing to fill in.
        if (text.indexOf('{') < 0 && text.indexOf('%') < 0) {
            return text;
        }
        String out = PlaceholderNames.replace(text, "jogador", player.getName())
                .replace("{online}", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("{ping}", String.valueOf(player.getPing()));
        out = PlaceholderNames.replace(out, "mundo", player.getWorld().getName());
        if (out.indexOf('%') >= 0) {
            try {
                out = LegacyFormat.ampersands(this.placeholders.resolve(player, out));
            } catch (RuntimeException broken) {
                // A placeholder that fails leaves its text as written, and the next line still works.
                return out;
            }
        }
        return out;
    }

    /** A filled-in line as text, with the formats of the configuration files. */
    public Component parse(String filled) {
        return MiniMessage.miniMessage().deserialize(LegacyFormat.toMiniMessage(LegacyFormat.gradients(filled)));
    }
}
