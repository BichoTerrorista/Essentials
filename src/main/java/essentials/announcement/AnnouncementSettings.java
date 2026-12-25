package essentials.announcement;

import essentials.config.Language;
import essentials.message.LegacyFormat;
import essentials.message.Sounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;

/**
 * sistemas/anuncios.yml.
 *
 * @param seconds       time between two announcements
 * @param announcements in the order of the file's "ordem"
 */
public record AnnouncementSettings(boolean enabled, boolean random, int seconds, List<Announcement> announcements) {

    private static final String FILE = "sistemas/anuncios.yml";
    /**
     * "\nl" and "/nl", with the space that may go around them. Between double quotes YAML has already made
     * a line break of the "\n". Followed by a small letter it is another word, as in "/nlogin".
     */
    private static final Pattern BREAK = Pattern.compile(" ?(?:[\\\\/]nl|\\nl)(?!\\p{Ll}) ?");

    /**
     * Texts are already in MiniMessage; an empty one is not shown.
     *
     * @param chat  {@code null} when nothing goes to the chat; empty is a blank line
     * @param sound name the client knows
     */
    public record Announcement(String id, int order, String chat, String title, String subtitle, String actionbar,
                               String sound) {

        private boolean empty() {
            return this.chat == null && this.title.isEmpty() && this.subtitle.isEmpty()
                    && this.actionbar.isEmpty() && this.sound.isEmpty();
        }
    }

    public static AnnouncementSettings from(YamlConfiguration yaml, Logger logger) {
        List<Announcement> all = new ArrayList<>();
        ConfigurationSection list = yaml.getConfigurationSection("anuncios");
        if (list != null) {
            for (String id : list.getKeys(false)) {
                ConfigurationSection section = list.getConfigurationSection(id);
                Announcement announcement = section == null ? null : read(id, section, logger);
                if (announcement == null || announcement.empty()) {
                    logger.warn(Language.of("{}, {}: não tem nada para mostrar e foi ignorado.",
                    "{}, {}: has nothing to show and was ignored."), Language.file(FILE), id);
                } else {
                    all.add(announcement);
                }
            }
        }
        // Those with the same number stay as in the file.
        all.sort(Comparator.comparingInt(Announcement::order));
        int seconds = yaml.getInt("intervalo", 300);
        if (seconds < 1) {
            logger.warn(Language.of("{}: \"intervalo\" precisa ser um número de segundos, a partir de 1; usando 300.",
                    "{}: \"interval\" must be a number of seconds, 1 or more; using 300."), Language.file(FILE));
            seconds = 300;
        }
        return new AnnouncementSettings(
                yaml.getBoolean("ativado"), yaml.getBoolean("aleatorio"), seconds, List.copyOf(all));
    }

    private static Announcement read(String id, ConfigurationSection section, Logger logger) {
        String[] title = breaks(section.getString("titulo", "")).split("<nl>", 2);
        String sound = section.getString("som", "").trim();
        if (sound.equalsIgnoreCase("NONE")) {
            sound = "";
        }
        if (!sound.isEmpty()) {
            String written = sound;
            sound = Sounds.find(written).orElseGet(() -> {
                logger.warn(Language.of("{}, {}: som desconhecido '{}'.",
                    "{}, {}: unknown sound '{}'."), Language.file(FILE), id, written);
                return "";
            });
        }
        return new Announcement(id, section.getInt("ordem", Integer.MAX_VALUE), chat(section),
                oneLine(title[0]), oneLine(title.length > 1 ? title[1] : ""),
                oneLine(breaks(section.getString("actionbar", ""))), sound);
    }

    private static String chat(ConfigurationSection section) {
        List<String> lines = section.isList("chat") ? section.getStringList("chat")
                : section.getString("chat", "").isBlank() ? List.of()
                : List.of(section.getString("chat").stripTrailing());
        return lines.isEmpty() || lines.equals(List.of("none")) ? null
                : LegacyFormat.toMiniMessage(breaks(String.join("<nl>", lines)));
    }

    /** Every way to write a line break as {@code <nl>}. */
    private static String breaks(String text) {
        return BREAK.matcher(text.replace('§', '&')).replaceAll("<nl>")
                .replace("<newline>", "<nl>").replace("\\n", "<nl>").replace("\n", "<nl>");
    }

    /** The title, the subtitle and the action bar have a single line each. */
    private static String oneLine(String text) {
        return LegacyFormat.toMiniMessage(text.replace("<nl>", " ").strip());
    }
}
