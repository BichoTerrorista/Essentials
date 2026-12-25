package essentials.command.smelt;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.GeneralSettings;
import essentials.config.Language;
import essentials.config.RuleSettings;
import essentials.inventory.Inventories;
import essentials.message.MessageStyle;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /derreter}: smelts the inventory with the furnace recipes of the server. */
public final class SmeltCommand extends FeatureCommand {

    private static final List<Material> FUELS = List.of(Material.COAL, Material.CHARCOAL);

    private record Options(boolean needsCoal, int perCoal, Set<Material> ignored) {
    }

    private final Supplier<GeneralSettings> settings;
    private volatile Options options = new Options(true, 8, Set.of());
    /** Filled on first use, because data packs can change the recipes; emptied on reload. */
    private volatile List<FurnaceRecipe> recipes;

    public SmeltCommand(JavaPlugin plugin, Supplier<GeneralSettings> settings) {
        super(plugin, "derreter");
        this.settings = settings;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        Options loaded = new Options(
                yaml.getBoolean("precisa-carvao"),
                Math.max(1, yaml.getInt("itens-por-carvao")),
                RuleSettings.materials(yaml.getStringList("ignorar"), Language.of("comandos/derreter.yml, ignorar", "commands/smelt.yml, ignored"),
                        this.plugin.getSLF4JLogger()));
        return () -> {
            this.options = loaded;
            this.recipes = null;
        };
    }

    @Override
    protected String description() {
        return Language.of("Derrete os seus itens", "Smelt your items");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            return player == null ? 0 : smelt(player);
        });
    }

    private int smelt(Player player) {
        Options current = this.options;
        RuleSettings rules = this.settings.get().rules();
        Map<Material, Integer> available = Inventories.countPlain(player.getInventory());

        int coal = FUELS.stream().mapToInt(fuel -> available.getOrDefault(fuel, 0)).sum();
        long capacity = current.needsCoal() ? (long) coal * current.perCoal() : Long.MAX_VALUE;

        Map<Material, Integer> consumed = new EnumMap<>(Material.class);
        List<ItemStack> results = new ArrayList<>();
        List<Integer> totals = new ArrayList<>();
        int smelted = 0;
        boolean smeltable = false;
        for (var entry : available.entrySet()) {
            Material input = entry.getKey();
            // Equipment would be turned into nuggets; nobody wants that from a bulk command.
            if (input.getMaxDurability() > 0 || current.ignored().contains(input)) {
                continue;
            }
            ItemStack result = resultOf(input);
            if (result == null || forbidden(player, rules, input, result.getType())) {
                continue;
            }
            smeltable = true;
            int amount = (int) Math.min(entry.getValue(), capacity - smelted);
            if (amount <= 0) {
                break;
            }
            smelted += amount;
            consumed.put(input, amount);
            results.add(result);
            totals.add(amount * result.getAmount());
        }

        if (smelted == 0) {
            config().messages().send(player, smeltable ? "sem-carvao" : "nada");
            return 0;
        }
        if (current.needsCoal()) {
            int needed = (smelted + current.perCoal() - 1) / current.perCoal();
            for (Material fuel : FUELS) {
                int used = Math.min(needed, available.getOrDefault(fuel, 0));
                if (used > 0) {
                    consumed.merge(fuel, used, Integer::sum);
                    needed -= used;
                }
            }
        }

        Inventories.removePlain(player.getInventory(), consumed);
        for (int i = 0; i < results.size(); i++) {
            Inventories.give(player, results.get(i), totals.get(i));
        }
        config().messages().send(player, "derretido",
                Placeholder.unparsed("quantidade", Integer.toString(smelted)));
        return Command.SINGLE_SUCCESS;
    }

    private ItemStack resultOf(Material input) {
        List<FurnaceRecipe> known = this.recipes;
        if (known == null) {
            known = new ArrayList<>();
            for (var iterator = Bukkit.recipeIterator(); iterator.hasNext(); ) {
                Recipe recipe = iterator.next();
                if (recipe instanceof FurnaceRecipe furnace) {
                    known.add(furnace);
                }
            }
            this.recipes = known;
        }
        ItemStack probe = ItemStack.of(input);
        for (FurnaceRecipe recipe : known) {
            if (recipe.getInputChoice().test(probe)) {
                return recipe.getResult();
            }
        }
        return null;
    }

    private static boolean forbidden(Player player, RuleSettings rules, Material input, Material output) {
        boolean banned = rules.bannedItems().contains(input) || rules.bannedItems().contains(output);
        return banned && !player.hasPermission("essentials.banitem.bypass")
                || rules.blockedCrafts().contains(output) && !player.hasPermission("essentials.craft.bypass");
    }
}
