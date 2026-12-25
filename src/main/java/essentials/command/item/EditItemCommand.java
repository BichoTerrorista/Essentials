package essentials.command.item;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.listener.EnchantLevelListener;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /editaritem}: changes the item in the main hand. */
public final class EditItemCommand extends FeatureCommand {

    /** In the order of the help list. Each one is a section of the YAML file. */
    private static final List<String> ACTIONS = List.of("renomear", "brilho", "adicionarlore", "removerlore",
            "inquebravel", "quantia", "esconderatributos", "adicionarflag", "removerflag");

    /** Colors only: what players type is never read as MiniMessage, so it cannot carry click actions. */
    private static final LegacyComponentSerializer COLORS =
            LegacyComponentSerializer.builder().character('&').hexColors().build();

    private final NamespacedKey forgedLines;
    private volatile Map<String, CommandConfig> actions = Map.of();

    private final EnchantLevelListener levels;

    public EditItemCommand(JavaPlugin plugin, EnchantLevelListener levels) {
        super(plugin, "editaritem");
        this.levels = levels;
        // Written by the anvil signature; stale once the lore is edited by hand.
        this.forgedLines = new NamespacedKey(plugin, "forjado_linhas");
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        Map<String, CommandConfig> loaded = new LinkedHashMap<>();
        ACTIONS.forEach(action -> loaded.put(action, section(yaml, action, style)));
        return () -> this.actions = loaded;
    }

    @Override
    protected String description() {
        return Language.of("Edita o item da sua mão", "Edit the item in your hand");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(this::help);

        action(root, "renomear", node -> node
                .executes(context -> usage(context, "renomear"))
                .then(Commands.argument(Language.argument("text"), StringArgumentType.greedyString())
                        .executes(context -> edit(context, "renomear", (player, item, config) -> {
                            change(item, meta -> meta.displayName(text(context)));
                            config.messages().send(player, "feito");
                        }))));

        action(root, "brilho", node -> node
                .executes(context -> edit(context, "brilho", (player, item, config) -> {
                    ItemMeta meta = item.getItemMeta();
                    boolean on = !(meta.hasEnchantmentGlintOverride() && meta.getEnchantmentGlintOverride());
                    meta.setEnchantmentGlintOverride(on ? true : null);
                    item.setItemMeta(meta);
                    config.messages().send(player, on ? "ativado" : "desativado");
                })));

        action(root, "adicionarlore", node -> node
                .executes(context -> usage(context, "adicionarlore"))
                .then(Commands.argument(Language.argument("text"), StringArgumentType.greedyString())
                        .executes(context -> edit(context, "adicionarlore", (player, item, config) -> {
                            change(item, meta -> {
                                List<Component> lore = lore(meta);
                                lore.add(text(context));
                                meta.lore(lore);
                                meta.getPersistentDataContainer().remove(this.forgedLines);
                            });
                            config.messages().send(player, "feito");
                        }))));

        action(root, "removerlore", node -> node
                .executes(context -> edit(context, "removerlore", (player, item, config) -> {
                    if (lore(item.getItemMeta()).isEmpty()) {
                        config.messages().send(player, "sem-lore");
                        return;
                    }
                    change(item, meta -> {
                        meta.lore(null);
                        meta.getPersistentDataContainer().remove(this.forgedLines);
                    });
                    config.messages().send(player, "feito");
                }))
                .then(Commands.argument(Language.argument("line"), IntegerArgumentType.integer(1))
                        .executes(context -> edit(context, "removerlore", (player, item, config) -> {
                            int line = IntegerArgumentType.getInteger(context, Language.argument("line"));
                            List<Component> lore = lore(item.getItemMeta());
                            if (line > lore.size()) {
                                config.messages().send(player, "sem-lore");
                                return;
                            }
                            lore.remove(line - 1);
                            change(item, meta -> {
                                meta.lore(lore);
                                meta.getPersistentDataContainer().remove(this.forgedLines);
                            });
                            config.messages().send(player, "linha-removida",
                                    Placeholder.unparsed("linha", Integer.toString(line)));
                        }))));

        action(root, "inquebravel", node -> node
                .executes(context -> edit(context, "inquebravel", (player, item, config) -> {
                    boolean on = !item.getItemMeta().isUnbreakable();
                    change(item, meta -> meta.setUnbreakable(on));
                    config.messages().send(player, on ? "ativado" : "desativado");
                })));

        action(root, "quantia", node -> node
                .executes(context -> usage(context, "quantia"))
                .then(Commands.argument(Language.argument("amount"), IntegerArgumentType.integer(1))
                        .executes(context -> edit(context, "quantia", (player, item, config) -> {
                            int amount = IntegerArgumentType.getInteger(context, Language.argument("amount"));
                            if (amount > item.getMaxStackSize()) {
                                config.messages().send(player, "invalida", Placeholder.unparsed(
                                        "maximo", Integer.toString(item.getMaxStackSize())));
                                return;
                            }
                            item.setAmount(amount);
                            config.messages().send(player, "feito",
                                    Placeholder.unparsed("quantia", Integer.toString(amount)));
                        }))));

        action(root, "esconderatributos", node -> node
                .executes(context -> edit(context, "esconderatributos", (player, item, config) -> {
                    boolean on = !item.getItemMeta().hasItemFlag(ItemFlag.HIDE_ATTRIBUTES);
                    change(item, meta -> {
                        if (on) {
                            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                        } else {
                            meta.removeItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                        }
                    });
                    config.messages().send(player, on ? "ativado" : "desativado");
                })));

        flagAction(root, "adicionarflag", true);
        flagAction(root, "removerflag", false);
    }

    private void flagAction(LiteralArgumentBuilder<CommandSourceStack> root, String action, boolean add) {
        List<String> names = Arrays.stream(ItemFlag.values()).map(Enum::name).toList();
        action(root, action, node -> node
                .executes(context -> usage(context, action))
                .then(Commands.argument(Language.argument("flag"), StringArgumentType.word())
                        .suggests((context, builder) -> suggest(names, builder))
                        .executes(context -> edit(context, action, (player, item, config) -> {
                            String typed = StringArgumentType.getString(context, Language.argument("flag")).toUpperCase(Locale.ROOT);
                            if (!names.contains(typed)) {
                                config.messages().send(player, "invalida", Placeholder.unparsed("flag", typed));
                                return;
                            }
                            ItemFlag flag = ItemFlag.valueOf(typed);
                            change(item, meta -> {
                                if (add) {
                                    meta.addItemFlags(flag);
                                } else {
                                    meta.removeItemFlags(flag);
                                }
                            });
                            config.messages().send(player, "feito", Placeholder.unparsed("flag", typed));
                        }))));
    }

    /** The literals of a subcommand: its word and aliases are read once, like the command names. */
    private void action(LiteralArgumentBuilder<CommandSourceStack> root,
            String action, Consumer<LiteralArgumentBuilder<CommandSourceStack>> body) {
        List<String> words = new ArrayList<>(this.actions.get(action).aliases());
        words.addFirst(this.actions.get(action).name());
        for (String word : words) {
            LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal(word)
                    .requires(source -> this.actions.get(action).enabled());
            body.accept(node);
            root.then(node);
        }
    }

    private int help(CommandContext<CommandSourceStack> context) {
        Player player = allowedPlayer(context.getSource());
        if (player == null) {
            return 0;
        }
        config().messages().send(player, "titulo");
        this.actions.values().stream()
                .filter(action -> action.enabled() && CommandConfig.allowed(player, action.usePermission()))
                .forEach(action -> action.messages().send(player, "ajuda", command()));
        return Command.SINGLE_SUCCESS;
    }

    private TagResolver command() {
        return Placeholder.unparsed("comando", config().name());
    }

    private int usage(CommandContext<CommandSourceStack> context, String action) {
        Player player = permitted(context, action);
        if (player != null) {
            this.actions.get(action).messages().send(player, "uso", command());
        }
        return 0;
    }

    private Player permitted(CommandContext<CommandSourceStack> context, String action) {
        Player player = allowedPlayer(context.getSource());
        if (player == null) {
            return null;
        }
        CommandConfig config = this.actions.get(action);
        if (!CommandConfig.allowed(player, config.usePermission())) {
            config.messages().send(player, "sem-permissao");
            return null;
        }
        return player;
    }

    @FunctionalInterface
    private interface Edit {
        void apply(Player player, ItemStack item, CommandConfig config);
    }

    /** Checks permission and the held item, then puts the edited item back in the hand. */
    private int edit(CommandContext<CommandSourceStack> context, String action, Edit edit) {
        Player player = permitted(context, action);
        if (player == null) {
            return 0;
        }
        ItemStack item = player.getInventory().getItemInMainHand();
        if (item.isEmpty()) {
            config().messages().send(player, "sem-item");
            return 0;
        }
        // Out of the way while editing, so that lore line numbers count only what was written.
        this.levels.clear(item);
        edit.apply(player, item, this.actions.get(action));
        this.levels.update(item);
        player.getInventory().setItemInMainHand(item);
        return Command.SINGLE_SUCCESS;
    }

    private static void change(ItemStack item, Consumer<ItemMeta> change) {
        ItemMeta meta = item.getItemMeta();
        change.accept(meta);
        item.setItemMeta(meta);
    }

    private static List<Component> lore(ItemMeta meta) {
        List<Component> lore = meta.lore();
        return lore == null ? new ArrayList<>() : new ArrayList<>(lore);
    }

    /** The typed text with its colors, without the italics the game adds to custom names. */
    private static Component text(CommandContext<CommandSourceStack> context) {
        return COLORS.deserialize(StringArgumentType.getString(context, Language.argument("text")))
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
