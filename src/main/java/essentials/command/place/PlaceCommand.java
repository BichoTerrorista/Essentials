package essentials.command.place;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.message.MessageStyle;
import essentials.place.Place;
import essentials.place.PlaceService;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Optional;
import java.util.function.Function;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /spawn}, {@code /loja} and {@code /vip}: takes the player to a place that was set. */
public final class PlaceCommand extends FeatureCommand {

    private final PlaceService places;
    private final Function<Player, Place> target;
    private final String description;
    /** Message sent when the place was not set. */
    private final String missing;
    private final boolean spawn;

    private PlaceCommand(JavaPlugin plugin, PlaceService places, Function<Player, Place> target, String file,
            String section, String description, String missing) {
        super(plugin, file, section);
        this.places = places;
        this.target = target;
        this.description = description;
        this.missing = missing;
        this.spawn = file.equals("spawn");
    }

    public static PlaceCommand spawn(JavaPlugin plugin, PlaceService places) {
        return new PlaceCommand(plugin, places, places::spawnOf, "spawn", "spawn",
                Language.of("Vai até o spawn", "Teleport to the spawn"), "spawn-nao-definido");
    }

    public static PlaceCommand shop(JavaPlugin plugin, PlaceService places) {
        return new PlaceCommand(plugin, places, player -> Place.SHOP, "loja", "loja",
                Language.of("Vai até a loja", "Teleport to the shop"), "loja-nao-definida");
    }

    public static PlaceCommand vipShop(JavaPlugin plugin, PlaceService places) {
        return new PlaceCommand(plugin, places, player -> Place.VIP_SHOP, "loja", "vip",
                Language.of("Vai até a loja VIP", "Teleport to the VIP shop"), "loja-nao-definida");
    }

    @Override
    protected String description() {
        return this.description;
    }

    @Override
    protected Runnable prepareExtra(YamlConfiguration yaml, MessageStyle style) {
        if (!this.spawn) {
            return () -> { };
        }
        String vip = yaml.getString("spawn.permissoes.vip", "").trim();
        return () -> this.places.vipPermission(vip);
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player == null) {
                return 0;
            }
            Place place = this.target.apply(player);
            Optional<Location> location = this.places.location(place);
            if (location.isEmpty()) {
                config().messages().send(player, this.missing);
                return 0;
            }
            player.getScheduler().run(this.plugin, task -> player.teleportAsync(location.get()), () -> { });
            config().messages().send(player, place == Place.VIP_SPAWN ? "teleportado-vip" : "teleportado");
            return Command.SINGLE_SUCCESS;
        });
    }
}
