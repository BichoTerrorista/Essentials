package essentials.menu;

import java.util.Locale;

/**
 * What a click does.
 *
 * @param value the command without the "/", the line to chat or the name of the menu file in lower case
 */
record MenuAction(Type type, String value) {

    enum Type { NONE, PLAYER, CHAT, CONSOLE, OPEN }

    /** How earlier versions wrote a command of the player; still accepted. */
    static final String SUDO = "sudo {player} ";
    private static final String CONSOLE = "console:";
    private static final String OPEN = "open:";
    private static final String ABRIR = "abrir:";

    static MenuAction of(String written) {
        String text = written.trim();
        if (starts(text, CONSOLE)) {
            return command(Type.CONSOLE, text.substring(CONSOLE.length()));
        }
        boolean portuguese = starts(text, ABRIR);
        if (portuguese || starts(text, OPEN)) {
            String file = text.substring(portuguese ? ABRIR.length() : OPEN.length()).trim().toLowerCase(Locale.ROOT);
            return file.isEmpty() ? new MenuAction(Type.NONE, "")
                    : new MenuAction(Type.OPEN, file.endsWith(".yml") ? file : file + ".yml");
        }
        if (starts(text, SUDO)) {
            String line = text.substring(SUDO.length()).trim();
            return line.startsWith("/") ? command(Type.PLAYER, line) : new MenuAction(Type.CHAT, line);
        }
        return command(Type.PLAYER, text);
    }

    private static MenuAction command(Type type, String text) {
        String line = text.trim();
        String command = line.startsWith("/") ? line.substring(1) : line;
        return new MenuAction(command.isBlank() ? Type.NONE : type, command);
    }

    private static boolean starts(String text, String prefix) {
        return text.regionMatches(true, 0, prefix, 0, prefix.length());
    }
}
