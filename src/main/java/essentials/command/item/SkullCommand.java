package essentials.command.item;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.inventory.Inventories;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.profile.PlayerTextures;

/** {@code /skull <player|url>}. */
public final class SkullCommand extends FeatureCommand {

    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    /** Only the game's own texture server: clients refuse any other. */
    private static final Pattern TEXTURE =
            Pattern.compile("(?:https?://textures\\.minecraft\\.net/texture/)?([0-9a-fA-F]{32,70})");

    public SkullCommand(JavaPlugin plugin) {
        super(plugin, "skull");
    }

    @Override
    protected String description() {
        return Language.of("Pega a cabeça de um jogador", "Get a player head");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player player = allowedPlayer(context.getSource());
            if (player != null) {
                config().messages().send(player, "uso", Placeholder.unparsed("comando", config().name()));
            }
            return 0;
        }).then(Commands.argument(Language.argument("owner"), StringArgumentType.greedyString())
                .suggests((context, builder) -> suggestPlayers(context, builder))
                .executes(context -> {
                    Player player = allowedPlayer(context.getSource());
                    if (player == null) {
                        return 0;
                    }
                    String owner = StringArgumentType.getString(context, Language.argument("owner")).trim();
                    Matcher texture = TEXTURE.matcher(owner);
                    if (texture.matches()) {
                        giveTexture(player, texture.group(1));
                    } else if (NAME.matcher(owner).matches()) {
                        giveOwner(player, owner);
                    } else {
                        config().messages().send(player, "invalido");
                        return 0;
                    }
                    return Command.SINGLE_SUCCESS;
                }));
    }

    private void giveTexture(Player player, String code) {
        URL url;
        try {
            url = URI.create("http://textures.minecraft.net/texture/" + code).toURL();
        } catch (MalformedURLException impossible) {
            config().messages().send(player, "invalido");
            return;
        }
        // The same texture always gets the same id, so equal heads stack.
        PlayerProfile profile = Bukkit.createProfile(UUID.nameUUIDFromBytes(code.getBytes(StandardCharsets.UTF_8)));
        PlayerTextures textures = profile.getTextures();
        textures.setSkin(url);
        profile.setTextures(textures);
        give(player, profile, "nome-url", "");
    }

    private void giveOwner(Player player, String name) {
        Player online = visiblePlayer(player, name);
        if (online != null) {
            give(player, online.getPlayerProfile(), "nome", online.getName());
            return;
        }
        // Looking up someone offline asks Mojang, so it happens off the server thread.
        Bukkit.createProfile(name).update().thenAccept(profile -> player.getScheduler().run(this.plugin, task -> {
            if (profile.getTextures().getSkin() == null) {
                config().messages().send(player, "nao-encontrado", Placeholder.unparsed("player", name));
            } else {
                give(player, profile, "nome", name);
            }
        }, () -> { }));
    }

    private void give(Player player, PlayerProfile profile, String nameKey, String owner) {
        ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
        head.editMeta(SkullMeta.class, meta -> {
            meta.setPlayerProfile(profile);
            meta.displayName(config().messages()
                    .component(player, nameKey, Placeholder.unparsed("player", owner))
                    .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        });
        Inventories.give(player, head, 1);
        config().messages().send(player, "recebida");
    }
}
