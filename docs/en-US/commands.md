# Commands and permissions

[← Back to the start](../../README.en.md)

Every name and permission can be changed in `plugins/Essentials/commands`. `""` = everyone can use it.

## All the commands

| Command | Default permission (configurable) | Who has it |
|---|---|---|
| `/gm <mode>` (`/gamemode`) | `essentials.gamemode` | OP |
| `/gm <mode> <player>` | `essentials.gamemode` + `essentials.gamemode.outros` | OP |
| `/spawn` | `""` | everyone |
| `/spawn` going to the VIP spawn | `essentials.spawn.vip` | OP |
| `/setspawn`, `/setvipspawn` | `essentials.setspawn`, `essentials.setspawnvip` | OP |
| `/shop` | `""` | everyone |
| `/vip` (VIP shop) | `essentials.vip` | OP |
| `/setshop`, `/setvipshop` | `essentials.setloja`, `essentials.setlojavip` | OP |
| `/light` | `""` | everyone |
| `/nick <color>` / `/nick reset` (`/namecolor`) | `essentials.nick` | OP |
| `/hat` | `essentials.hat` | OP |
| `/tp <player>` / `/tp <player> <destination>` | `essentials.tp` / `essentials.tp.outros` | OP |
| `/tp <x> <y> <z>` / `/tp <player> <x> <y> <z>` | `essentials.tp` / `essentials.tp.outros` | OP |
| `/tphere <player>` | `essentials.tphere` | OP |
| `/warp <name>` / `/warp list` | `""` | everyone |
| `/setwarp <name>` | `essentials.setwarp` | OP |
| `/delwarp <name>` | `essentials.delwarp` | OP |
| `/anvil` | `essentials.bigorna` | OP |
| `/back` | `essentials.back` | OP |
| `/clearchat` | `essentials.clearchat` | OP |
| `/compact` | `essentials.compactar` | OP |
| `/smelt` | `essentials.derreter` | OP |
| `/echest` | `essentials.echest` | OP |
| `/edititem ...` | `essentials.editaritem` + `essentials.editaritem.<subcommand>` | OP |
| `/enchant <enchantment> <level>` | `essentials.enchant` | OP |
| `/feed` | `essentials.feed` | OP |
| `/fly` | `essentials.fly` | OP |
| `/giveall` | `essentials.giveall` | OP |
| `/god` | `essentials.god` | OP |
| `/heal` | `essentials.heal` | OP |
| `/invsee <player>` | `essentials.invsee` (see) + `essentials.invsee.editar` (change) | OP |
| `/lobby` | `""` | everyone |
| `/online` | `""` | everyone |
| `/ping [player]` | `""` | everyone |
| `/potion <effect> [level] [seconds]` / `/potion clear` | `essentials.potion` | OP |
| `/stack` | `essentials.stack` | OP |
| `/skull <player\|url>` | `essentials.skull` | OP |
| `/trash` | `essentials.trash` | OP |
| `/vanish` | `essentials.vanish` | OP |
| (seeing who is vanished) | `essentials.vanish.ver` | nobody, not even OP |
| `/workbench` | `essentials.workbench` | OP |
| `/kit <name>` | `essentials.kit.<name>` | OP |
| `/viewkit <name>` | `""` | everyone |
| `/createkit <name> <display-name> <time>` | `essentials.createkit` | OP |
| `/editkit items\|name\|cooldown` (`/kitedit`) | `essentials.editarkit` | OP |
| `/delkit <name>` | `essentials.delkit` | OP |
| `/tpa <player>` / `/tpa send <player>` | `""` | everyone |
| `/tpaccept [player]` / `/tpdeny [player]` | `""` | everyone |
| `/tptoggle` | `""` | everyone |
| `/home [name]` / `/homes [page]` | `""` | everyone |
| `/home <player> <public home>` | `""` | everyone |
| `/public <name>` or `/home public <name>` | `""` | everyone |
| `/makeprivate <name>` or `/home private <name>` | `""` | everyone |
| `/sethome [name]` / `/delhome <name>` | `""` | everyone |
| `/sudo <player> <message or /command>` | `essentials.sudo` | OP |
| `/tag <player> [group]` | `essentials.tag` | OP |
| `/iteminfo` | `essentials.iteminfo` | OP |
| `/worldborderset <world> <size> <x> <z> <time>` | `essentials.worldborderset` | OP |
| `/whitelist <on\|off\|add\|remove\|list>` | `essentials.whitelist` | OP |
| `/mobspawner <player\|all> <type> <amount>` | `essentials.mobspawner` | OP |
| `/essentials reload` | `essentials.admin` | OP |

## Permissions

Other permissions: `essentials.banitem.bypass`, `essentials.craft.bypass`, `essentials.forjado` (OP).

To change a permission, edit `permissions` in the file of the command, in `commands`.

## Name color (/nick)

`/nick <color>` changes only the color of the player's own name; the name stays the same, and any other text (or bold, clicks etc.) is refused.
`/nick reset` goes back to normal.

| Example | Result |
|---|---|
| `/nick &e` | color of the game (`&0` to `&f`) |
| `/nick &#FFA600` or `/nick #FFA600` | hexadecimal |
| `/nick <yellow>`, `/nick <#FFA600>` | MiniMessage |
| `/nick <gradient:#FFA600:#FF5555>`, `/nick <rainbow>` | gradient or rainbow over the whole name |
| `/nick &eSte&cve` | more than one color, writing the name itself |

- The color only shows where you put `%essentials_nick%` (needs PlaceholderAPI): in the chat, in the scoreboard (`systems/scoreboard.yml`) etc.
  Whoever has no color shows with the normal name. A custom placeholder called `nick` is used instead of it.
- In nChat, write `%essentials_nick%` in place of `{sender}` in the format of the channel, without braces.
- The color is in the database (table `nicks`). Whoever loses the permission goes back to the normal name, and the color returns along with the permission.

## Whitelist

With the whitelist on, only the listed players and OPs can join. The state and the message are in `config.yml` (`whitelist-enabled` and
`whitelist-kick-message`), and the names are in the database. The Minecraft command is still at `/minecraft:whitelist`.
