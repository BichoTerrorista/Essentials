package essentials.menu;

import essentials.message.LegacyFormat;
import essentials.message.Messages;
import essentials.message.PlaceholderNames;
import java.util.List;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * One item of a custom menu. The item of a button without placeholders is made only once; the
 * others are made again for whoever opens the menu.
 *
 * @param base the item, without texts when {@code personal}
 */
record MenuButton(int slot, MenuAction left, MenuAction right, ItemStack base,
                  boolean personal, String name, List<String> lore) {

    static MenuButton of(int slot, MenuAction left, MenuAction right, ItemStack item,
                         String name, List<String> lore, Messages renderer) {
        String title = toTemplate(name);
        List<String> lines = lore.stream().map(MenuButton::toTemplate).toList();
        boolean personal = Stream.concat(Stream.of(title), lines.stream())
                .anyMatch(line -> line.contains("%") || PlaceholderNames.in(line, "jogador"));
        MenuButton button = new MenuButton(slot, left, right, item, personal, title, lines);
        return personal ? button : new MenuButton(slot, left, right,
                button.withTexts(null, renderer), false, title, lines);
    }

    /** Files of other plugins may use the section sign instead of "&". */
    static String toTemplate(String text) {
        return LegacyFormat.toMiniMessage(text.replace('§', '&'));
    }

    static Component render(String template, Player viewer, Messages renderer) {
        return renderer.render(viewer, template,
                Placeholder.unparsed("jogador", viewer == null ? "" : viewer.getName()));
    }

    ItemStack itemFor(Player viewer, Messages renderer) {
        return this.personal ? withTexts(viewer, renderer) : this.base;
    }

    private ItemStack withTexts(Player viewer, Messages renderer) {
        ItemStack item = this.base.clone();
        item.editMeta(meta -> {
            if (!this.name.isEmpty()) {
                meta.displayName(upright(render(this.name, viewer, renderer)));
            }
            meta.lore(this.lore.stream().map(line -> upright(render(line, viewer, renderer))).toList());
        });
        return item;
    }

    /** The game writes these texts in italic unless told otherwise. */
    private static Component upright(Component text) {
        return text.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
