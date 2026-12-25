package essentials.listener;

import essentials.command.spawner.MobSpawnerCommand;
import essentials.config.GeneralSettings;
import essentials.spawner.SpawnerSettings;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.BoundingBox;

/** Placing our spawner items and getting spawners back with Silk Touch. */
public final class SpawnerListener implements Listener {

    private final Plugin plugin;
    private final MobSpawnerCommand spawners;
    private final Supplier<GeneralSettings> settings;

    public SpawnerListener(Plugin plugin, MobSpawnerCommand spawners, Supplier<GeneralSettings> settings) {
        this.plugin = plugin;
        this.spawners = spawners;
        this.settings = settings;
    }

    /** Spawner items that look like heads are not blocks: the click on the ground is ours to handle. */
    // Late, so that protection plugins have had their say. Not ignoreCancelled: the event counts as cancelled when only the block click was denied.
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onUse(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        Block clicked = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || item == null || clicked == null
                || item.getType().isBlock() || !this.spawners.config().enabled()
                || event.useItemInHand() == Event.Result.DENY
                || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        Optional<EntityType> type = this.spawners.typeOf(item);
        // Without sneaking, a chest or a door opens, as with any block in the hand.
        if (type.isEmpty() || !event.getPlayer().isSneaking() && opens(clicked)) {
            return;
        }
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
        place(event.getPlayer(), event.getHand(), clicked, event.getBlockFace(), type.get());
    }

    private static boolean opens(Block block) {
        Material type = block.getType();
        return block.getState() instanceof InventoryHolder
                || Tag.DOORS.isTagged(type) || Tag.TRAPDOORS.isTagged(type) || Tag.FENCE_GATES.isTagged(type)
                || Tag.BUTTONS.isTagged(type) || Tag.BEDS.isTagged(type) || Tag.ANVIL.isTagged(type)
                || type == Material.LEVER || type == Material.CRAFTING_TABLE
                || type == Material.ENCHANTING_TABLE || type == Material.ENDER_CHEST;
    }

    /** Places the spawner with the checks the game makes for a block, and asks the other plugins. */
    private void place(Player player, EquipmentSlot hand, Block clicked, BlockFace face, EntityType type) {
        Block target = clicked.isReplaceable() ? clicked : clicked.getRelative(face);
        World world = target.getWorld();
        GameMode mode = player.getGameMode();
        if (mode == GameMode.ADVENTURE || mode == GameMode.SPECTATOR
                || target.getY() < world.getMinHeight() || target.getY() >= world.getMaxHeight()
                || !target.isReplaceable()
                || !world.getWorldBorder().isInside(target.getLocation())
                || !world.getNearbyEntities(BoundingBox.of(target), LivingEntity.class::isInstance).isEmpty()) {
            return;
        }
        ItemStack item = player.getInventory().getItem(hand);
        BlockState before = target.getState();
        transform(target, type);
        BlockPlaceEvent placed = new BlockPlaceEvent(target, before, clicked, item.clone(), player, true, hand);
        if (!placed.callEvent() || !placed.canBuild()) {
            before.update(true, false);
            return;
        }
        if (mode != GameMode.CREATIVE) {
            item.setAmount(item.getAmount() - 1);
        }
        player.swingHand(hand);
        world.playSound(target.getLocation().toCenterLocation(), Sound.BLOCK_METAL_PLACE, SoundCategory.BLOCKS, 1, 0.8f);
        resendLater(target);
    }

    /** Spawner items that are blocks, and heads given by the previous version. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        // An item that is no block was placed by onUse, which already did everything.
        if (!this.spawners.config().enabled() || !event.getItemInHand().getType().isBlock()) {
            return;
        }
        this.spawners.typeOf(event.getItemInHand()).ifPresent(type -> {
            Block block = event.getBlockPlaced();
            Material placed = block.getType();
            // One tick later: the game of who placed a head still expects a head there, and throws
            // away the mob sent along with the change, showing an empty spawner.
            Bukkit.getRegionScheduler().runDelayed(this.plugin, block.getLocation(), task -> {
                if (block.getType() == placed) {
                    transform(block, type);
                    resendLater(block);
                }
            }, 1);
        });
    }

    private static void transform(Block block, EntityType type) {
        block.setType(Material.SPAWNER, false);
        if (block.getState() instanceof CreatureSpawner spawner) {
            spawner.setSpawnedType(type);
            spawner.update(true, false);
        }
    }

    /** Sends the spawner once more, for a game that missed the mob the first time. */
    private void resendLater(Block block) {
        Bukkit.getRegionScheduler().runDelayed(this.plugin, block.getLocation(), task -> {
            if (block.getState() instanceof CreatureSpawner spawner) {
                spawner.update(true, false);
            }
        }, 10);
    }

    /** Silk Touch always drops the spawner on the ground; sistemas/spawner.yml ("chances") may make that a matter of chance. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (!this.spawners.config().enabled()) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.getInventory().getItemInMainHand().containsEnchantment(Enchantment.SILK_TOUCH)
                || !(event.getBlock().getState() instanceof CreatureSpawner spawner)) {
            return;
        }
        EntityType type = spawner.getSpawnedType();
        if (type == null) {
            return;
        }
        // Experience as well as the spawner would reward placing and breaking it over and over.
        event.setExpToDrop(0);
        Block block = event.getBlock();
        if (!this.spawners.settings().chanceOnBreak()) {
            drop(block, this.spawners.item(player, type));
            return;
        }
        this.spawners.settings().chance(player).ifPresent(chance -> roll(player, block, type, chance));
    }

    private static void drop(Block block, ItemStack item) {
        block.getWorld().dropItemNaturally(block.getLocation().toCenterLocation(), item);
    }

    private void roll(Player player, Block block, EntityType type, SpawnerSettings.Chance chance) {
        if (ThreadLocalRandom.current().nextDouble(100) < chance.percent()) {
            drop(block, this.spawners.item(player, type));
            chance.messages().send(player, "sucesso");
        } else {
            chance.messages().send(player, "erro");
        }
    }
}
