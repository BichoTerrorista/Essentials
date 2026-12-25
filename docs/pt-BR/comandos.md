# Comandos e permissões

[← Voltar ao início](../../README.md)

Todos os nomes e permissões podem ser mudados em `plugins/Essentials/comandos`. `""` = todos podem usar.

## Todos os comandos

| Comando | Permissão padrão (configurável) | Quem tem |
|---|---|---|
| `/gm <modo>` (`/gamemode`) | `essentials.gamemode` | OP |
| `/gm <modo> <jogador>` | `essentials.gamemode` + `essentials.gamemode.outros` | OP |
| `/spawn` | `""` | todos |
| `/spawn` indo para o spawn VIP | `essentials.spawn.vip` | OP |
| `/setspawn`, `/setspawnvip` | `essentials.setspawn`, `essentials.setspawnvip` | OP |
| `/loja` | `""` | todos |
| `/vip` (loja VIP) | `essentials.vip` | OP |
| `/setloja`, `/setlojavip` | `essentials.setloja`, `essentials.setlojavip` | OP |
| `/luz` | `""` | todos |
| `/nick <cor>` / `/nick resetar` (`/cornome`) | `essentials.nick` | OP |
| `/hat` | `essentials.hat` | OP |
| `/tp <jogador>` / `/tp <jogador> <destino>` | `essentials.tp` / `essentials.tp.outros` | OP |
| `/tphere <jogador>` | `essentials.tphere` | OP |
| `/warp <nome>` / `/warp listar` | `""` | todos |
| `/setwarp <nome>` | `essentials.setwarp` | OP |
| `/delwarp <nome>` | `essentials.delwarp` | OP |
| `/tp <x> <y> <z>` / `/tp <jogador> <x> <y> <z>` | `essentials.tp` / `essentials.tp.outros` | OP |
| `/bigorna` | `essentials.bigorna` | OP |
| `/back` | `essentials.back` | OP |
| `/clearchat` | `essentials.clearchat` | OP |
| `/compactar` | `essentials.compactar` | OP |
| `/derreter` | `essentials.derreter` | OP |
| `/echest` | `essentials.echest` | OP |
| `/editaritem ...` | `essentials.editaritem` + `essentials.editaritem.<subcomando>` | OP |
| `/enchant <encantamento> <level>` | `essentials.enchant` | OP |
| `/feed` | `essentials.feed` | OP |
| `/fly` | `essentials.fly` | OP |
| `/giveall` | `essentials.giveall` | OP |
| `/god` | `essentials.god` | OP |
| `/heal` | `essentials.heal` | OP |
| `/invsee <jogador>` | `essentials.invsee` (ver) + `essentials.invsee.editar` (mexer) | OP |
| `/lobby` | `""` | todos |
| `/online` | `""` | todos |
| `/ping [jogador]` | `""` | todos |
| `/potion <efeito> [nível] [segundos]` / `/potion limpar` | `essentials.potion` | OP |
| `/stack` | `essentials.stack` | OP |
| `/skull <jogador\|url>` | `essentials.skull` | OP |
| `/trash` | `essentials.trash` | OP |
| `/vanish` | `essentials.vanish` | OP |
| (enxergar quem está no vanish) | `essentials.vanish.ver` | ninguém, nem OP |
| `/workbench` | `essentials.workbench` | OP |
| `/kit <nome>` | `essentials.kit.<nome>` | OP |
| `/verkit <nome>` | `""` | todos |
| `/createkit <nome> <nome-exibido> <tempo>` | `essentials.createkit` | OP |
| `/editarkit itens\|nome\|espera` (`/kitedit`) | `essentials.editarkit` | OP |
| `/delkit <nome>` | `essentials.delkit` | OP |
| `/tpa <jogador>` / `/tpa enviar <jogador>` | `""` | todos |
| `/tpaccept [jogador]` / `/tpdeny [jogador]` | `""` | todos |
| `/tptoggle` | `""` | todos |
| `/home [nome]` / `/homes [página]` | `""` | todos |
| `/home <jogador> <home pública>` | `""` | todos |
| `/publica <nome>` ou `/home publica <nome>` | `""` | todos |
| `/privar <nome>` ou `/home privada <nome>` | `""` | todos |
| `/sethome [nome]` / `/delhome <nome>` | `""` | todos |
| `/sudo <jogador> <mensagem ou /comando>` | `essentials.sudo` | OP |
| `/tag <jogador> [grupo]` | `essentials.tag` | OP |
| `/iteminfo` | `essentials.iteminfo` | OP |
| `/worldborderset <mundo> <tamanho> <x> <z> <tempo>` | `essentials.worldborderset` | OP |
| `/whitelist <ligar\|desligar\|adicionar\|remover\|listar>` | `essentials.whitelist` | OP |
| `/mobspawner <jogador\|todos> <tipo> <quantia>` | `essentials.mobspawner` | OP |
| `/essentials reload` | `essentials.admin` | OP |

## Permissões

Outras permissões: `essentials.banitem.bypass`, `essentials.craft.bypass`, `essentials.forjado` (OP).

Permissão `""` nos arquivos de `comandos` libera o comando para todos.

Para mudar uma permissão, edite `permissoes` no arquivo do comando, em `comandos`.

## Cor do nome (/nick)

`/nick <cor>` muda só a cor do nome do próprio jogador; o nome continua o mesmo, e qualquer outro texto (ou negrito, clique etc.) é recusado. `/nick resetar` volta ao normal.

| Exemplo | Resultado |
|---|---|
| `/nick &e` | cor do jogo (`&0` a `&f`) |
| `/nick &#FFA600` ou `/nick #FFA600` | hexadecimal |
| `/nick <yellow>`, `/nick <#FFA600>` | MiniMessage |
| `/nick <gradient:#FFA600:#FF5555>`, `/nick <rainbow>` | degradê ou arco-íris no nome inteiro |
| `/nick &eSte&cve` | mais de uma cor, escrevendo o próprio nome |

- A cor só aparece onde você colocar `%essentials_nick%` (precisa do PlaceholderAPI): no chat, no scoreboard (`sistemas/scoreboard.yml`) etc. Quem não tem cor aparece com o nome normal. Um placeholder personalizado chamado `nick` vale no lugar dele.
- No nChat, escreva `%essentials_nick%` no lugar de `{sender}` no formato do canal, sem chaves.
- A cor fica no banco de dados (tabela `nicks`). Quem perde a permissão volta ao nome normal, e a cor volta junto com a permissão.

## Whitelist

Com a whitelist ligada, só entram os jogadores da lista e os OPs; o estado (`whitelist-ativado`) e a mensagem (`whitelist-mensagem`) ficam em `config.yml`, e os nomes no banco de dados. `on`, `off`, `add`, `remove` e `list` também são aceitos. O `/whitelist` do Minecraft continua em `/minecraft:whitelist`.
