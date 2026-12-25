package essentials.command.compact;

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
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;

/** {@code /compactar}: turns the items of the inventory into blocks. */
public final class CompactCommand extends FeatureCommand {

    private static final Pattern FORMAT = Pattern.compile("\\s*(\\w+):(\\d{1,4})\\s*->\\s*(\\w+):(\\d{1,4})\\s*");

    /** {@code amount} of {@code input} become {@code produced} of {@code output}. */
    private record Recipe(Material input, int amount, Material output, int produced) {
    }

    private final Supplier<GeneralSettings> settings;
    private volatile List<Recipe> recipes = List.of();

    public CompactCommand(JavaPlugin plugin, Supplier<GeneralSettings> settings) {
        super(plugin, "compactar");
        this.settings = settings;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        List<Recipe> loaded = parse(yaml.getStringList("opcoes.compactar"), this.plugin.getSLF4JLogger());
        return () -> this.recipes = loaded;
    }

    private static List<Recipe> parse(List<String> entries, Logger logger) {
        List<Recipe> found = new ArrayList<>();
        for (String entry : entries) {
            Matcher matcher = FORMAT.matcher(entry);
            Recipe recipe = null;
            if (matcher.matches()) {
                Material input = Material.matchMaterial(matcher.group(1));
                Material output = Material.matchMaterial(matcher.group(3));
                int amount = Integer.parseInt(matcher.group(2));
                int produced = Integer.parseInt(matcher.group(4));
                if (input != null && output != null && input.isItem() && output.isItem()
                        && amount > 0 && produced > 0) {
                    recipe = new Recipe(input, amount, output, produced);
                }
            }
            if (recipe == null) {
                logger.warn(Language.of("comandos/compactar.yml: '{}' ignorado, o formato é 'ITEM:quantidade->RESULTADO:quantidade'.",
                    "commands/compact.yml: ignoring '{}', expected 'ITEM:amount->RESULT:amount'."), entry);
            } else {
                found.add(recipe);
            }
        }
        return List.copyOf(found);
    }

    @Override
    protected String description() {
        return Language.of("Compacta os seus itens em blocos", "Compact your items into blocks");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            boolean changed = compact(player);
            config().messages().send(player, changed ? "compactado" : "nada");
            return changed ? Command.SINGLE_SUCCESS : 0;
        });
    }

    /**
     * One step only: what this run creates is not compacted again. Renamed or otherwise changed
     * items are never consumed.
     */
    private boolean compact(Player player) {
        Map<Material, Integer> available = Inventories.countPlain(player.getInventory());

        RuleSettings rules = this.settings.get().rules();
        Map<Material, Integer> consumed = new EnumMap<>(Material.class);
        Map<Material, Integer> created = new EnumMap<>(Material.class);
        for (Recipe recipe : this.recipes) {
            int times = available.getOrDefault(recipe.input(), 0) / recipe.amount();
            if (times == 0 || forbidden(player, rules, recipe)) {
                continue;
            }
            available.merge(recipe.input(), -times * recipe.amount(), Integer::sum);
            consumed.merge(recipe.input(), times * recipe.amount(), Integer::sum);
            created.merge(recipe.output(), times * recipe.produced(), Integer::sum);
        }
        if (created.isEmpty()) {
            return false;
        }

        Inventories.removePlain(player.getInventory(), consumed);
        created.forEach((material, total) -> Inventories.give(player, ItemStack.of(material), total));
        return true;
    }

    /** Compacting must not be a way around the banned items and blocked crafts of config.yml. */
    private static boolean forbidden(Player player, RuleSettings rules, Recipe recipe) {
        boolean banned = rules.bannedItems().contains(recipe.input())
                || rules.bannedItems().contains(recipe.output());
        return banned && !player.hasPermission("essentials.banitem.bypass")
                || rules.blockedCrafts().contains(recipe.output()) && !player.hasPermission("essentials.craft.bypass");
    }
}
