# Systems

[← Back to the start](../../README.en.md)

What you turn on, turn off and adjust in `plugins/Essentials/systems` and in `config.yml`.

## Tab and scoreboard per world

`systems/tab.yml` has the `header`, the `footer` and the `groups`, with a prefix and suffix in the list (`tab-prefix`/`tab-suffix`) and above the head
(`tag-prefix`/`tag-suffix`). The group is the main one of the player in LuckPerms (or Vault), with the same name; without a permission plugin, the
permission `group.<name>` is used; whoever has none uses `_DEFAULT_`. The order of the section also sorts the list (`sort-by-group`).

`systems/scoreboard.yml` is the sidebar: the `worlds` section uses the name of the world as the key, with its own `title` and `lines` (15 at most).
A world that is not listed uses `default`. If another plugin (such as TAB) also handles the list or the scoreboard, turn one of the two off.
It does not work on servers without per-player scoreboards (Folia).

## Automatic announcements

In `systems/announcements.yml`. They are off by default: edit the examples and set `enabled: true`.

| Option | What it does |
|---|---|
| `enabled` | turns all of them on or off |
| `random` | `true` picks at random; `false` follows the `order` of each one |
| `interval` | seconds between one announcement and the next |
| `chat` | list of lines; `- ""` is a blank line and `[]` does not send |
| `title` | `"title\nl subtitle"`; `""` does not show |
| `actionbar` | one line; `""` does not show |
| `sound` | e.g. `ENTITY_PLAYER_LEVELUP`; `""` does not play |

## Spawners

The item, chances, names and textures are in `systems/spawner.yml`. With `enabled: false` in the `chances` section, a spawner broken with Silk Touch always
drops; with `true`, it drops according to the `chance` of the group with the highest `order` among the permissions of the player (whoever has none does not get
it, and a spawner that does not drop is lost). `enabled: false` in `commands/mobspawner.yml` turns the whole system off.

## Stacks of mobs and items

In `systems/stack.yml`; `/essentials reload` also applies the changes to what is already in the world.

- **Mobs:** those from spawners join into one, with the amount above it. Each death removes one mob per spawner in the chunk and multiplies drops and XP.
- **Items:** equal items close to each other become one, which can go over 64. Players and hoppers take what fits and the rest stays on the ground.

A plugin that picks up items by itself (a magnet, for example) only sees one pack of the stack, and the rest is lost: in that case use `enabled: false` in the
`items` section. For the same reason, pick up the items on the ground before removing Essentials.

## Elevator

Iron blocks in the same column, with two blocks of air above each one. Jumping goes up a floor; sneaking goes down.
The block, distance, cooldown, texts, color and sound are in the `elevator-...` options of `config.yml`.

## Enchantments above 10

The game only has names for levels 1 to 10. Above that, the plugin writes the enchantment lines in the lore, according to `enchantment-level` in
`config.yml`: `roman`, `number` or `off`.
