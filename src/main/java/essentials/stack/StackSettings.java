package essentials.stack;

import essentials.config.Language;
import essentials.message.LegacyFormat;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;

/** Immutable snapshot of sistemas/stack.yml. Texts are already in MiniMessage. */
public record StackSettings(Mobs mobs, Items items) {

    public record Mobs(boolean enabled, int max, double radius, boolean ai, boolean sameTypeOnly, String hologram) {
    }

    public record Items(boolean enabled, int max, double radius, String hologram) {
    }

    public static StackSettings from(YamlConfiguration yaml, Logger logger) {
        return new StackSettings(
                new Mobs(
                        yaml.getBoolean("mobs.ativado"),
                        (int) number(yaml, "mobs.maximo", 1, 100_000, 100, logger),
                        number(yaml, "mobs.raio", 1, 64, 8, logger),
                        yaml.getBoolean("mobs.ia"),
                        yaml.getBoolean("mobs.contar-mesmo-tipo", true),
                        LegacyFormat.toMiniMessage(yaml.getString("mobs.holograma", ""))),
                new Items(
                        yaml.getBoolean("itens.ativado"),
                        (int) number(yaml, "itens.maximo", 1, 100_000, 1000, logger),
                        number(yaml, "itens.raio", 0.5, 16, 2, logger),
                        LegacyFormat.toMiniMessage(yaml.getString("itens.holograma", ""))));
    }

    /** The English name of an option, for the console. */
    private static String english(String path) {
        return path.replace("itens", "items").replace("maximo", "maximum").replace("raio", "radius");
    }

    private static double number(
            YamlConfiguration yaml, String path, double min, double max, double fallback, Logger logger) {
        double value = yaml.getDouble(path, fallback);
        if (value >= min && value <= max) {
            return value;
        }
        logger.warn(Language.of("sistemas/stack.yml: '{}' precisa ser de {} a {}, usando {}.",
                    "systems/stack.yml: '{}' must be from {} to {}, using {}."), Language.of(path, english(path)), min, max, fallback);
        return fallback;
    }
}
