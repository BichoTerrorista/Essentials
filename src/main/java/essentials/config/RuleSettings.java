package essentials.config;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.slf4j.Logger;

/** The server rules of config.yml. The YAML keys are the ones the admin reads, in Portuguese. */
public record RuleSettings(
        boolean infiniteAnvil,
        boolean noRain,
        boolean noMelting,
        boolean noSandFall,
        boolean noAnvilFall,
        boolean noLeafDecay,
        boolean noNaturalMobs,
        Set<String> naturalMobsIgnoredWorlds,
        Set<EntityType> naturalMobsAllowed,
        boolean noLiquidFlow,
        boolean noFireSpread,
        boolean noDayCycle,
        boolean noAdvancements,
        String deathMessage,
        String joinMessage,
        String quitMessage,
        String deathActionbar,
        String joinActionbar,
        String quitActionbar,
        String emptyHandName,
        boolean blockBed,
        boolean blockPortalCreation,
        boolean blockItemExplosion,
        boolean blockCropTrampling,
        boolean blockMobFire,
        boolean blockPortalTeleport,
        boolean blockCactusDamage,
        boolean blockSpawnerEgg,
        int enderPearlCooldown,
        boolean backDeath,
        boolean vanishInteractDisabled,
        Set<String> backBlockedWorlds,
        Set<Material> bannedItems,
        Set<Material> blockedCrafts,
        Set<String> noHungerWorlds,
        Set<String> noRedstoneWorlds,
        boolean forgeEnabled,
        List<String> forgeLore,
        Map<String, Integer> commandDelays,
        boolean headDropEnabled,
        double headDropChance,
        String headName,
        List<String> headLore,
        EnchantLevelStyle enchantLevelStyle) {

    /** How levels the game has no name for are written. */
    public enum EnchantLevelStyle {
        ROMAN, NUMBER, OFF
    }

    static RuleSettings from(YamlConfiguration yaml, Logger logger) {
        return new RuleSettings(
                yaml.getBoolean("bigorna-infinita"),
                yaml.getBoolean("desativar-chuva"),
                yaml.getBoolean("desativar-derretimento"),
                yaml.getBoolean("desativar-queda-areia"),
                yaml.getBoolean("desativar-queda-bigorna"),
                yaml.getBoolean("desativar-queda-folha"),
                yaml.getBoolean("desativar-mobs-naturais"),
                worlds(yaml, "mobs-naturais-mundos-liberados"),
                entityTypes(yaml, "mobs-naturais-liberados", logger),
                yaml.getBoolean("desativar-escorrer"),
                yaml.getBoolean("desativar-espalhar-fogo"),
                yaml.getBoolean("desativar-ciclo-dia"),
                yaml.getBoolean("desativar-conquistas"),
                yaml.getString("morte-mensagem", ""),
                yaml.getString("entrada-mensagem", ""),
                yaml.getString("saida-mensagem", ""),
                yaml.getString("morte-actionbar", ""),
                yaml.getString("entrada-actionbar", ""),
                yaml.getString("saida-actionbar", ""),
                yaml.getString("morte-item-vazio", ""),
                yaml.getBoolean("bloquear-cama"),
                yaml.getBoolean("bloquear-criar-portal"),
                yaml.getBoolean("bloquear-explodir-item"),
                yaml.getBoolean("bloquear-quebrar-plantacao"),
                yaml.getBoolean("bloquear-mob-fogo"),
                yaml.getBoolean("bloquear-teleportar-portal"),
                yaml.getBoolean("bloquear-cacto-dano"),
                yaml.getBoolean("bloquear-ovo-spawner"),
                Math.max(0, yaml.getInt("enderpearl-espera")),
                yaml.getBoolean("back-local-da-morte"),
                yaml.getBoolean("desativar-vanish-inventario"),
                worlds(yaml, "back-mundos-proibidos"),
                materials(yaml.getStringList("itens-banidos"), Language.of("itens-banidos", "banned-items"), logger),
                materials(yaml.getStringList("craft-itens-bloqueados"), Language.of("craft-itens-bloqueados", "craft-blocked-items"), logger),
                worlds(yaml, "sem-fome-mundos"),
                worlds(yaml, "redstone-mundos-proibidos"),
                yaml.getBoolean("forjado-ativado"),
                List.copyOf(yaml.getStringList("forjado-descricao")),
                delays(yaml.getStringList("espera-comandos"), logger),
                yaml.getBoolean("drop-cabeca-ativado"),
                yaml.getDouble("drop-cabeca-chance"),
                yaml.getString("drop-cabeca-nome", ""),
                List.copyOf(yaml.getStringList("drop-cabeca-descricao")),
                levelStyle(yaml.getString("encantamento-nivel", "romano"), logger));
    }

    private static EnchantLevelStyle levelStyle(String name, Logger logger) {
        return switch (name.trim().toLowerCase(Locale.ROOT)) {
            case "romano", "roman" -> EnchantLevelStyle.ROMAN;
            case "numero", "number" -> EnchantLevelStyle.NUMBER;
            case "desligado", "off", "false" -> EnchantLevelStyle.OFF;
            default -> {
                logger.warn(Language.of("'encantamento-nivel': valor desconhecido '{}', usando romano.",
                    "'enchantment-level': unknown value '{}', using roman."), name);
                yield EnchantLevelStyle.ROMAN;
            }
        };
    }

    private static Set<String> worlds(YamlConfiguration yaml, String key) {
        Set<String> names = new HashSet<>();
        yaml.getStringList(key).forEach(name -> names.add(name.toLowerCase(Locale.ROOT)));
        return Set.copyOf(names);
    }

    /** World names are compared without case. */
    public static boolean listed(Set<String> worlds, String world) {
        // Called by very frequent events: with an empty list nothing is allocated.
        return !worlds.isEmpty() && worlds.contains(world.toLowerCase(Locale.ROOT));
    }

    /** Also used by /hat. Accepts the old GOLD_ armor names. */
    public static Set<Material> materials(List<String> names, String key, Logger logger) {
        Set<Material> found = EnumSet.noneOf(Material.class);
        for (String name : names) {
            if (name.equalsIgnoreCase("none")) {
                continue;
            }
            String upper = name.trim().toUpperCase(Locale.ROOT);
            Material material = Material.matchMaterial(upper);
            if (material == null && upper.startsWith("GOLD_")) {
                material = Material.matchMaterial("GOLDEN_" + upper.substring(5));
            }
            if (material == null) {
                logger.warn(Language.of("'{}': material desconhecido '{}'.",
                    "'{}': unknown material '{}'."), key, name);
            } else {
                found.add(material);
            }
        }
        return Set.copyOf(found);
    }

    private static Set<EntityType> entityTypes(YamlConfiguration yaml, String key, Logger logger) {
        List<EntityType> found = new ArrayList<>();
        for (String name : yaml.getStringList(key)) {
            if (name.equalsIgnoreCase("none")) {
                continue;
            }
            try {
                found.add(EntityType.valueOf(name.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException exception) {
                logger.warn(Language.of("'{}': entidade desconhecida '{}'.",
                    "'{}': unknown entity '{}'."), key, name);
            }
        }
        return Set.copyOf(found);
    }

    /** Entries look like {@code /command::seconds}. */
    private static Map<String, Integer> delays(List<String> entries, Logger logger) {
        Map<String, Integer> found = new HashMap<>();
        for (String entry : entries) {
            String[] parts = entry.split("::");
            String command = parts[0].trim().replaceFirst("^/", "").toLowerCase(Locale.ROOT);
            int seconds = 0;
            if (parts.length == 2) {
                try {
                    seconds = Integer.parseInt(parts[1].trim());
                } catch (NumberFormatException ignored) {
                    // Reported below together with the other malformed entries.
                }
            }
            if (command.isEmpty() || seconds <= 0) {
                logger.warn(Language.of("'espera-comandos': '{}' ignorado, o formato é /comando::segundos.",
                    "'command-cooldowns': ignoring '{}', expected /command::seconds."), entry);
            } else {
                found.put(command, seconds);
            }
        }
        return Map.copyOf(found);
    }
}
