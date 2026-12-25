package essentials.command.item;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.listener.EnchantLevelListener;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.Locale;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /enchant <enchantment> <level>}: any enchantment on any item. */
public final class EnchantCommand extends FeatureCommand {

    private final EnchantLevelListener levels;

    public EnchantCommand(JavaPlugin plugin, EnchantLevelListener levels) {
        super(plugin, "enchant");
        this.levels = levels;
    }

    @Override
    protected String description() {
        return Language.of("Encanta o item da sua mão", "Enchant the item in your hand");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> usage(context.getSource().getSender()))
                .then(Commands.argument(Language.argument("enchantment"), StringArgumentType.word())
                        .suggests((context, builder) -> suggest(
                                RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).stream()
                                        .map(enchantment -> enchantment.getKey())
                                        .filter(key -> key.getNamespace().equals(NamespacedKey.MINECRAFT))
                                        .map(NamespacedKey::getKey)
                                        .toList(),
                                builder))
                        .executes(context -> usage(context.getSource().getSender()))
                        // 255 is the highest level the game can store.
                        .then(Commands.argument(Language.argument("level"), IntegerArgumentType.integer(1, 255))
                                .executes(context -> {
                                    Player player = allowedPlayer(context.getSource());
                                    if (player == null) {
                                        return 0;
                                    }
                                    return enchant(player,
                                            StringArgumentType.getString(context, Language.argument("enchantment")),
                                            IntegerArgumentType.getInteger(context, Language.argument("level")));
                                })));
    }

    private int usage(CommandSender sender) {
        CommandConfig config = config();
        String key = CommandConfig.allowed(sender, config.usePermission()) ? "uso" : "sem-permissao";
        config.messages().send(sender, key, Placeholder.unparsed("comando", config.name()));
        return 0;
    }

    private int enchant(Player player, String name, int level) {
        NamespacedKey key = NamespacedKey.minecraft(name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_.-]", ""));
        Enchantment enchantment = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(key);
        if (enchantment == null) {
            config().messages().send(player, "desconhecido", Placeholder.unparsed("encantamento", name));
            return 0;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.isEmpty()) {
            config().messages().send(player, "sem-item");
            return 0;
        }
        // Books keep what they teach apart from what enchants the book itself.
        if (item.getItemMeta() instanceof EnchantmentStorageMeta book) {
            book.addStoredEnchant(enchantment, level, true);
            item.setItemMeta(book);
        } else {
            item.addUnsafeEnchantment(enchantment, level);
        }
        this.levels.update(item);
        player.getInventory().setItemInMainHand(item);
        config().messages().send(player, "encantado",
                Placeholder.unparsed("encantamento", key.getKey()),
                Placeholder.unparsed("level", Integer.toString(level)));
        return Command.SINGLE_SUCCESS;
    }
}
