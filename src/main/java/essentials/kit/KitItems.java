package essentials.kit;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.ObjectInputFilter;
import java.util.Base64;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;

/**
 * Items as the text lines of a kit file. New lines use Paper's own format, which is upgraded on new
 * game versions. The older Java serialization ("rO0AB...") used by other kit plugins is read too, and
 * so is the text format of the game ("{DataVersion:...,id:...}").
 */
final class KitItems {

    /**
     * Only what a serialized item is made of, so that a file cannot create other objects. The server
     * packages are there because the filter also checks the item and its parts once rebuilt.
     */
    private static final ObjectInputFilter ALLOWED = ObjectInputFilter.Config.createFilter(
            "maxdepth=32;maxarray=100000;java.lang.*;java.util.*;com.google.common.collect.*;"
                    + "org.bukkit.**;io.papermc.paper.**;com.destroystokyo.paper.**;!*");

    private KitItems() {
    }

    static String encode(ItemStack item) {
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    /**
     * @throws IOException              when the line is damaged
     * @throws IllegalArgumentException when it is not an item in any of the formats
     */
    // Deprecated for writing new data; still the only way to read the files made that way.
    @SuppressWarnings("deprecation")
    static ItemStack decode(String line) throws IOException {
        String text = line.trim();
        if (ItemText.matches(text)) {
            return ItemStack.deserializeBytes(ItemText.toBytes(text, Bukkit.getUnsafe().getDataVersion()));
        }
        byte[] bytes = Base64.getMimeDecoder().decode(text);
        if (bytes.length < 2 || bytes[0] != (byte) 0xAC || bytes[1] != (byte) 0xED) {
            return ItemStack.deserializeBytes(bytes);
        }
        try (BukkitObjectInputStream in = new BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
            in.setObjectInputFilter(ALLOWED);
            // Anything else in that container is left for the server to make sense of.
            return in.readObject() instanceof ItemStack item ? item : ItemStack.deserializeBytes(bytes);
        } catch (ClassNotFoundException exception) {
            throw new IOException(exception);
        }
    }
}
