package essentials.config;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;

/** The command protection of config.yml: which commands a player may run and see. */
public record CommandProtectionSettings(
        boolean enabled,
        boolean staffEnabled,
        String staffPermission,
        Rules everyone,
        Rules staff,
        Rules blocked) {

    /**
     * What a group of players may run: exact names, prefixes written with a trailing "*"
     * ("home*" allows home, homes, homeset...) and whole plugins.
     */
    public record Rules(Set<String> commands, Set<String> prefixes, Set<String> plugins) {

        public boolean allows(String label) {
            if (label.isEmpty()) {
                return false;
            }
            if (this.commands.contains(label)) {
                return true;
            }
            for (String prefix : this.prefixes) {
                if (label.startsWith(prefix)) {
                    return true;
                }
            }
            return false;
        }
    }

    static CommandProtectionSettings from(YamlConfiguration yaml) {
        return new CommandProtectionSettings(
                yaml.getBoolean("protecao-comandos-ativado"),
                yaml.getBoolean("protecao-comandos-staff-ativado", true),
                yaml.getString("protecao-comandos-staff-permissao", "essentials.comandos.staff").trim(),
                rules(yaml.getStringList("protecao-comandos-permitidos"), yaml.getStringList("protecao-comandos-plugins")),
                rules(yaml.getStringList("protecao-comandos-staff-permitidos"),
                        yaml.getStringList("protecao-comandos-staff-plugins")),
                rules(yaml.getStringList("protecao-comandos-bloqueados"), List.of()));
    }

    private static Rules rules(List<String> commandNames, List<String> pluginNames) {
        Set<String> commands = new LinkedHashSet<>();
        Set<String> prefixes = new LinkedHashSet<>();
        for (String raw : commandNames) {
            String name = raw.strip().toLowerCase(Locale.ROOT);
            while (name.startsWith("/")) {
                name = name.substring(1);
            }
            if (name.endsWith("*")) {
                prefixes.add(name.substring(0, name.length() - 1));
            } else if (!name.isEmpty()) {
                commands.add(name);
            }
        }
        Set<String> plugins = new LinkedHashSet<>();
        for (String raw : pluginNames) {
            String name = raw.strip().toLowerCase(Locale.ROOT);
            if (!name.isEmpty() && !name.equals("none")) {
                plugins.add(name);
            }
        }
        return new Rules(Set.copyOf(commands), Set.copyOf(prefixes), Set.copyOf(plugins));
    }
}