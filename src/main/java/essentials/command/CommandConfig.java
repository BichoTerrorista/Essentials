package essentials.command;

import essentials.config.Language;
import essentials.message.MessageStyle;
import essentials.message.Messages;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.permissions.Permissible;
import org.slf4j.Logger;

/** The part every file in "comandos" has in common. An empty permission means "everyone". */
public record CommandConfig(
        boolean enabled,
        String name,
        List<String> aliases,
        String usePermission,
        String othersPermission,
        Messages messages) {

    private static final Pattern VALID_NAME = Pattern.compile("[a-z0-9_-]+");

    /**
     * @param id   file name without extension, for the warnings
     * @param path where the command is inside the file: empty, or a section ending in a dot
     */
    static CommandConfig from(String id, String path, YamlConfiguration yaml, MessageStyle style, Logger logger) {
        String defaultName = yaml.getDefaults().getString(path + "comando");
        String name = yaml.getString(path + "comando", defaultName).toLowerCase(Locale.ROOT);
        if (!VALID_NAME.matcher(name).matches()) {
            logger.warn(Language.of("{}: nome de comando inválido '{}', usando '{}'.",
                    "{}: invalid command name '{}', using '{}'."), Language.file("comandos/" + id + ".yml"), name, defaultName);
            name = defaultName;
        }

        List<String> aliases = yaml.getStringList(path + "outros-nomes").stream()
                .map(alias -> alias.toLowerCase(Locale.ROOT))
                .filter(alias -> {
                    boolean valid = VALID_NAME.matcher(alias).matches();
                    if (!valid) {
                        logger.warn(Language.of("{}: outro nome inválido '{}' ignorado.",
                                "{}: ignoring invalid alias '{}'."), Language.file("comandos/" + id + ".yml"), alias);
                    }
                    return valid;
                })
                .toList();

        return new CommandConfig(
                yaml.getBoolean(path + "ativado"),
                name,
                aliases,
                yaml.getString(path + "permissoes.usar", "").trim(),
                yaml.getString(path + "permissoes.outros", "").trim(),
                Messages.from(yaml, path + "mensagens", style));
    }

    public static boolean allowed(Permissible who, String permission) {
        return permission.isEmpty() || who.hasPermission(permission);
    }
}
