<div align="center">

# Essentials

**The essentials for your Paper server in a single plugin: light, organized and easy to configure.**

[![Build](https://github.com/BichoTerrorista/Essentials/actions/workflows/build.yml/badge.svg)](https://github.com/BichoTerrorista/Essentials/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/BichoTerrorista/Essentials?label=release&color=ffb300)](https://github.com/BichoTerrorista/Essentials/releases/latest)
![Paper](https://img.shields.io/badge/Paper-1.21%20%E2%86%92%2026.x-2f7de1)
![Java](https://img.shields.io/badge/Java-21%2B-e76f00)

[Português](README.md) · **English**

[**⬇️ Download**](https://github.com/BichoTerrorista/Essentials/releases/latest) · [Commands](docs/en-US/commands.md) · [Configuration](docs/en-US/configuration.md) · [Report a problem](https://github.com/BichoTerrorista/Essentials/issues)

</div>

---

## ✨ Highlights

- 🧭 **Teleport:** spawn, public and private homes, warps, TPA, shops and `/back`.
- 🎒 **Kits:** created and edited in game, with a cooldown and a preview.
- 🖼️ **Look:** scoreboard per world, tab with groups, MOTD, welcome messages and automatic announcements.
- 🧩 **Create your own:** menus, commands and placeholders, without coding.
- ⚙️ **Systems:** spawners with the head of the mob, stacks of mobs and items, elevator and command protection.
- 🌐 **Velocity network:** `/lobby` and `/online` work with nothing installed on the proxy.
- 🇧🇷 🇺🇸 **Two languages:** folders, options, comments and messages in Portuguese or English.
- 🚀 **Made to be light:** database and files off the main thread.

## 📋 Requirements

| | |
|---|---|
| **Server** | Paper 1.21 to 26.x |
| **Java** | 21 or newer (25 on Paper 26.x) |
| **Database** | SQLite, ready to use, or MySQL/MariaDB |

No other plugin is required. When installed, Essentials makes use of:

| Plugin | What for |
|---|---|
| [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI) | placeholders in the messages, scoreboard and tab, and `%essentials_nick%` |
| [LuckPerms](https://luckperms.net) | groups of the tab and `/tag` |
| Vault | money lost on death, and groups with other plugins |
| WorldGuard | regions where flying is not allowed |

> [!NOTE]
> On Folia the plugin starts, but the tab and the scoreboard do not work, and it has had little testing there.

## 📦 Installation

1. Download the jar from [Releases](https://github.com/BichoTerrorista/Essentials/releases/latest).
2. Put it in `plugins/` and start the server.
3. It starts in Portuguese: change `idioma: "pt-BR"` to `idioma: "en-US"` at the start of `plugins/Essentials/config.yml` and restart.
4. Adjust the files in `plugins/Essentials/` and use `/essentials reload`.

**Updating?** Just replace the jar and restart. New options are added to your files by themselves, without changing what you edited.

## ⌨️ Commands

All of them can be renamed, get aliases or be turned off. Click to open each group:

<details>
<summary><b>🧭 Teleport</b></summary>

| Command | What it does |
|---|---|
| `/spawn` | goes to the spawn (or to the VIP spawn) |
| `/home` `/homes` `/sethome` `/delhome` | homes, limited by permission |
| `/public` `/makeprivate` | opens or closes a home to others |
| `/warp` `/setwarp` `/delwarp` | warps, each one with its own permission |
| `/tpa` `/tpaccept` `/tpdeny` `/tptoggle` | teleport requests |
| `/shop` `/vip` | shop and VIP shop |
| `/back` | returns to the last place or to where you died |
| `/tp` `/tphere` | staff teleport |
| `/lobby` | goes to a lobby of the Velocity network |
| `/setspawn` `/setvipspawn` `/setshop` `/setvipshop` | sets the places |

</details>

<details>
<summary><b>🎒 Kits and items</b></summary>

| Command | What it does |
|---|---|
| `/kit` `/viewkit` | claims a kit or only looks at it |
| `/createkit` `/editkit` `/delkit` | creates, edits and deletes kits in game |
| `/edititem` | name, lore, glow, flags and amount of the item in hand |
| `/enchant` `/iteminfo` `/skull` | enchants, shows the data of the item and gives heads |
| `/compact` `/smelt` `/stack` | compacts into blocks, smelts and stacks potions |
| `/workbench` `/anvil` `/echest` `/trash` | workbench, anvil, ender chest and trash anywhere |
| `/hat` `/giveall` `/mobspawner` | item on the head, item for everyone and spawners |

</details>

<details>
<summary><b>✨ Player</b></summary>

| Command | What it does |
|---|---|
| `/nick` | changes the color of the name, with hexadecimal and gradients |
| `/fly` `/god` `/heal` `/feed` | flight, invincibility, health and hunger |
| `/light` `/potion` | night vision and potion effects |
| `/online` `/ping` | players of each server of the network, and latency |

</details>

<details>
<summary><b>🛡️ Staff</b></summary>

| Command | What it does |
|---|---|
| `/gm` | game mode |
| `/vanish` | invisible to the players |
| `/invsee` | sees and edits the inventory of another player |
| `/sudo` | makes a player talk or use a command |
| `/tag` | changes the group of a player in LuckPerms |
| `/clearchat` `/whitelist` `/worldborderset` | clears the chat, controls the whitelist and the world border |
| `/essentials reload` | reloads the configuration |

</details>

📖 [Full list, with the permissions](docs/en-US/commands.md)

## 🗂️ Configuration

Everything in its place, with a comment above each option:

```
plugins/Essentials/
├── config.yml        # general settings
├── commands/         # name, permissions and messages of each command
├── systems/          # announcements, scoreboard, spawners, stacks and tab
├── custom/           # your menus, commands and placeholders
├── kits/             # one file per kit
├── warps/            # one file per warp
└── data/             # what the plugin saves by itself
```

Messages accept colors (`&a`), hexadecimal (`&#FFA600`) and gradients. A `""` message is not sent, and a `""` permission opens it to everyone.

## 📚 Documentation

| Guide | What is in it |
|---|---|
| [Commands and permissions](docs/en-US/commands.md) | full table, `/nick` and whitelist |
| [Configuration](docs/en-US/configuration.md) | language, `config.yml`, database and command protection |
| [Kits, homes and warps](docs/en-US/kits-homes-warps.md) | how to create and edit each one |
| [Custom](docs/en-US/custom.md) | your own menus, commands and placeholders |
| [Systems](docs/en-US/systems.md) | tab, scoreboard, announcements, spawners, stacks and elevator |
| [Velocity network](docs/en-US/velocity.md) | `/lobby` and `/online` |
| [Development](docs/en-US/development.md) | building and adding commands |

## 🔨 Building

It needs JDK 25.

```bash
./gradlew build        # Windows: .\gradlew.bat build
```

The jar is written to `build/libs/`.

## 🐛 Found a problem?

Open an [issue](https://github.com/BichoTerrorista/Essentials/issues) with the version of the server, the version of the plugin and the error in the console. Do not send passwords or the database part of `config.yml`.

---

<div align="center">

Made by **drakogamercraft**

</div>
