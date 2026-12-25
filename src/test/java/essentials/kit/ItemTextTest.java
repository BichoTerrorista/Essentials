package essentials.kit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ItemTextTest {

    /** Written the way kit files have it: wrapped lines inside single quotes. */
    private static final String FILE = """
            Items:
            - '{DataVersion:4671,components:{"minecraft:custom_name":{extra:[{bold:1b,color:"green",text:"Pá
              de Proteção",underlined:0b}],text:""},"minecraft:enchantments":{"minecraft:unbreaking":1},"minecraft:lore":["",{extra:[{text:"1.
              "},{text:"/sethome <nome>"}],text:""},""],"minecraft:tooltip_display":{hidden_components:["minecraft:enchantments"]}},count:1,id:"minecraft:golden_shovel"}'
            """;

    @Test
    void readsAnItemWrittenAsText() throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(FILE);
        String line = yaml.getStringList("Items").getFirst();
        Map<?, ?> item = read(ItemText.toBytes(line, 1));

        assertEquals(4671, item.get("DataVersion"));
        assertEquals("minecraft:golden_shovel", item.get("id"));
        assertEquals(1, item.get("count"));
        Map<?, ?> components = (Map<?, ?>) item.get("components");
        assertEquals(Map.of("text", "", "extra", List.of(Map.of(
                        "bold", (byte) 1, "color", "green", "text", "Pá de Proteção", "underlined", (byte) 0))),
                components.get("minecraft:custom_name"));
        // The blank lines go inside compounds, since the list also has formatted lines.
        assertEquals(List.of(Map.of("", ""),
                        Map.of("text", "", "extra", List.of(
                                Map.of("text", "1. "), Map.of("text", "/sethome <nome>"))),
                        Map.of("", "")),
                components.get("minecraft:lore"));
        assertEquals(Map.of("hidden_components", List.of("minecraft:enchantments")),
                components.get("minecraft:tooltip_display"));
    }

    @Test
    void readsEveryKindOfValue() throws Exception {
        Map<?, ?> item = read(ItemText.toBytes("""
                { a : 1s, b: -2L, c: 1.5f, d: 2.5, e: true, f: plain_text, g: 'it''s'
                """.replace("''", "\\'") + ", h: \"q\\\"\\\\\\u00e1\", i: [I; 1, -2], j: [], k: [B;1b], l: [L;3L]}", 4790));
        assertEquals((short) 1, item.get("a"));
        assertEquals(-2L, item.get("b"));
        assertEquals(1.5f, item.get("c"));
        assertEquals(2.5, item.get("d"));
        assertEquals((byte) 1, item.get("e"));
        assertEquals("plain_text", item.get("f"));
        assertEquals("it's", item.get("g"));
        assertEquals("q\"\\á", item.get("h"));
        assertEquals(List.of(1, -2), item.get("i"));
        assertEquals(List.of(), item.get("j"));
        assertEquals(List.of((byte) 1), item.get("k"));
        assertEquals(List.of(3L), item.get("l"));
    }

    @Test
    void itemsWithoutAVersionAreTakenAsCurrentUnlessInTheOldForm() throws Exception {
        assertEquals(4790, read(ItemText.toBytes("{id:\"minecraft:stick\",count:1}", 4790)).get("DataVersion"));
        assertEquals(3700, read(ItemText.toBytes("{id:\"minecraft:stick\",Count:1b}", 4790)).get("DataVersion"));
    }

    @Test
    void malformedTextIsRefused() {
        for (String text : List.of("{", "{a}", "{a:}", "{a:1", "{a:\"x}", "{a:1}b", "{a:[1,}", "{a:[I;x]}",
                "{a:300b}", "{a:[Z;1]}", "{a:" + "[".repeat(5000))) {
            assertThrows(IllegalArgumentException.class, () -> ItemText.toBytes(text, 1), text);
        }
    }

    private static Map<?, ?> read(byte[] bytes) throws IOException {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new ByteArrayInputStream(bytes)))) {
            assertEquals(10, in.readByte());
            assertEquals("", in.readUTF());
            Map<?, ?> item = (Map<?, ?>) value(in, 10);
            assertEquals(-1, in.read());
            return item;
        }
    }

    private static Object value(DataInputStream in, int type) throws IOException {
        return switch (type) {
            case 1 -> (Object) in.readByte();
            case 2 -> in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> in.readFloat();
            case 6 -> in.readDouble();
            case 7 -> list(in, 1);
            case 8 -> in.readUTF();
            case 9 -> list(in, in.readByte());
            case 10 -> {
                Map<String, Object> values = new LinkedHashMap<>();
                for (int own = in.readByte(); own != 0; own = in.readByte()) {
                    String key = in.readUTF();
                    values.put(key, value(in, own));
                }
                yield values;
            }
            case 11 -> list(in, 3);
            case 12 -> list(in, 4);
            default -> throw new IOException("Unknown type " + type);
        };
    }

    private static List<Object> list(DataInputStream in, int type) throws IOException {
        List<Object> values = new ArrayList<>();
        for (int left = in.readInt(); left > 0; left--) {
            values.add(value(in, type));
        }
        return values;
    }
}
