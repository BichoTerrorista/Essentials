package essentials.hook;

import essentials.config.Language;
import java.lang.reflect.InvocationTargetException;
import java.util.Optional;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

/** The economy behind Vault, reached without compiling against it. */
public final class VaultHook {

    private VaultHook() {
    }

    /** Looked up each time: the economy plugin may register after this one starts. */
    public static Optional<Money> find(Server server) {
        Plugin vault = server.getPluginManager().getPlugin("Vault");
        if (vault == null || !vault.isEnabled()) {
            return Optional.empty();
        }
        try {
            Class<?> economy = Class.forName(
                    "net.milkbowl.vault.economy.Economy", true, vault.getClass().getClassLoader());
            RegisteredServiceProvider<?> registration = server.getServicesManager().getRegistration(economy);
            return registration == null ? Optional.empty() : Optional.of(money(economy, registration.getProvider()));
        } catch (ClassNotFoundException absent) {
            return Optional.empty();
        }
    }

    private static Money money(Class<?> economy, Object provider) {
        return new Money() {
            @Override
            public double balance(OfflinePlayer player) {
                try {
                    return (double) economy.getMethod("getBalance", OfflinePlayer.class).invoke(provider, player);
                } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException broken) {
                    throw new IllegalStateException(Language.of("O Vault não respondeu o saldo",
                    "Vault balance failed"), broken);
                }
            }

            @Override
            public boolean withdraw(OfflinePlayer player, double amount) {
                try {
                    Object response = economy.getMethod("withdrawPlayer", OfflinePlayer.class, double.class)
                            .invoke(provider, player, amount);
                    return (boolean) response.getClass().getMethod("transactionSuccess").invoke(response);
                } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException broken) {
                    throw new IllegalStateException(Language.of("O Vault não conseguiu retirar o dinheiro",
                    "Vault withdraw failed"), broken);
                }
            }
        };
    }
}
