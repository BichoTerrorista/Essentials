package essentials.command.kit;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.kit.Durations;
import essentials.kit.Kit;
import essentials.kit.KitClaims;
import essentials.kit.KitService;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /kit <name>}. When each player claimed a kit is kept in the database. */
public final class KitCommand extends FeatureCommand {

    private final KitService kits;
    private final KitClaims claims;
    private volatile Map<String, String> words = Map.of();

    public KitCommand(JavaPlugin plugin, KitService kits, KitClaims claims) {
        super(plugin, "kit");
        this.kits = kits;
        this.claims = claims;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        String permission = yaml.getString("permissao-por-kit", "").trim();
        Map<String, String> loaded = new HashMap<>();
        ConfigurationSection section = yaml.getConfigurationSection("tempo");
        if (section != null) {
            section.getKeys(false).forEach(key -> loaded.put(key, section.getString(key, key)));
        }
        return () -> {
            this.kits.permissionPattern(permission);
            this.words = loaded;
        };
    }

    @Override
    protected String description() {
        return Language.of("Pega um kit", "Claim a kit");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            config().messages().send(player, "uso", Placeholder.unparsed("comando", config().name()));
            List<String> own = available(player);
            if (!own.isEmpty()) {
                config().messages().send(player, "disponiveis",
                        Placeholder.unparsed("kits", String.join(", ", own)));
            }
            return 0;
        }).then(Commands.argument(Language.argument("kit"), StringArgumentType.word())
                .suggests((context, builder) -> suggest(context.getSource().getSender() instanceof Player player
                        ? available(player) : this.kits.names(), builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    if (player == null) {
                        return 0;
                    }
                    return claim(player, StringArgumentType.getString(context, Language.argument("kit")));
                }));
    }

    private List<String> available(Player player) {
        return this.kits.names().stream()
                .filter(name -> this.kits.find(name).map(kit -> mayClaim(player, kit)).orElse(false))
                .toList();
    }

    private static boolean mayClaim(Player player, Kit kit) {
        return CommandConfig.allowed(player, kit.permission());
    }

    private int claim(Player player, String name) {
        CommandConfig config = config();
        Optional<Kit> found = this.kits.find(name);
        if (found.isEmpty()) {
            config.messages().send(player, "nao-encontrado", Placeholder.unparsed("nome", name));
            return 0;
        }
        Kit kit = found.get();
        var display = Placeholder.component("kit", kit.displayName());
        if (!mayClaim(player, kit)) {
            config.messages().send(player, "sem-permissao-kit", display);
            return 0;
        }
        if (kit.items().isEmpty()) {
            config.messages().send(player, "vazio", display);
            return 0;
        }

        OptionalLong claimed = this.claims.last(player, kit.name());
        long now = System.currentTimeMillis();
        if (claimed.isPresent() && claimed.getAsLong() >= kit.created()) {
            long left = claimed.getAsLong() + kit.delay() * 1000 - now;
            if (left > 0) {
                config.messages().send(player, "aguarde", display,
                        Placeholder.unparsed("tempo", Durations.format((left + 999) / 1000, this.words)));
                return 0;
            }
        }

        ItemStack[] items = kit.items().stream().map(ItemStack::clone).toArray(ItemStack[]::new);
        if (!fits(player, items)) {
            config.messages().send(player, "sem-espaco", display);
            return 0;
        }
        this.claims.record(player.getUniqueId(), kit.name(), now);
        for (ItemStack item : items) {
            player.getInventory().addItem(item.clone());
        }
        config.messages().send(player, "recebido", display, Placeholder.unparsed("nome", kit.name()));
        return Command.SINGLE_SUCCESS;
    }

    /** Tries on a copy, so that a kit is never half given. */
    private static boolean fits(Player player, ItemStack[] items) {
        Inventory trial = Bukkit.createInventory(null, 36);
        ItemStack[] storage = player.getInventory().getStorageContents();
        for (int slot = 0; slot < storage.length; slot++) {
            trial.setItem(slot, storage[slot] == null ? null : storage[slot].clone());
        }
        for (ItemStack item : items) {
            if (!trial.addItem(item.clone()).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
