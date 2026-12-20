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
                yaml.getBoolean("Bigorna infinita"),
                yaml.getBoolean("Desativar chuva"),
                yaml.getBoolean("Desativar derretimento"),
                yaml.getBoolean("Desativar queda areia"),
                yaml.getBoolean("Desativar queda bigorna"),
                yaml.getBoolean("Desativar queda folha"),
                yaml.getBoolean("Desativar mobs naturais"),
                worlds(yaml, "Desativar mobs naturais blacklist"),
                entityTypes(yaml, "Naturais whitelist", logger),
                yaml.getBoolean("Desativar escorrer"),
                yaml.getBoolean("Desativar espalhar"),
                yaml.getBoolean("Desativar ciclo"),
                yaml.getString("Morte mensagem", ""),
                yaml.getString("Entrada mensagem", ""),
                yaml.getString("Saida mensagem", ""),
                yaml.getString("Morte actionbar", ""),
                yaml.getString("Entrada actionbar", ""),
                yaml.getString("Saida actionbar", ""),
                yaml.getString("Morte item vazio", ""),
                yaml.getBoolean("Bloquear cama"),
                yaml.getBoolean("Bloquear criar portal"),
                yaml.getBoolean("Bloquear explodir item"),
                yaml.getBoolean("Bloquear quebrar plantacao"),
                yaml.getBoolean("Bloquear mob fogo"),
                yaml.getBoolean("Bloquear teleportar portal"),
                yaml.getBoolean("Bloquear cactus dano"),
                yaml.getBoolean("Bloquear ovo spawner"),
                Math.max(0, yaml.getInt("Enderpearl cooldown")),
                yaml.getBoolean("Back-Death"),
                yaml.getBoolean("Desativar vanish interact"),
                worlds(yaml, "BackWorld blacklist"),
                materials(yaml.getStringList("Itens banidos"), "Itens banidos", logger),
                materials(yaml.getStringList("Craft bloqueados"), "Craft bloqueados", logger),
                worlds(yaml, "Fome mundos"),
                worlds(yaml, "Redstone proibidos"),
                yaml.getBoolean("Forjado ativar"),
                List.copyOf(yaml.getStringList("Forjado lore")),
                delays(yaml.getStringList("Delay commands"), logger),
                yaml.getBoolean("DropHead ativar"),
                yaml.getDouble("DropHead chance"),
                yaml.getString("DropHead nome", ""),
                List.copyOf(yaml.getStringList("DropHead lore")),
                levelStyle(yaml.getString("Encantamento nivel", "romano"), logger));
    }

    private static EnchantLevelStyle levelStyle(String name, Logger logger) {
        return switch (name.trim().toLowerCase(Locale.ROOT)) {
            case "romano" -> EnchantLevelStyle.ROMAN;
            case "numero" -> EnchantLevelStyle.NUMBER;
            case "desligado", "false" -> EnchantLevelStyle.OFF;
            default -> {
                logger.warn("'Encantamento nivel': unknown value '{}', using romano.", name);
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
                logger.warn("'{}': unknown material '{}'.", key, name);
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
                logger.warn("'{}': unknown entity '{}'.", key, name);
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
                logger.warn("'Delay commands': ignoring '{}', expected /command::seconds.", entry);
            } else {
                found.put(command, seconds);
            }
        }
        return Map.copyOf(found);
    }
}
