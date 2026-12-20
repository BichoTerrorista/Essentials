package essentials.hook;

import org.bukkit.OfflinePlayer;

/** The money of the server's economy. */
public interface Money {

    double balance(OfflinePlayer player);

    /** @return false when the economy refused */
    boolean withdraw(OfflinePlayer player, double amount);
}
