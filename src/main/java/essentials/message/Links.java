package essentials.message;

import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.event.ClickEvent;

/** Links written in a text. */
public final class Links {

    private static final TextReplacementConfig LINKS = TextReplacementConfig.builder()
            .match(Pattern.compile("https?://[^\\s]+"))
            .replacement(link -> link.clickEvent(ClickEvent.openUrl(link.content())))
            .build();

    private Links() {
    }

    /** The text with every http(s) address in it opening when clicked. */
    public static Component clickable(Component text) {
        return text.replaceText(LINKS);
    }
}
