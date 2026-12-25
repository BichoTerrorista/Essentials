# Kits, homes and warps

[← Back to the start](../../README.en.md)

Each kit and each warp has its own file; the homes are in the database.

## Kits

Each kit is a file in `plugins/Essentials/kits/<name>.yml`:

```yaml
name: "bedrock"
display-name: "Bedrock"                  # accepts colors with &
permission: "essentials.kit.bedrock"     # "" = everyone
cooldown: 86400                          # seconds (or "1d", "12h"...)
items:                                   # one item per line
  - "rO0ABXNyABpvcmcu..."
```

Time units: `s` seconds, `min` minutes, `h` hours, `d` days, `m` months (30 days). Items as text (`'{DataVersion:4671,components:{...},count:1,id:"minecraft:stick"}'`)
always go between single quotes. An item made in a Minecraft version newer than the server is refused: the kit is left out and the console shows the error.

## Homes

`/home` shows the list of homes in pages: click one to go to it. Every home starts **private**; `/public <name>` lets any player go to it with
`/home <player> <name>`, and `/makeprivate <name>` closes it again.

## Warps

Each warp is a file in `plugins/Essentials/warps/<name>.yml`. The template of new ones is in `commands/warp.yml`.

```yaml
name: "arena"
permission: "essentials.warp.arena"   # "" = everyone
chat: "&aYou were teleported to the warp {warp}"
title: "&aYou were teleported"
actionbar: ""
location: "map;4002.49;117.0;3998.42;0.15;-1.44"   # world;x;y;z;yaw;pitch
delay: 0                              # seconds to wait
sound: "NONE"                         # e.g. ENTITY_ENDERMAN_TELEPORT
particle: "NONE"                      # e.g. PORTAL
```
