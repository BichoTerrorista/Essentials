package essentials.command.place;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.place.Place;
import essentials.place.PlaceService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /setspawn}, {@code /setloja} and the VIP ones: the place becomes where the player stands and looks. */
public final class SetPlaceCommand extends FeatureCommand {

    private final PlaceService places;
    private final Place place;
    private final String description;
    /** Message sent when it is done. */
    private final String done;

    private SetPlaceCommand(JavaPlugin plugin, PlaceService places, Place place, String file, String section,
            String description, String done) {
        super(plugin, file, section);
        this.places = places;
        this.place = place;
        this.description = description;
        this.done = done;
    }

    public static SetPlaceCommand spawn(JavaPlugin plugin, PlaceService places) {
        return new SetPlaceCommand(plugin, places, Place.SPAWN, "spawn", "setspawn",
                Language.of("Define o spawn", "Set the spawn"), "spawn-definido");
    }

    public static SetPlaceCommand vipSpawn(JavaPlugin plugin, PlaceService places) {
        return new SetPlaceCommand(plugin, places, Place.VIP_SPAWN, "spawn", "setspawnvip",
                Language.of("Define o spawn VIP", "Set the VIP spawn"), "spawn-definido");
    }

    public static SetPlaceCommand shop(JavaPlugin plugin, PlaceService places) {
        return new SetPlaceCommand(plugin, places, Place.SHOP, "loja", "setloja",
                Language.of("Define a loja", "Set the shop"), "loja-definida");
    }

    public static SetPlaceCommand vipShop(JavaPlugin plugin, PlaceService places) {
        return new SetPlaceCommand(plugin, places, Place.VIP_SHOP, "loja", "setlojavip",
                Language.of("Define a loja VIP", "Set the VIP shop"), "loja-definida");
    }

    @Override
    protected String description() {
        return this.description;
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            this.places.set(this.place, player.getLocation());
            config().messages().send(player, this.done);
            return Command.SINGLE_SUCCESS;
        });
    }
}
