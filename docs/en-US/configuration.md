# Configuration

[← Back to the start](../../README.en.md)

Every file already has a comment above each option; this is what is worth knowing besides them.

## Language

Everything exists in Portuguese and in English: folders, file names, options, comments, texts, commands and console.
The choice is at the start of `config.yml`; restart the server after changing it.

```yaml
language: "en-US"     # or "pt-BR"
```

On a server that is in Portuguese (the default), the option is called `idioma`: write `idioma: "en-US"` and restart.
To start a new server already in English, create `plugins/Essentials/config.yml` with only the line `language: "en-US"` before the first start.

When the language changes (and when updating from an earlier version), the plugin converts the files that already exist:

- Folders, files, option names and comments go to the chosen language.
- Texts that are still the original ones of the plugin are translated. **What you wrote stays as it is**, including the names of kits, warps and menus.
- Command names that are still the original ones change too (`/luz` becomes `/light`, `/bigorna` becomes `/anvil`). Check the menus and
  other plugins that use those commands.
- **Permissions do not change**: they are the same in both languages, so some of them have Portuguese words.
- Placeholders work in both languages: `{jogador}` and `{player}` are the same thing.

## Files on the server

```
plugins/Essentials/
├── config.yml          # general settings: server, welcome, worlds, items, economy...
├── commands/           # one file per command: name, aliases, permissions and messages
├── systems/            # what you turn on, turn off and adjust
│   ├── announcements.yml # automatic announcements
│   ├── scoreboard.yml  # sidebar, one per world
│   ├── spawner.yml     # item, drop chance, names and textures of the spawners
│   ├── stack.yml       # stacks of spawner mobs and of items on the ground
│   └── tab.yml         # player list: header, footer and groups
├── custom/             # what you create
│   ├── commands.yml    # custom commands
│   ├── placeholders.yml # custom placeholders
│   └── menus/          # custom menus, one file each
├── kits/               # one file per kit
├── warps/              # one file per warp
└── data/               # what the plugin saves by itself; no need to open it
    ├── database.db     # homes, kit usage, preferences, /nick colors and whitelist (with SQLite)
    └── locations.yml   # spawns and shops
```

## File format

A `""` permission in the files of `commands` opens the command to everyone, and a `""` message is not sent.
Every text goes between double quotes (`use: "essentials.back"`); numbers and `true`/`false` have no quotes. Inside the quotes, `\"` is a quote and `\\` is a backslash.
PlaceholderAPI is optional: when installed, the messages accept `%placeholders%`.

`/essentials reload` applies everything, except changes to `language`, `command` and `aliases`, and turning on a command that was off when
the server started. Those need a restart.

## Options of config.yml

| Option | What it does | Permission |
|---|---|---|
| `motd-...` | Text in the server list; `motd-maintenance` is used while the whitelist is on | |
| `slots-...` | Player limit with `slots-reserved` kept aside (300 and 10: the others can join up to 290) | `essentials.vagas.bypass` can always join |
| `welcome-...` | Title, actionbar, chat and commands of the first join. The chat is a list: each `- "..."` is a line and `- ""` is a blank line | |
| `fly-blocked-worlds` / `fly-blocked-regions` | Worlds and WorldGuard regions where survival and adventure players cannot fly | `essentials.fly.bypass` |
| `explosion-protected-worlds` | Worlds where explosions do not break blocks | |
| `hat-blocked-items` | Items that `/hat` refuses | |
| `disable-advancements` | Nobody gets advancements, in any world; the recipe book still works | |
| `elevator-...` | Iron block elevator ([how to use it](systems.md#elevator)) | |
| `lose-on-death` | Takes a percentage of the money on death; the highest `order` that the player has is used | the one of each entry of `percents` |

`fly-blocked-regions` needs WorldGuard (`__global__` = outside any region) and `lose-on-death` needs Vault with an economy plugin.
Without them, these two options do nothing. OPs have every permission, so they pass the blocks and get the percentage of the highest `order`.

A `config.yml` of an earlier layout is reorganized on start: the values are kept and the previous file stays as `config-old.yml`.

## Database

Homes, kit usage, preferences and the whitelist are in the database chosen at the start of `config.yml`: **SQLite** (default, `data/database.db`)
or **MySQL/MariaDB** (`database-type: "MYSQL"`). SQLite uses 3 files together (`database.db`, `database.db-wal` and `database.db-shm`): never delete the
`-wal`, and copy the three when making a backup, with the server off. The plugin does not make backups by itself. Changing the database requires a restart.

## Command protection

With `command-protection-enabled: true`, players can only use the commands of `command-protection-allowed` (wildcard `*` at the end) and those of the
plugins of `command-protection-plugins`; the rest is refused as an unknown command and disappears from tab completion. Whoever has the `admin-permission`
(and OPs) is not limited, and whoever has the `command-protection-staff-permission` also gets the `command-protection-staff-...` lists. It is off by default.
`command-protection-blocked` hides commands even of allowed plugins, and applies to the staff too.

## Updating without deleting files

On start and on `/essentials reload`, each option that a file lacks is written into it, with its comment and in the right place. The lines
that were already there do not change, and the console shows what was added. It applies to `config.yml` and to the files of `commands` and `systems`.

Entries of the server do not come back after being removed: tab groups, scoreboard worlds, spawner chance groups, `lose-on-death` ranks,
potion nicknames, announcements, custom commands and placeholders. An option that is removed comes back with its default value; to turn it off, use `false` or `""`.
