package essentials.compat;

import com.destroystokyo.paper.profile.PlayerProfile;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * What changed between Minecraft 1.21 and the newest version.
 *
 * <p>The plugin is compiled against the 1.21 API, so it cannot even name what came later. Each thing that came later
 * has two versions here: the modern one lives in the {@code modern} source set (compiled against the newest API) and is
 * loaded only when the server has the class it needs; the other is a plain fallback. The choice is made once, on
 * startup: afterwards a call is a normal interface call.
 */
public final class Compat {

    /** The crafting table and the anvil, opened from anywhere. */
    public interface Menus {
        void crafting(Player player);

        void anvil(Player player);
    }

    /** The game rules the plugin sets. */
    public interface Rules {
        void apply(World world, boolean immediateRespawn, boolean advanceTime);
    }

    /** The custom model data of an item as text, empty when it has none. */
    public interface ModelData {
        String of(ItemMeta meta);
    }

    /** Whether an item can be worn in a slot. */
    public interface Wearables {
        boolean fits(ItemStack item, EquipmentSlot slot);
    }

    /** Gives an item the look of a head with a skin. */
    public interface Heads {
        /** Whether this server can do it; when not, the item stays as it is. */
        boolean supported();

        void dress(ItemStack item, PlayerProfile profile);
    }

    private static final Menus MENUS = pick(exists("org.bukkit.inventory.view.builder.LocationInventoryViewBuilder"), "MenusModern", Menus.class, new OldMenus());
    private static final Rules RULES = pick(exists("org.bukkit.GameRules"), "RulesModern", Rules.class, new OldRules());
    private static final ModelData MODEL_DATA = pick(hasMethod("org.bukkit.inventory.meta.ItemMeta", "hasCustomModelDataComponent"),
            "ModelDataModern", ModelData.class, new OldModelData());
    private static final Wearables WEARABLES = pick(exists("io.papermc.paper.datacomponent.item.Equippable"),
            "WearablesModern", Wearables.class, new OldWearables());
    private static final Heads HEADS = pick(exists("io.papermc.paper.datacomponent.item.ResolvableProfile"),
            "HeadsModern", Heads.class, new OldHeads());

    private static final Attribute MAX_HEALTH = attribute("max_health", "generic.max_health");

    private Compat() {
    }

    public static Menus menus() {
        return MENUS;
    }

    public static Rules rules() {
        return RULES;
    }

    public static ModelData modelData() {
        return MODEL_DATA;
    }

    public static Wearables wearables() {
        return WEARABLES;
    }

    public static Heads heads() {
        return HEADS;
    }

    /** The name of an item as the game shows it: the one given by the player, else the one of its kind. */
    public static Component itemName(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            return meta.displayName();
        }
        if (meta != null && meta.hasItemName()) {
            return meta.itemName();
        }
        return Component.translatable(item.translationKey());
    }

    /** The most health the player can have; the attribute was renamed in 1.21.3. */
    public static double maxHealth(Player player) {
        Attribute attribute = MAX_HEALTH;
        AttributeInstance max = attribute == null ? null : player.getAttribute(attribute);
        return max == null ? 20 : max.getValue();
    }

    /**
     * Lets people in over the player limit when "slots" is on. New servers ask the plugin in an event made for it;
     * older ones only have the login event.
     */
    public static Listener fullServer(BooleanSupplier enabled) {
        if (exists("io.papermc.paper.event.player.PlayerServerFullCheckEvent")) {
            return create("FullCheckModern", Listener.class, new Class<?>[] {BooleanSupplier.class}, enabled);
        }
        return new OldFullServer(enabled);
    }

    private static Attribute attribute(String... keys) {
        for (String key : keys) {
            Attribute found = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(key));
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    private static boolean exists(String name) {
        try {
            Class.forName(name, false, Compat.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError missing) {
            return false;
        }
    }

    private static boolean hasMethod(String type, String name) {
        try {
            return Arrays.stream(Class.forName(type, false, Compat.class.getClassLoader()).getMethods())
                    .anyMatch(method -> method.getName().equals(name));
        } catch (ClassNotFoundException | LinkageError missing) {
            return false;
        }
    }

    private static <T> T pick(boolean available, String modern, Class<T> type, T fallback) {
        if (!available) {
            return fallback;
        }
        try {
            return create(modern, type, new Class<?>[0]);
        } catch (IllegalStateException broken) {
            // The class is there, but not the way the modern code was written for: the old way still works.
            return fallback;
        }
    }

    private static <T> T create(String modern, Class<T> type, Class<?>[] parameters, Object... arguments) {
        try {
            return type.cast(Class.forName("essentials.compat.modern." + modern)
                    .getDeclaredConstructor(parameters).newInstance(arguments));
        } catch (ReflectiveOperationException | LinkageError exception) {
            throw new IllegalStateException("Could not load " + modern, exception);
        }
    }

    // Before the menu types (1.21.3 and older).
    private static final class OldMenus implements Menus {

        @Override
        public void crafting(Player player) {
            player.openWorkbench(null, true);
        }

        @Override
        public void anvil(Player player) {
            player.openInventory(Bukkit.createInventory(player, InventoryType.ANVIL));
        }
    }

    // Before 26.1 the rules were constants of GameRule, named like the commands.
    private static final class OldRules implements Rules {

        @Override
        public void apply(World world, boolean immediateRespawn, boolean advanceTime) {
            world.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, immediateRespawn);
            world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, advanceTime);
        }
    }

    // Before the custom model data got its own component (1.21.3 and older): a single number.
    private static final class OldModelData implements ModelData {

        @Override
        public String of(ItemMeta meta) {
            return meta.hasCustomModelData() ? Integer.toString(meta.getCustomModelData()) : "";
        }
    }

    private static final class OldHeads implements Heads {

        @Override
        public boolean supported() {
            return false;
        }

        @Override
        public void dress(ItemStack item, PlayerProfile profile) {
            // Nothing to do: the item data of those versions cannot show a head on another item.
        }
    }

    private static final class OldWearables implements Wearables {

        @Override
        public boolean fits(ItemStack item, EquipmentSlot slot) {
            return item.getType().getEquipmentSlot() == slot;
        }
    }

    private static final class OldFullServer implements Listener {

        private final BooleanSupplier enabled;

        private OldFullServer(BooleanSupplier enabled) {
            this.enabled = enabled;
        }

        @EventHandler(priority = EventPriority.HIGH)
        public void onLogin(PlayerLoginEvent event) {
            if (event.getResult() == PlayerLoginEvent.Result.KICK_FULL && this.enabled.getAsBoolean()) {
                event.allow();
            }
        }
    }
}