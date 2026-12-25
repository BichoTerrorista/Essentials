package essentials.kit;

import essentials.config.Language;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.GZIPOutputStream;

/**
 * Items written in the game's text format, {@code {DataVersion:4671,components:{...},count:1,id:"..."}}.
 * Turned into the binary form of the same data, which the server reads and upgrades by itself.
 */
final class ItemText {

    private static final String DATA_VERSION = "DataVersion";
    /** 1.20.4, the last version that wrote items with "Count" and "tag". */
    private static final int LAST_TAG_VERSION = 3700;
    /** The game's own limit. */
    private static final int MAX_DEPTH = 512;

    private static final Pattern INTEGER = Pattern.compile("([+-]?\\d+)([bslBSL]?)");
    private static final Pattern DECIMAL = Pattern.compile(
            "([+-]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][+-]?\\d+)?)([fdFD]?)");

    private static final byte BYTE = 1;
    private static final byte SHORT = 2;
    private static final byte INT = 3;
    private static final byte LONG = 4;
    private static final byte FLOAT = 5;
    private static final byte DOUBLE = 6;
    private static final byte BYTE_ARRAY = 7;
    private static final byte STRING = 8;
    private static final byte LIST = 9;
    private static final byte COMPOUND = 10;
    private static final byte INT_ARRAY = 11;
    private static final byte LONG_ARRAY = 12;

    private final String text;
    private int position;

    private ItemText(String text) {
        this.text = text;
    }

    static boolean matches(String line) {
        return line.startsWith("{");
    }

    /**
     * @param currentVersion data version of the server, for items that do not tell theirs
     * @throws IllegalArgumentException when the text is malformed
     */
    static byte[] toBytes(String line, int currentVersion) throws IOException {
        ItemText reader = new ItemText(line);
        Map<String, Object> item = reader.compound(0);
        reader.skipSpaces();
        if (reader.position != line.length()) {
            throw reader.error(Language.of("texto sobrando depois do item", "unexpected text after the item"));
        }
        boolean old = item.containsKey("Count") || item.containsKey("tag");
        item.putIfAbsent(DATA_VERSION, old ? LAST_TAG_VERSION : currentVersion);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            out.writeByte(COMPOUND);
            out.writeUTF("");
            write(out, item);
        }
        return bytes.toByteArray();
    }

    private Object value(int depth) {
        if (depth > MAX_DEPTH) {
            throw error(Language.of("níveis demais", "too many levels"));
        }
        return switch (peek()) {
            case '{' -> compound(depth);
            case '[' -> list(depth);
            case '"', '\'' -> quoted();
            default -> scalar(word());
        };
    }

    private Map<String, Object> compound(int depth) {
        expect('{');
        Map<String, Object> values = new LinkedHashMap<>();
        while (peek() != '}') {
            char first = peek();
            String key = first == '"' || first == '\'' ? quoted() : word();
            expect(':');
            values.put(key, value(depth + 1));
            if (peek() != '}') {
                expect(',');
            }
        }
        expect('}');
        return values;
    }

    private Object list(int depth) {
        expect('[');
        char type = peek();
        if (this.text.startsWith(";", this.position + 1)) {
            this.position += 2;
            return array(type, elements(depth));
        }
        return elements(depth);
    }

    private List<Object> elements(int depth) {
        List<Object> values = new ArrayList<>();
        while (peek() != ']') {
            values.add(value(depth + 1));
            if (peek() != ']') {
                expect(',');
            }
        }
        expect(']');
        return values;
    }

    private Object array(char type, List<Object> values) {
        long[] numbers = new long[values.size()];
        for (int i = 0; i < numbers.length; i++) {
            if (!(values.get(i) instanceof Number number)) {
                throw error(Language.of("só números podem estar nesta lista", "only numbers are allowed in this list"));
            }
            numbers[i] = number.longValue();
        }
        switch (type) {
            case 'B' -> {
                byte[] bytes = new byte[numbers.length];
                for (int i = 0; i < bytes.length; i++) {
                    bytes[i] = (byte) numbers[i];
                }
                return bytes;
            }
            case 'I' -> {
                int[] ints = new int[numbers.length];
                for (int i = 0; i < ints.length; i++) {
                    ints[i] = (int) numbers[i];
                }
                return ints;
            }
            case 'L' -> {
                return numbers;
            }
            default -> throw error(Language.of("tipo de lista desconhecido ", "unknown list type ") + type);
        }
    }

    private String quoted() {
        char quote = peek();
        this.position++;
        StringBuilder result = new StringBuilder();
        while (true) {
            char c = next();
            if (c == quote) {
                return result.toString();
            }
            result.append(c == '\\' ? escaped() : c);
        }
    }

    private char escaped() {
        char c = next();
        return switch (c) {
            case '\\', '"', '\'' -> c;
            case 'n' -> '\n';
            case 't' -> '\t';
            case 'r' -> '\r';
            case 'b' -> '\b';
            case 'f' -> '\f';
            case 's' -> ' ';
            case 'x' -> hex(2);
            case 'u' -> hex(4);
            default -> throw error(Language.of("código desconhecido \\", "unknown escape \\") + c);
        };
    }

    private char hex(int digits) {
        int code = 0;
        for (int i = 0; i < digits; i++) {
            int digit = Character.digit(next(), 16);
            if (digit < 0) {
                throw error(Language.of("código de caractere inválido", "invalid character code"));
            }
            code = code * 16 + digit;
        }
        return (char) code;
    }

    private String word() {
        skipSpaces();
        int start = this.position;
        while (this.position < this.text.length() && isWordPart(this.text.charAt(this.position))) {
            this.position++;
        }
        if (start == this.position) {
            throw error(Language.of("faltou um valor", "value expected"));
        }
        return this.text.substring(start, this.position);
    }

    private static boolean isWordPart(char c) {
        return c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'
                || c == '_' || c == '-' || c == '.' || c == '+';
    }

    private static Object scalar(String word) {
        if (word.equals("true") || word.equals("false")) {
            return (byte) (word.equals("true") ? 1 : 0);
        }
        Matcher integer = INTEGER.matcher(word);
        if (integer.matches()) {
            String digits = integer.group(1);
            return switch (integer.group(2)) {
                case "b", "B" -> (Object) Byte.valueOf(digits);
                case "s", "S" -> Short.valueOf(digits);
                case "l", "L" -> Long.valueOf(digits);
                default -> Integer.valueOf(digits);
            };
        }
        Matcher decimal = DECIMAL.matcher(word);
        if (decimal.matches()) {
            return decimal.group(2).equalsIgnoreCase("f")
                    ? (Object) Float.valueOf(decimal.group(1)) : Double.valueOf(decimal.group(1));
        }
        return word;
    }

    private void skipSpaces() {
        while (this.position < this.text.length() && Character.isWhitespace(this.text.charAt(this.position))) {
            this.position++;
        }
    }

    /** The next character that is not a space, without consuming it. */
    private char peek() {
        skipSpaces();
        if (this.position >= this.text.length()) {
            throw error(Language.of("o texto termina antes da hora", "the text ends too early"));
        }
        return this.text.charAt(this.position);
    }

    private char next() {
        if (this.position >= this.text.length()) {
            throw error(Language.of("o texto termina antes da hora", "the text ends too early"));
        }
        return this.text.charAt(this.position++);
    }

    private void expect(char expected) {
        if (peek() != expected) {
            throw error(Language.of("faltou ", "expected ") + expected);
        }
        this.position++;
    }

    private IllegalArgumentException error(String reason) {
        int from = Math.max(0, Math.min(this.position, this.text.length()) - 30);
        int to = Math.min(this.text.length(), this.position + 10);
        return new IllegalArgumentException(Language.of("Item inválido no caractere ", "Invalid item text at character ") + this.position + ", "
                + reason + ": ..." + this.text.substring(from, to) + "...");
    }

    private static byte type(Object value) {
        return switch (value) {
            case Byte ignored -> BYTE;
            case Short ignored -> SHORT;
            case Integer ignored -> INT;
            case Long ignored -> LONG;
            case Float ignored -> FLOAT;
            case Double ignored -> DOUBLE;
            case byte[] ignored -> BYTE_ARRAY;
            case String ignored -> STRING;
            case List<?> ignored -> LIST;
            case Map<?, ?> ignored -> COMPOUND;
            case int[] ignored -> INT_ARRAY;
            case long[] ignored -> LONG_ARRAY;
            default -> throw new IllegalArgumentException("Unknown value " + value);
        };
    }

    private static void write(DataOutputStream out, Object value) throws IOException {
        switch (value) {
            case Byte number -> out.writeByte(number);
            case Short number -> out.writeShort(number);
            case Integer number -> out.writeInt(number);
            case Long number -> out.writeLong(number);
            case Float number -> out.writeFloat(number);
            case Double number -> out.writeDouble(number);
            case String string -> out.writeUTF(string);
            case byte[] bytes -> {
                out.writeInt(bytes.length);
                out.write(bytes);
            }
            case int[] ints -> {
                out.writeInt(ints.length);
                for (int number : ints) {
                    out.writeInt(number);
                }
            }
            case long[] longs -> {
                out.writeInt(longs.length);
                for (long number : longs) {
                    out.writeLong(number);
                }
            }
            case List<?> list -> writeList(out, list);
            case Map<?, ?> map -> {
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    out.writeByte(type(entry.getValue()));
                    out.writeUTF((String) entry.getKey());
                    write(out, entry.getValue());
                }
                out.writeByte(0);
            }
            default -> throw new IllegalArgumentException("Unknown value " + value);
        }
    }

    /**
     * A binary list holds a single type. When they differ, as in a lore with text and blank lines,
     * the game stores the others inside a compound with an empty key.
     */
    private static void writeList(DataOutputStream out, List<?> list) throws IOException {
        byte type = 0;
        boolean mixed = false;
        for (Object value : list) {
            byte own = type(value);
            mixed |= type != 0 && type != own;
            type = own;
        }
        out.writeByte(mixed ? COMPOUND : type);
        out.writeInt(list.size());
        for (Object value : list) {
            write(out, mixed && !(value instanceof Map) ? Map.of("", value) : value);
        }
    }
}
