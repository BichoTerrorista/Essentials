package essentials.command.invsee;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import essentials.command.CommandConfig;
import essentials.command.FeatureCommand;
import essentials.config.Language;
import essentials.invsee.InvseeHolder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code /invsee <player>}. */
public final class InvseeCommand extends FeatureCommand {

    private static final boolean FOLIA = isFolia();

    public InvseeCommand(JavaPlugin plugin) {
        super(plugin, "invsee");
    }

    @Override
    protected String description() {
        return Language.of("Abre o inventário de um jogador", "Open the inventory of a player");
    }

    @Override
    protected void build(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.executes(context -> {
            Player viewer = allowedPlayer(context.getSource());
            if (viewer != null) {
                config().messages().send(viewer, "uso", Placeholder.unparsed("comando", config().name()));
            }
            return 0;
        }).then(Commands.argument(Language.argument("player"), StringArgumentType.word())
                .suggests((context, builder) -> suggestPlayers(context, builder))
                .executes(context -> {
                    Player viewer = allowedPlayer(context.getSource());
                    if (viewer == null) {
                        return 0;
                    }
                    String name = StringArgumentType.getString(context, Language.argument("player"));
                    Player target = visiblePlayer(viewer, name);
                    if (target == null) {
                        config().messages().send(viewer, "jogador-offline", Placeholder.unparsed("player", name));
                        return 0;
                    }
                    return open(viewer, target) ? Command.SINGLE_SUCCESS : 0;
                }));
    }

    /** Also used by the right click of vanished players. */
    public boolean open(Player viewer, Player target) {
        CommandConfig config = config();
        if (!config.enabled() || !CommandConfig.allowed(viewer, config.usePermission())) {
            return false;
        }
        if (viewer.equals(target)) {
            config.messages().send(viewer, "voce-mesmo");
            return false;
        }
        // Folia: another region's player cannot be touched from this thread.
        if (FOLIA && !Bukkit.isOwnedByCurrentRegion(target)) {
            config.messages().send(viewer, "muito-longe");
            return false;
        }

        boolean editable = CommandConfig.allowed(viewer, config.othersPermission());
        TagResolver player = Placeholder.unparsed("player", target.getName());
        InvseeHolder holder = new InvseeHolder(target, editable,
                config.messages().component(viewer, "titulo", player));

        List<Component> lore = new ArrayList<>(List.of(line(viewer, "info-jogador", player),
                line(viewer, "info-status", player), Component.empty()));
        if (editable) {
            lore.add(line(viewer, "info-editar", player));
            lore.add(line(viewer, "info-editar-dica", player));
        } else {
            lore.add(line(viewer, "info-somente-ver", player));
        }
        ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
        head.editMeta(SkullMeta.class, meta -> {
            meta.setOwningPlayer(target);
            meta.displayName(line(viewer, "info-titulo", player));
            meta.lore(lore);
        });
        holder.getInventory().setItem(InvseeHolder.HEAD_SLOT, head);

        Material[] icons = {Material.IRON_HELMET, Material.IRON_CHESTPLATE, Material.IRON_LEGGINGS, Material.IRON_BOOTS};
        String[] labels = {"capacete", "peitoral", "calca", "bota"};
        for (int i = 0; i < icons.length; i++) {
            ItemStack icon = ItemStack.of(icons[i]);
            Component label = line(viewer, labels[i], player);
            icon.editMeta(meta -> meta.displayName(label));
            holder.getInventory().setItem(InvseeHolder.HEAD_SLOT + 1 + i, icon);
        }

        holder.refresh();
        viewer.openInventory(holder.getInventory());
        // Keeps showing what the target does while the menu is open, and closes it when they leave.
        viewer.getScheduler().runAtFixedRate(this.plugin, task -> {
            if (viewer.getOpenInventory().getTopInventory().getHolder(false) != holder) {
                task.cancel();
            } else if (!holder.stillValid()) {
                viewer.closeInventory();
                task.cancel();
            } else {
                holder.refresh();
            }
        }, () -> { }, 5, 5);
        return true;
    }

    private Component line(Player viewer, String key, TagResolver player) {
        return config().messages().component(viewer, key, player)
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private static boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException paper) {
            return false;
        }
    }
}
