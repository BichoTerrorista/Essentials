package essentials.menu;

import java.util.List;

/**
 * A menu of the folder "personalizados/menus".
 *
 * @param commands   the names that open it; empty when only other menus do
 * @param permission empty means everyone
 * @param title      in MiniMessage
 */
public record CustomMenu(String file, List<String> commands, String permission, String title, int size,
                         List<MenuButton> buttons) {
}
