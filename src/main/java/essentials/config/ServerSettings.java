package essentials.config;

import essentials.message.LegacyFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;

/** Joining, the server list, flight and the other server-wide options of config.yml. */
public record ServerSettings(
        Motd motd,
        Slots slots,
        boolean whitelist,
        String whitelistKick,
        Welcome welcome,
        Set<String> noFlyWorlds,
        Set<String> noFlyRegions,
        Set<String> noExplosionWorlds,
        Set<Material> hatBlocked,
        DeathLoss deathLoss) {

    /** Texts are already in MiniMessage. */
    public record Motd(boolean enabled, String normal, String maintenance) {
    }

    public record Slots(boolean enabled, int limit, int reserved, String message) {

        /** How many may be online before only those with the bypass permission get in. */
        public int open() {
            return Math.max(0, this.limit - this.reserved);
        }
    }

    public record Welcome(String title, String subtitle, String actionbar, String chat, List<String> commands) {
    }

    public record DeathLoss(boolean enabled, double maximum, List<Tier> tiers) {
    }

    /** The highest order the player has wins; an empty permission is everyone. */
    public record Tier(int order, String permission, double percent, String message) {
    }

    static ServerSettings from(YamlConfiguration yaml, Logger logger) {
        String[] title = yaml.getString("Boas vindas title", "").split("<nl>", 2);
        List<Tier> tiers = new ArrayList<>();
        ConfigurationSection percents = yaml.getConfigurationSection("lose-on-death.percents");
        if (percents != null) {
            for (String name : percents.getKeys(false)) {
                String path = "lose-on-death.percents." + name + ".";
                tiers.add(new Tier(
                        yaml.getInt(path + "order"),
                        yaml.getString(path + "permission", "").trim(),
                        Math.clamp(yaml.getDouble(path + "percent"), 0, 100),
                        text(yaml, path + "message")));
            }
        }
        tiers.sort(Comparator.comparingInt(Tier::order).reversed());
        return new ServerSettings(
                new Motd(yaml.getBoolean("Motd ativar"), text(yaml, "Motd normal"), text(yaml, "Motd manutencao")),
                new Slots(yaml.getBoolean("Vagas ativar"), yaml.getInt("Vagas limite"),
                        yaml.getInt("Vagas reservadas"), text(yaml, "Vagas mensagem")),
                yaml.getBoolean("Whitelist ativar"),
                text(yaml, "Whitelist kick mensagem"),
                new Welcome(
                        LegacyFormat.toMiniMessage(title[0]),
                        LegacyFormat.toMiniMessage(title.length > 1 ? title[1] : ""),
                        text(yaml, "Boas vindas actionbar"),
                        // A block of text ends with a line break that is not part of the message.
                        LegacyFormat.toMiniMessage(yaml.getString("Boas vindas chat", "").stripTrailing()),
                        yaml.getStringList("Boas vindas comandos").stream()
                                .map(command -> command.trim().replaceFirst("^/", ""))
                                .filter(command -> !command.isEmpty())
                                .toList()),
                names(yaml, "Voar proibidos"),
                names(yaml, "Regiao voar proibidos"),
                names(yaml, "WorldExplode blacklist"),
                RuleSettings.materials(yaml.getStringList("Hat bloqueados"), "Hat bloqueados", logger),
                new DeathLoss(yaml.getBoolean("lose-on-death.enabled"),
                        Math.max(0, yaml.getDouble("lose-on-death.max-money")), List.copyOf(tiers)));
    }

    private static String text(YamlConfiguration yaml, String key) {
        return LegacyFormat.toMiniMessage(yaml.getString(key, ""));
    }

    private static Set<String> names(YamlConfiguration yaml, String key) {
        return yaml.getStringList(key).stream()
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }
}