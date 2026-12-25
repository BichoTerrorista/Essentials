package essentials.stack;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.slf4j.helpers.NOPLogger;

/** MockBukkit has neither items on the ground nor spawners: how those behave can only be seen on a server. */
class StackTest {

    private ServerMock server;

    @BeforeEach
    void setUp() {
        this.server = MockBukkit.mock();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private static int count(Inventory inventory, Material type) {
        return inventory.all(type).values().stream().mapToInt(ItemStack::getAmount).sum();
    }

    @Test
    void anInventoryTakesWhatFits() {
        Inventory hopper = this.server.createInventory(null, InventoryType.HOPPER);
        hopper.setItem(0, new ItemStack(Material.STONE, 64));
        hopper.setItem(1, new ItemStack(Material.STONE, 64));
        hopper.setItem(2, new ItemStack(Material.DIAMOND, 60));
        ItemStack diamond = new ItemStack(Material.DIAMOND, 64);

        assertEquals(100, ItemStackService.store(hopper, diamond, 100));
        assertEquals(160, count(hopper, Material.DIAMOND));
        assertEquals(32, ItemStackService.store(hopper, diamond, 1000));
        assertEquals(192, count(hopper, Material.DIAMOND));
        assertEquals(0, ItemStackService.store(hopper, diamond, 1000));
        assertEquals(64, diamond.getAmount());
    }

    @Test
    void aPackIsNeverLargerThanTheItemAllows() {
        Inventory hopper = this.server.createInventory(null, InventoryType.HOPPER);
        assertEquals(80, ItemStackService.store(hopper, new ItemStack(Material.ENDER_PEARL), 500));
        assertEquals(16, hopper.getItem(4).getAmount());
        hopper.clear();
        assertEquals(5, ItemStackService.store(hopper, new ItemStack(Material.DIAMOND_SWORD), 500));
        assertEquals(1, hopper.getItem(4).getAmount());
    }

    @Test
    void dropsAreMultipliedAndPackedIntoFullStacks() {
        List<ItemStack> result = DropMultiplier.multiply(List.of(
                new ItemStack(Material.ROTTEN_FLESH, 2),
                new ItemStack(Material.ROTTEN_FLESH, 1),
                new ItemStack(Material.IRON_INGOT, 1)), 30);
        assertEquals(List.of(64, 26, 30), result.stream().map(ItemStack::getAmount).toList());
    }

    @Test
    void impossibleNumbersAreReplaced() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("mobs.maximo", 0);
        yaml.set("mobs.raio", 500);
        yaml.set("itens.maximo", 64);
        yaml.set("itens.raio", -1);
        StackSettings settings = StackSettings.from(yaml, NOPLogger.NOP_LOGGER);
        assertEquals(100, settings.mobs().max());
        assertEquals(8, settings.mobs().radius());
        assertEquals(64, settings.items().max());
        assertEquals(2, settings.items().radius());
    }
}
