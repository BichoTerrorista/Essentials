package essentials.command.potion;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.inventory.Inventories;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** {@code /potion <effect> [level] [seconds]}, with levels and seconds as players count them. */
public final class PotionCommand extends FeatureCommand {

    private static final int DEFAULT_SECONDS = 180;

    private volatile Map<String, String> aliases = Map.of();

    public PotionCommand(JavaPlugin plugin) {
        super(plugin, "potion");
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        Map<String, String> loaded = new HashMap<>();
        ConfigurationSection section = yaml.getConfigurationSection("apelidos");
        if (section != null) {
            section.getKeys(false).forEach(name ->
                    loaded.put(name.toLowerCase(Locale.ROOT), section.getString(name, "")));
        }
        return () -> this.aliases = loaded;
    }

    @Override
    protected String description() {
        return Language.of("Cria poções personalizadas", "Make custom potions");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player != null) {
                config().messages().send(player, "uso", Placeholder.unparsed("comando", config().name()));
            }
            return 0;
        });
        root.then(Commands.literal("limpar").executes(this::clear));
        root.then(Commands.literal("clear").executes(this::clear));
        root.then(Commands.argument(Language.argument("effect"), StringArgumentType.word())
                .suggests((context, builder) -> {
                    List<String> names = new ArrayList<>(this.aliases.keySet());
                    RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT).stream()
                            .forEach(type -> names.add(type.getKey().getKey()));
                    return suggest(names, builder);
                })
                .executes(context -> add(context, 1, DEFAULT_SECONDS))
                // The game stores levels from 1 to 256.
                .then(Commands.argument(Language.argument("level"), IntegerArgumentType.integer(1, 256))
                        .executes(context -> add(context,
                                IntegerArgumentType.getInteger(context, Language.argument("level")), DEFAULT_SECONDS))
                        .then(Commands.argument(Language.argument("seconds"), IntegerArgumentType.integer(1, 1_000_000))
                                .executes(context -> add(context,
                                        IntegerArgumentType.getInteger(context, Language.argument("level")),
                                        IntegerArgumentType.getInteger(context, Language.argument("seconds")))))));
    }

    private int add(CommandContext<CommandSourceStack> context, int level, int seconds) {
        Player player = allowedPlayer(context.getSource());
        if (player == null) {
            return 0;
        }
        CommandConfig config = config();
        String typed = StringArgumentType.getString(context, Language.argument("effect")).toLowerCase(Locale.ROOT);
        NamespacedKey key = NamespacedKey.fromString(this.aliases.getOrDefault(typed, typed));
        PotionEffectType type = key == null
                ? null
                : RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT).get(key);
        if (type == null) {
            config.messages().send(player, "desconhecido", Placeholder.unparsed("efeito", typed));
            return 0;
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        boolean editing = isPotion(held);
        ItemStack potion = editing ? held : ItemStack.of(Material.POTION);
        PotionMeta meta = (PotionMeta) potion.getItemMeta();
        meta.addCustomEffect(new PotionEffect(type, seconds * 20, level - 1), true);
        if (!editing) {
            meta.setColor(type.getColor());
            meta.itemName(config.messages().component(player, "nome")
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        potion.setItemMeta(meta);
        if (editing) {
            player.getInventory().setItemInMainHand(potion);
        } else {
            Inventories.give(player, potion, 1);
        }
        config.messages().send(player, "adicionado",
                Placeholder.unparsed("efeito", typed),
                Placeholder.unparsed("nivel", Integer.toString(level)),
                Placeholder.unparsed("segundos", Integer.toString(seconds)));
        return Command.SINGLE_SUCCESS;
    }

    private int clear(CommandContext<CommandSourceStack> context) {
        Player player = allowedPlayer(context.getSource());
        if (player == null) {
            return 0;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        if (!isPotion(held)) {
            config().messages().send(player, "sem-pocao");
            return 0;
        }
        PotionMeta meta = (PotionMeta) held.getItemMeta();
        meta.clearCustomEffects();
        held.setItemMeta(meta);
        player.getInventory().setItemInMainHand(held);
        config().messages().send(player, "limpa");
        return Command.SINGLE_SUCCESS;
    }

    /** Potions and tipped arrows. */
    private static boolean isPotion(ItemStack item) {
        return !item.isEmpty() && item.getItemMeta() instanceof PotionMeta;
    }
}
