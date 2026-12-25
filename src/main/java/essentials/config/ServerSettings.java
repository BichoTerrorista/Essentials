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
        String[] title = yaml.getString("boas-vindas-titulo", "").split("<nl>", 2);
        List<Tier> tiers = new ArrayList<>();
        ConfigurationSection percents = yaml.getConfigurationSection("perda-ao-morrer.porcentagens");
        if (percents != null) {
            for (String name : percents.getKeys(false)) {
                String path = "perda-ao-morrer.porcentagens." + name + ".";
                tiers.add(new Tier(
                        yaml.getInt(path + "ordem"),
                        yaml.getString(path + "permissao", "").trim(),
                        Math.clamp(yaml.getDouble(path + "porcentagem"), 0, 100),
                        text(yaml, path + "mensagem")));
            }
        }
        tiers.sort(Comparator.comparingInt(Tier::order).reversed());
        return new ServerSettings(
                new Motd(yaml.getBoolean("motd-ativado"), text(yaml, "motd-normal"), text(yaml, "motd-manutencao")),
                new Slots(yaml.getBoolean("vagas-ativado"), yaml.getInt("vagas-limite"),
                        yaml.getInt("vagas-reservadas"), text(yaml, "vagas-mensagem")),
                yaml.getBoolean("whitelist-ativado"),
                text(yaml, "whitelist-mensagem"),
                new Welcome(
                        LegacyFormat.toMiniMessage(title[0]),
                        LegacyFormat.toMiniMessage(title.length > 1 ? title[1] : ""),
                        text(yaml, "boas-vindas-actionbar"),
                        LegacyFormat.toMiniMessage(lines(yaml, "boas-vindas-chat")),
                        yaml.getStringList("boas-vindas-comandos").stream()
                                .map(command -> command.trim().replaceFirst("^/", ""))
                                .filter(command -> !command.isEmpty())
                                .toList()),
                names(yaml, "voar-mundos-proibidos"),
                names(yaml, "voar-regioes-proibidas"),
                names(yaml, "explosao-mundos-protegidos"),
                RuleSettings.materials(yaml.getStringList("hat-itens-bloqueados"), Language.of("hat-itens-bloqueados", "hat-blocked-items"), logger),
                new DeathLoss(yaml.getBoolean("perda-ao-morrer.ativado"),
                        Math.max(0, yaml.getDouble("perda-ao-morrer.maximo")), List.copyOf(tiers)));
    }

    private static String text(YamlConfiguration yaml, String key) {
        return LegacyFormat.toMiniMessage(yaml.getString(key, ""));
    }

    /** One item per line, an empty one being a blank line. Also reads the block of text of earlier versions. */
    private static String lines(YamlConfiguration yaml, String key) {
        if (!yaml.isList(key)) {
            return yaml.getString(key, "").stripTrailing();
        }
        List<String> lines = yaml.getStringList(key);
        return lines.equals(List.of("none")) ? "" : String.join("\n", lines);
    }

    private static Set<String> names(YamlConfiguration yaml, String key) {
        return yaml.getStringList(key).stream()
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }
}