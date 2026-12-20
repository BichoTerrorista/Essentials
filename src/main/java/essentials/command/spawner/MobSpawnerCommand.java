package essentials.command.spawner;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.compat.Compat;
import essentials.config.YamlFiles;
import essentials.inventory.Inventories;
import essentials.message.MessageStyle;
import essentials.spawner.SpawnerSettings;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.profile.PlayerTextures;

/** {@code /mobspawner <player|all> <type> <amount>}, and the owner of the spawner items. */
public final class MobSpawnerCommand extends FeatureCommand {

    private static final int MAX_AMOUNT = 2304;
    /** Used by no recipe or trade and does nothing on right click. */
    private static final Material HEAD_BASE = Material.RECOVERY_COMPASS;

    /** Marks our items with the mob they place. */
    private final NamespacedKey key;
    private volatile SpawnerSettings settings;

    public MobSpawnerCommand(JavaPlugin plugin) {
        super(plugin, "mobspawner");
        this.key = new NamespacedKey(plugin, "spawner");
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        SpawnerSettings loaded = SpawnerSettings.from(YamlFiles.loadAsWritten(this.plugin, "spawner.yml"), bundled(), style);
        return () -> this.settings = loaded;
    }

    private YamlConfiguration bundled() {
        InputStream resource = Objects.requireNonNull(this.plugin.getResource("spawner.yml"), "spawner.yml");
        try (Reader reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(reader);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    public SpawnerSettings settings() {
        return Objects.requireNonNull(this.settings, "configuration not loaded");
    }

    /** The mob a spawner item of ours places; empty for every other item. */
    public Optional<EntityType> typeOf(ItemStack item) {
        if (item.isEmpty()) {
            return Optional.empty();
        }
        String type = item.getItemMeta().getPersistentDataContainer().get(this.key, PersistentDataType.STRING);
        return type == null ? Optional.empty() : SpawnerSettings.type(type);
    }

    /** One spawner item of that mob, with the texts as this player sees them. */
    public ItemStack item(Player viewer, EntityType type) {
        SpawnerSettings current = settings();
        // Servers that cannot show a custom head keep the spawner as it is.
        Optional<String> texture = current.texture(type).filter(code -> Compat.heads().supported());
        // A head that is a real head block would be drawn on the ground by the game of who places it,
        // before the server can say otherwise. So it is an item that places nothing by itself, made to
        // look like the head; the listener puts the spawner down.
        ItemStack item = ItemStack.of(texture.isPresent() ? HEAD_BASE : current.material());
        TagResolver name = Placeholder.unparsed("tipo", current.name(type));
        item.editMeta(meta -> {
            meta.displayName(plainStyle(current.item().component(viewer, "Name", name)));
            List<Component> lore = new ArrayList<>();
            current.lore().forEach(line -> lore.add(plainStyle(current.item().render(viewer, line, name))));
            meta.lore(lore);
            if (current.glow()) {
                meta.setEnchantmentGlintOverride(true);
            }
            mark(meta, type);
        });
        texture.ifPresent(code -> dressAsHead(item, code));
        return item;
    }

    private void mark(ItemMeta meta, EntityType type) {
        meta.getPersistentDataContainer().set(this.key, PersistentDataType.STRING, type.name());
    }

    private static Component plainStyle(Component text) {
        return text.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private static void dressAsHead(ItemStack item, String code) {
        // The same texture always gets the same id, so equal spawners stack.
        PlayerProfile profile = Bukkit.createProfile(UUID.nameUUIDFromBytes(code.getBytes(StandardCharsets.UTF_8)));
        PlayerTextures textures = profile.getTextures();
        try {
            textures.setSkin(URI.create("http://textures.minecraft.net/texture/" + code).toURL());
        } catch (MalformedURLException impossible) {
            throw new IllegalStateException(impossible);
        }
        profile.setTextures(textures);
        Compat.heads().dress(item, profile);
    }

    @Override
    protected String description() {
        return "Give mob spawners";
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(this::usage).then(Commands.argument("player", StringArgumentType.word())
                .suggests((context, builder) -> {
                    if ("all".startsWith(builder.getRemainingLowerCase())) {
                        builder.suggest("all");
                    }
                    return suggestPlayers(context, builder);
                })
                .executes(this::usage)
                .then(Commands.argument("type", StringArgumentType.word())
                        .suggests((context, builder) -> suggest(
                                Arrays.stream(EntityType.values())
                                        .filter(SpawnerSettings::spawnable)
                                        .map(type -> type.name().toLowerCase(Locale.ROOT))
                                        .toList(),
                                builder))
                        .executes(this::usage)
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, MAX_AMOUNT))
                                .executes(this::give))));
    }

    private int usage(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig current = config();
        String message = CommandConfig.allowed(sender, current.usePermission()) ? "uso" : "sem-permissao";
        current.messages().send(sender, message, Placeholder.unparsed("comando", current.name()));
        return 0;
    }

    private int give(CommandContext<CommandSourceStack> context) {
        CommandSender sender = context.getSource().getSender();
        CommandConfig current = config();
        if (!CommandConfig.allowed(sender, current.usePermission())) {
            current.messages().send(sender, "sem-permissao");
            return 0;
        }
        String typed = StringArgumentType.getString(context, "type");
        Optional<EntityType> type = settings().find(typed);
        if (type.isEmpty()) {
            current.messages().send(sender, "tipo-invalido", Placeholder.unparsed("tipo", typed));
            return 0;
        }
        String name = StringArgumentType.getString(context, "player");
        boolean everyone = name.equalsIgnoreCase("all");
        Player one = everyone ? null : visiblePlayer(sender, name);
        if (!everyone && one == null) {
            current.messages().send(sender, "jogador-offline", Placeholder.unparsed("player", name));
            return 0;
        }
        int amount = IntegerArgumentType.getInteger(context, "amount");
        TagResolver details = TagResolver.resolver(
                Placeholder.unparsed("quantidade", Integer.toString(amount)),
                Placeholder.unparsed("tipo", settings().name(type.get())),
                Placeholder.unparsed("player", everyone ? "all" : one.getName()));
        for (Player target : everyone ? List.copyOf(Bukkit.getOnlinePlayers()) : List.of(one)) {
            target.getScheduler().run(this.plugin, task -> {
                Inventories.give(target, item(target, type.get()), amount);
                current.messages().send(target, "recebido", details);
            }, () -> { });
        }
        current.messages().send(sender, everyone ? "entregue-todos" : "entregue", details);
        return Command.SINGLE_SUCCESS;
    }
}