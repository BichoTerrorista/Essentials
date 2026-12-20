package essentials.config;

import essentials.message.MessageStyle;
import essentials.message.Messages;
import essentials.message.PlaceholderResolver;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.bukkit.configuration.file.YamlConfiguration;
import org.slf4j.Logger;

/** Immutable snapshot of config.yml. */
public record GeneralSettings(
        boolean teleportOnJoin,
        boolean respawnAtSpawn,
        boolean antiVoid,
        double antiVoidMinY,
        boolean noRespawnScreen,
        boolean lightOnJoin,
        RuleSettings rules,
        CommandProtectionSettings commandProtection,
        Set<String> homeBlockedWorlds,
        ServerSettings server,
        String adminPermission,
        Messages messages) {

    private static final String DEFAULT_ADMIN_PERMISSION = "essentials.admin";

    public static GeneralSettings from(YamlConfiguration yaml, PlaceholderResolver placeholders, Logger logger) {
        String admin = yaml.getString("permissao-admin", DEFAULT_ADMIN_PERMISSION);
        // Unlike the commands, reloading is never open to everyone.
        return new GeneralSettings(
                yaml.getBoolean("Spawn teleportar ao entrar"),
                yaml.getBoolean("Spawn voltar ao morrer"),
                yaml.getBoolean("Antivoid ativar", true),
                yaml.getDouble("Antivoid altura minima", -64D),
                yaml.getBoolean("NoRespawnScreen"),
                yaml.getBoolean("Luz ativar ao entrar"),
                RuleSettings.from(yaml, logger),
                CommandProtectionSettings.from(yaml),
                yaml.getStringList("Home blacklist world").stream()
                        .map(world -> world.trim().toLowerCase(Locale.ROOT))
                        .collect(Collectors.toUnmodifiableSet()),
                ServerSettings.from(yaml, logger),
                admin.isBlank() ? DEFAULT_ADMIN_PERMISSION : admin,
                Messages.prefixed(yaml, "Mensagem ", new MessageStyle(placeholders)));
    }
}
