package essentials.nick;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class NickColorTest {

    private static String legacy(String written) {
        return NickColor.of(written, "Steve").legacy();
    }

    @Test
    void everyWayOfWritingAColorWorks() {
        assertEquals("§eSteve", legacy("&e"));
        assertEquals("§eSteve", legacy("§e"));
        String orange = "§x§f§f§a§6§0§0Steve";
        for (String written : new String[] {"&#FFA600", "#ffa600", "<#FFA600>", "<color:#FFA600>",
                "<#FFA600></#FFA600>", "<#FFA600>steve</#FFA600>"}) {
            assertEquals(orange, legacy(written), written);
        }
        assertEquals("§eSteve", legacy("<yellow>"));
        assertEquals("§eSte§cve", legacy("&eSte&cve"));
        assertEquals("§cSteve", legacy("&e&c"));
    }

    @Test
    void aGradientGoesOverTheWholeName() {
        for (String written : new String[] {"<gradient:#FF0000:#0000FF>", "<gradient:#FF0000:#0000FF></gradient>",
                "<gradient:#FF0000:#0000FF>Steve</gradient>", "<#FF0000>Steve</#0000FF>"}) {
            String result = legacy(written);
            assertEquals("§x§f§f§0§0§0§0S", result.substring(0, 15), written);
            assertEquals("§x§0§0§0§0§f§fe", result.substring(result.length() - 15), written);
        }
        assertEquals("Steve", PlainTextComponentSerializer.plainText()
                .serialize(NickColor.of("<rainbow>", "Steve").component()));
    }

    @Test
    void onlyTheColorCanChange() {
        for (String written : new String[] {"", " ", "Admin", "&eAdmin", "&eSteve2", "Steve", "&l", "&k&e", "&r",
                "<bold>", "<click:run_command:'/op me'>", "<hover:show_text:'a'><red>", "<newline>", "<red>Ste\nve", "&e ".repeat(100),
                "<gradient:x:y>", "&#GGGGGG", "%player_name%", "<insert:a><red>", "<red><lang:block.minecraft.stone>"}) {
            assertNull(NickColor.of(written, "Steve"), written);
        }
    }
}
