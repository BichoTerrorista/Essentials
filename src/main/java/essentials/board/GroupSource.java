package essentials.board;

import essentials.config.Language;
import java.lang.reflect.Method;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.slf4j.Logger;

/** The primary group of a player: from LuckPerms, or from the permissions behind Vault, reached by reflection. */
public final class GroupSource {

    private final JavaPlugin plugin;
    private final Logger log;
    private volatile Object luckPerms;
    private volatile Method userManager;
    private volatile Method user;
    private volatile Method primary;
    private volatile Object vault;
    private volatile Method vaultPrimary;

    public GroupSource(JavaPlugin plugin) {
        this.plugin = plugin;
        this.log = plugin.getSLF4JLogger();
    }

    /** Looks for the permission plugin again; they may have been loaded after this one. */
    public void refresh() {
        this.luckPerms = null;
        this.vault = null;
        Plugin lp = this.plugin.getServer().getPluginManager().getPlugin("LuckPerms");
        if (lp != null && lp.isEnabled()) {
            try {
                ClassLoader loader = lp.getClass().getClassLoader();
                Class<?> api = Class.forName("net.luckperms.api.LuckPerms", true, loader);
                Class<?> users = Class.forName("net.luckperms.api.model.user.UserManager", true, loader);
                Class<?> model = Class.forName("net.luckperms.api.model.user.User", true, loader);
                Object instance = Class.forName("net.luckperms.api.LuckPermsProvider", true, loader)
                        .getMethod("get").invoke(null);
                this.userManager = api.getMethod("getUserManager");
                this.user = users.getMethod("getUser", UUID.class);
                this.primary = model.getMethod("getPrimaryGroup");
                this.luckPerms = instance;
                return;
            } catch (ReflectiveOperationException | LinkageError broken) {
                this.log.warn(Language.of("LuckPerms encontrado, mas não pôde ser usado: {}",
                    "LuckPerms found but could not be used: {}"), broken.toString());
            }
        }
        Plugin v = this.plugin.getServer().getPluginManager().getPlugin("Vault");
        if (v != null && v.isEnabled()) {
            try {
                Class<?> type = Class.forName(
                        "net.milkbowl.vault.permission.Permission", true, v.getClass().getClassLoader());
                var registration = this.plugin.getServer().getServicesManager().getRegistration(type);
                if (registration != null) {
                    this.vaultPrimary = type.getMethod("getPrimaryGroup", Player.class);
                    this.vault = registration.getProvider();
                }
            } catch (ReflectiveOperationException | LinkageError broken) {
                this.log.warn(Language.of("Vault encontrado, mas não pôde ser usado: {}",
                    "Vault found but could not be used: {}"), broken.toString());
            }
        }
    }

    /** The name of the group, or null when there is no permission plugin or it does not know the player. */
    public String primary(Player player) {
        try {
            Object lp = this.luckPerms;
            if (lp != null) {
                Object model = this.user.invoke(this.userManager.invoke(lp), player.getUniqueId());
                return model == null ? null : (String) this.primary.invoke(model);
            }
            Object permission = this.vault;
            if (permission != null) {
                return (String) this.vaultPrimary.invoke(permission, player);
            }
        } catch (ReflectiveOperationException | RuntimeException broken) {
            this.log.warn(Language.of("Não foi possível ler o grupo de {}: {}",
                    "Could not read the group of {}: {}"), player.getName(), broken.toString());
        }
        return null;
    }
}
