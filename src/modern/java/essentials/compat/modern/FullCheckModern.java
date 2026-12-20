package essentials.compat.modern;

import io.papermc.paper.event.player.PlayerServerFullCheckEvent;
import java.util.function.BooleanSupplier;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public final class FullCheckModern implements Listener {

    private final BooleanSupplier enabled;

    public FullCheckModern(BooleanSupplier enabled) {
        this.enabled = enabled;
    }

    @EventHandler
    public void onFullCheck(PlayerServerFullCheckEvent event) {
        if (this.enabled.getAsBoolean()) {
            event.allow(true);
        }
    }
}