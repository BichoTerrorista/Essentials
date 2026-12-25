package essentials.custom;

import essentials.config.Language;
import essentials.message.LegacyFormat;
import essentials.message.Sounds;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.bukkit.configuration.ConfigurationSection;
import org.slf4j.Logger;

/**
 * One command of personalizados/comandos.yml. An empty text is not used.
 *
 * @param names         never empty; the first one is the command, the others are aliases
 * @param permission    empty means everyone
 * @param needsArgument whether it answers with {@code usage} when typed alone
 * @param force         what the player is made to run, starting with "/"
 * @param sound         name the client knows
 */
record CustomCommand(List<String> names, String permission, Texts own, Texts broadcast, boolean needsArgument,
                     String usage, String force, String sound) {

    private static final Pattern VALID_NAME = Pattern.compile("[a-z0-9_-]+");

    /** What is shown, already in MiniMessage. */
    record Texts(String chat, String title, String actionbar) {

        private static Texts from(ConfigurationSection section, String path) {
            return new Texts(template(section, path + "chat"), template(section, path + "titulo"),
                    template(section, path + "actionbar"));
        }
    }

    /** @return the command, or {@code null} when "comando" is empty, which is how the file turns one off */
    static CustomCommand from(ConfigurationSection section, Logger logger) {
        String id = section.getName();
        List<String> names = Arrays.stream(section.getString("comando", "").split("\\|"))
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .map(name -> name.startsWith("/") ? name.substring(1) : name)
                .filter(name -> !name.isEmpty())
                .filter(name -> {
                    boolean valid = VALID_NAME.matcher(name).matches();
                    if (!valid) {
                        logger.warn(Language.of("personalizados/comandos.yml, {}: comando inválido '{}' ignorado.",
                    "custom/commands.yml, {}: ignoring invalid command '{}'."), id, name);
                    }
                    return valid;
                })
                .distinct()
                .toList();
        if (names.isEmpty()) {
            return null;
        }
        String force = section.getString("forcar-comando", "").trim();
        if (!force.isEmpty() && !force.startsWith("/")) {
            force = "/" + force;
        }
        String sound = section.getString("som", "").trim();
        if (sound.equalsIgnoreCase("NONE")) {
            sound = "";
        }
        if (!sound.isEmpty()) {
            String written = sound;
            sound = Sounds.find(written).orElseGet(() -> {
                logger.warn(Language.of("personalizados/comandos.yml, {}: som desconhecido '{}'.",
                    "custom/commands.yml, {}: unknown sound '{}'."), id, written);
                return "";
            });
        }
        return new CustomCommand(names, section.getString("permissao", "").trim(),
                Texts.from(section, ""), Texts.from(section, "transmissao."),
                section.getBoolean("precisa-argumento"), template(section, "uso"), force, sound);
    }

    CustomCommand withoutForce() {
        return new CustomCommand(this.names, this.permission, this.own, this.broadcast, this.needsArgument,
                this.usage, "", this.sound);
    }

    /** The name of the command this one makes the player run, empty when none. */
    String forcedName() {
        String word = this.force.isEmpty() ? "" : this.force.substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        return word.substring(word.indexOf(':') + 1);
    }

    private static String template(ConfigurationSection section, String path) {
        // A text written with "|" ends in a line break that nobody wants to see.
        return LegacyFormat.toMiniMessage(section.getString(path, "").stripTrailing().replace('§', '&'));
    }
}
