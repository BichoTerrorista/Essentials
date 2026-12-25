package essentials.command.player;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /god}. The choice is kept in the player's own data, so it survives rejoining. */
public final class GodCommand extends FeatureCommand implements Listener {

    private final NamespacedKey key;

    public GodCommand(JavaPlugin plugin) {
        super(plugin, "god");
        this.key = new NamespacedKey(plugin, "god");
    }

    /** Every damage, /kill and the void included. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && player.getPersistentDataContainer().has(this.key)) {
            event.setCancelled(true);
        }
    }

    @Override
    protected String description() {
        return Language.of("Liga ou desliga a invencibilidade", "Toggle invincibility");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            boolean on = !player.getPersistentDataContainer().has(this.key);
            if (on) {
                player.getPersistentDataContainer().set(this.key, PersistentDataType.BOOLEAN, true);
                player.setFireTicks(0);
            } else {
                player.getPersistentDataContainer().remove(this.key);
            }
            config().messages().send(player, on ? "ativado" : "desativado");
            return Command.SINGLE_SUCCESS;
        });
    }
}
