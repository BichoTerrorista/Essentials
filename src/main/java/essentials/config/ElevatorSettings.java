package essentials.config;

import essentials.message.LegacyFormat;
import essentials.message.Sounds;
import java.util.Locale;
import net.kyori.adventure.bossbar.BossBar;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;

/**
 * The "Elevador" options of config.yml.
 *
 * <p>Texts are already in MiniMessage.
 *
 * @param distance most blocks between a floor and the next
 * @param cooldown milliseconds between two trips
 * @param sound    name the client knows; empty for none
 */
public record ElevatorSettings(
        boolean enabled,
        Material block,
        int distance,
        long cooldown,
        String bar,
        BossBar.Color barColor,
        Heading up,
        Heading down,
        String sound) {

    /** Both are empty when nothing is shown. */
    public record Heading(String title, String subtitle) {

        public boolean isEmpty() {
            return this.title.isEmpty() && this.subtitle.isEmpty();
        }
    }

    static ElevatorSettings from(YamlConfiguration yaml, Logger logger) {
        String name = yaml.getString("elevador-bloco", "IRON_BLOCK").trim();
        Material block = Material.matchMaterial(name);
        if (block == null || !block.isBlock() || block.isAir()) {
            logger.warn(Language.of("'elevador-bloco': bloco desconhecido '{}', usando IRON_BLOCK.",
                    "'elevator-block': unknown block '{}', using IRON_BLOCK."), name);
            block = Material.IRON_BLOCK;
        }
        return new ElevatorSettings(
                yaml.getBoolean("elevador-ativado"),
                block,
                Math.clamp(yaml.getInt("elevador-distancia", 60), 3, 512),
                Math.max(0, Math.round(yaml.getDouble("elevador-espera", 0.7) * 1000)),
                LegacyFormat.toMiniMessage(yaml.getString("elevador-bossbar", "")),
                color(yaml.getString("elevador-bossbar-cor", "PURPLE"), logger),
                heading(yaml.getString("elevador-titulo-subir", "")),
                heading(yaml.getString("elevador-titulo-descer", "")),
                sound(yaml.getString("elevador-som", ""), logger));
    }

    private static Heading heading(String written) {
        // Split before the conversion, which turns <nl> into a line break.
        String[] parts = written.split("<nl>", 2);
        return new Heading(LegacyFormat.toMiniMessage(parts[0]),
                parts.length == 2 ? LegacyFormat.toMiniMessage(parts[1]) : "");
    }

    private static BossBar.Color color(String name, Logger logger) {
        try {
            return BossBar.Color.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            logger.warn(Language.of("'elevador-bossbar-cor': cor desconhecida '{}', usando PURPLE.",
                    "'elevator-bossbar-color': unknown color '{}', using PURPLE."), name);
            return BossBar.Color.PURPLE;
        }
    }

    private static String sound(String name, Logger logger) {
        if (name.isBlank()) {
            return "";
        }
        return Sounds.find(name).orElseGet(() -> {
            logger.warn(Language.of("'elevador-som': som desconhecido '{}'.",
                    "'elevator-sound': unknown sound '{}'."), name);
            return "";
        });
    }
}
