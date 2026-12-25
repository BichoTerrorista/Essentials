# Custom menus, commands and placeholders

[← Back to the start](../../README.en.md)

Everything you create is in `plugins/Essentials/custom`.

## Custom menus

Each menu is a file in `plugins/Essentials/custom/menus/` (`CashMenu.yml` is the example):

```yaml
command: "cashshop|cashmenu"        # commands that open it, separated by |. "" = only by the "open:" of another menu
permission: ""                      # "" = everyone
title: "&8[&6Cash Shop&8] &nShop menu"
size: 36                            # 9, 18, 27, 36, 45 or 54
items:
  tags:                             # any name
    slot: 10                        # starts at 0
    left-click: "/tags"
    right-click: ""                 # "" = does nothing
    material: "NAME_TAG"            # or the code of a head texture
    name: "&e&lTAG SHOP"
    glow: true
    lore:
      - "&7Click to see the shop"
```

- `"/command"`: the player runs it, with their own permissions. "issued server command" does not appear in the console.
- `"console: command"`: the console runs it, without a slash. `{player}` is who clicked.
- `"open: file.yml"`: opens another menu of the folder, without a command. The `permission` of the other menu still applies.
- After running a command the menu closes, unless the command opened another one.
- A menu may use the name of a command of the plugin: with `kit` in `command`, `/kit` opens the menu and `/kit <name>` still claims the kit.
- Changes apply with `/essentials reload`; a new name in `command` only after a restart.

## Custom commands

In `plugins/Essentials/custom/commands.yml`. An empty or removed option is not used:

```yaml
commands:
  c1:                                 # any name, not repeated
    command: "farm|field"             # command and aliases, separated by |
    permission: ""                    # "" = everyone
    actionbar: ""
    title: ""
    chat: "&aGoing to the farm, {player}!"
    broadcast:                        # the same, for every online player
      actionbar: ""
      title: ""
      chat: ""
    force-command: "/warp farm"       # the player runs this command
    sound: "ENTITY_PLAYER_LEVELUP"
    needs-argument: false             # true = requires a text after the command
    usage: "&cUse: /farm"             # sent when the text is missing
```

`{args}` is what the player wrote after the command. `force-command` runs with the permissions of the player.
The name of a command that the plugin already has cannot be used.

## Custom placeholders

In `plugins/Essentials/custom/placeholders.yml`. With PlaceholderAPI installed, they work in any plugin that accepts placeholders:

```yaml
placeholders:
  custom1:                            # any name, not repeated
    name: "flight_status"             # becomes %essentials_flight_status%
    source: "%player_is_flying%"      # decides which of the two texts is shown
    text-empty: "&7On the ground"     # source empty, false, no, or of a plugin that is not installed
    text-filled: "&aFlying"           # source with any other value
```
