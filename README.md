# Essentials

Comandos essenciais para Paper de 1.21 até 26.x, cada um com o próprio arquivo de configuração.

## Versões

O plugin é compilado para Java 21 contra a API do Paper 1.21, então roda em servidores com Java 21 (1.21.x) e Java 25 (26.x). O que só existe em versões novas fica em classes à parte (essentials.compat), escolhidas na inicialização conforme o servidor:

| Recurso | Versões novas | Versões antigas |
|---|---|---|
| /workbench e /bigorna | menus do jogo, 1.21.4+ (devolvem os itens ao fechar) | mesa e bigorna comuns |
| Regras de jogo (respawn imediato, ciclo do dia) | GameRules (26.1+) | GameRule |
| Cabeça com textura no spawner | componentes de item (1.21.3+) | spawner comum, sem textura |
| /iteminfo (model data) | componente (1.21.5+) | número |
| Slots acima do limite | PlayerServerFullCheckEvent (1.21.6+) | PlayerLoginEvent |

O build usa o Paper 26.3 só para rodar os testes e o `runServer`.

## Build

```powershell
.\gradlew.bat build
```

A jar fica em `build/libs/Essentials-<versão>.jar`.

## Ofuscar antes de liberar

```powershell
.\gradlew.bat obfuscatedJar
```

Gera `build/libs/Essentials-<versão>-obf.jar` com o ProGuard (regras em
`config/proguard-rules.pro`); essa é a jar a distribuir, não a de `build`.

Só o código principal (compilado contra a API 1.21) é ofuscado; as classes de compatibilidade
com versões novas (`modern`, `modern26`) e a metade do Velocity entram sem alteração — ofuscá-las
travou o carregamento em todo servidor testado (`VerifyError`, bug aberto do ProGuard com
`catch (A | B e)`, ainda sem correção na versão 7.10). O código principal evita esse padrão por
causa disso; ao adicionar uma classe nova, prefira dois `catch` separados a um `catch (A | B e)`.

Ficam sem ofuscar, porque são lidos pelo nome: `essentials.Essentials` (plugin.yml),
`essentials.velocity.EssentialsVelocity` (velocity-plugin.json) e as classes de
`essentials.compat.modern` (carregadas por `Class.forName` em tempo de execução).

Guarde `build/proguard/mapping-<versão>.txt` de cada versão publicada, fora do repositório
público: é o único jeito de traduzir de volta um stack trace que alguém mande depois.

## Arquivos no servidor

```
plugins/Essentials/
├── config.yml          # configurações gerais: servidor, boas vindas, mundos, itens, economia...
├── spawner.yml         # item, chance ao quebrar (Ativar), nomes e texturas dos spawners
├── tab.yml             # lista de jogadores: cabeçalho, rodapé e grupos
├── scoreboard.yml      # scoreboard lateral, um por mundo
└── comandos/
    ├── gamemode.yml    # ativado, comando, aliases, permissões, mensagens e modos
    ├── spawn.yml
    ├── setspawn.yml
    ├── luz.yml
    ├── hat.yml
    ├── back.yml
    ├── bigorna.yml
    ├── clearchat.yml
    ├── compactar.yml   # inclui a lista de compactação
    ├── derreter.yml    # inclui precisa-carvao
    ├── echest.yml
    ├── editaritem.yml
    ├── enchant.yml
    ├── feed.yml
    ├── fly.yml
    ├── giveall.yml
    ├── god.yml
    ├── heal.yml
    ├── invsee.yml
    ├── kit.yml       # /kit, /verkit, /createkit, /editarkit e /delkit
    ├── lobby.yml     # lista Lobbies
    ├── online.yml
    ├── ping.yml
    ├── potion.yml    # /potion e /stack, com Stack limite
    ├── skull.yml
    ├── trash.yml
    ├── vanish.yml
    ├── workbench.yml
    ├── home.yml        # /home, /homes, /sethome, /delhome e os limites de homes
    ├── tpa.yml         # /tpa, /tpaccept, /tpdeny e /tptoggle
    ├── teleporte.yml   # /tp e /tphere
    └── warp.yml        # /warp, /warp list, /setwarp e /delwarp
```

## Comandos

| Comando | Permissão padrão (configurável) | Quem tem |
|---|---|---|
| `/gm <modo>` (`/gamemode`) | `essentials.gamemode` | OP |
| `/gm <modo> <jogador>` | `essentials.gamemode` + `essentials.gamemode.outros` | OP |
| `/spawn` | `""` | todos |
| `/setspawn` | `essentials.setspawn` | OP |
| `/luz` | `""` | todos |
| `/hat` | `essentials.hat` | OP |
| `/tp <jogador>` / `/tp <jogador> <destino>` | `essentials.tp` / `essentials.tp.outros` | OP |
| `/tphere <jogador>` | `essentials.tphere` | OP |
| `/warp <nome>` / `/warp list` | `""` | todos |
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
| `/createkit <nome> <display> <tempo>` | `essentials.createkit` | OP |
| `/editarkit items\|display\|delay` (`/kitedit`) | `essentials.editarkit` | OP |
| `/delkit <nome>` | `essentials.delkit` | OP |
| `/tpa <jogador>` / `/tpa enviar <jogador>` | `""` | todos |
| `/tpaccept [jogador]` / `/tpdeny [jogador]` | `""` | todos |
| `/tptoggle` | `""` | todos |
| `/home [nome]` / `/homes` | `""` | todos |
| `/sethome [nome]` / `/delhome <nome>` | `""` | todos |
| `/essentials reload` | `essentials.admin` | OP |

A lista da whitelist (tabela `whitelist`) e as escolhas dos jogadores no `/tptoggle` e no `/luz` (tabela `player_prefs`) também ficam no banco de dados; o `whitelist.yml` e os dados antigos do jogador são migrados sozinhos na primeira inicialização (o arquivo vira `whitelist.yml.importado`). O local do `/back` fica só em memória: some quando o servidor reinicia. Quem já pegou cada kit (e quando) fica no banco de dados, na tabela `kit_claims`, junto com as homes: não cria outro arquivo YAML. Quem já tinha pegado um kit numa versão anterior é migrado sozinho. Tempo dos kits: `s` segundos, `min` minutos, `h` horas, `d` dias, `m` meses (30 dias). 

Cada kit é um arquivo em `plugins/Essentials/kits/<nome>.yml`:

```yaml
Name: bedrock
Display: Bedrock          # aceita cores com &
Permission: essentials.kit.bedrock   # "" = todos
Delay: 86400              # segundos (ou 1d, 12h...)
Items:                    # um item por linha
- rO0ABXNyABpvcmcu...
```

O nome do kit é o nome do arquivo. Arquivos no formato Java antigo (`rO0AB...`) são lidos; ao salvar o kit pelo jogo, os itens passam para o formato do Paper. Depois de editar na mão, use `/essentials reload`. A linha `Criado` é preenchida pelo plugin. Um `kits-criados.yml` antigo é incorporado aos kits e apagado.

Outras permissões: `essentials.banitem.bypass`, `essentials.craft.bypass`, `essentials.forjado` (OP).

Permissão `""` nos arquivos de `comandos` libera o comando para todos.
PlaceholderAPI é opcional: se estiver instalado, as mensagens aceitam `%placeholders%`.
Os locais salvos (o spawn) ficam em `locations.yml`; um `spawn-local.yml` antigo é convertido sozinho.
Todos os comandos vêm com `aliases` de exemplo nos arquivos de `comandos`; `[]` = nenhum.

`/essentials reload` aplica tudo, exceto mudanças em `comando` e `aliases` e a ativação de um
comando que estava desativado quando o servidor ligou. Essas exigem reiniciar.

## Opções do config.yml

| Seção | O que faz | Permissão |
|---|---|---|
| `Motd ...` | Texto na lista de servidores; `Motd manutencao` vale com a whitelist ligada | |
| `Vagas ...` | Limite de jogadores com `Vagas reservadas` guardadas (300 e 10: os demais entram até 290) | `essentials.vagas.bypass` entra sempre |
| `Boas vindas ...` | Título, actionbar, chat e comandos da primeira entrada | |
| `Voar proibidos` / `Regiao voar proibidos` | Mundos e regiões do WorldGuard sem voo no sobrevivência e aventura | `essentials.fly.bypass` |
| `WorldExplode blacklist` | Mundos onde explosões não quebram blocos | |
| `Hat bloqueados` | Itens que o `/hat` não aceita | |
| `lose-on-death` | Desconta uma porcentagem do money ao morrer; vale o maior `order` que o jogador tiver | a de cada item de `percents` |

`Regiao voar proibidos` precisa do WorldGuard (`__global__` = fora de qualquer região) e `lose-on-death`
precisa do Vault com um plugin de economia. Sem eles, essas duas opções não fazem nada.
OPs têm todas as permissões, então passam pelos bloqueios e recebem a porcentagem do maior `order`.

Um comando de boas vindas como `kit inicial` exige um kit com esse nome (`/createkit`) e `Permission: ""`. Por padrão a lista vem vazia.

Uma `config.yml` de uma versão anterior é reorganizada sozinha ao ligar: os valores são mantidos e a
anterior fica em `config-antigo.yml` (ou `config-antigo-v<versão>.yml`, se aquele já existir). No formato com
`prefixo`, o `{prefix}` também sai dos arquivos de `comandos`.

## /lobby em uma rede Velocity

A mesma jar tem as duas metades. Coloque-a na pasta `plugins` do **Velocity** e na de cada servidor
onde o `/lobby` deve funcionar, e escreva em `comandos/lobby.yml` os nomes dos lobbies como estão no
`velocity.toml`. O proxy tenta na ordem da lista e pula os desligados ou cheios.
A metade do Velocity exige Velocity 4.x (Java 25).

## Como adicionar um comando

1. Criar `src/main/resources/comandos/<nome>.yml` com `ativado`, `comando`, `aliases`,
   `permissoes.usar`, `permissoes.outros` e `mensagens`.
2. Criar uma classe que estende `FeatureCommand` (use `GameModeCommand` como modelo).
3. Adicionar a classe à lista `commands` em `Essentials#onEnable`.

## Warps

Cada warp é um arquivo em `plugins/Essentials/warps/<nome>.yml`:

```yaml
Name: arena
Permission: essentials.warp.arena   # '' = todos
Chat: §aVocê foi teleportado para a warp arena
Title: §aVocê foi teleportado
Actionbar: §aVocê foi teleportado
Location: mapa;4002.49;117.0;3998.42;0.15;-1.44   # mundo;x;y;z;yaw;pitch
Sound: NONE                          # ex. ENTITY_ENDERMAN_TELEPORT
Particula: NONE                      # ex. PORTAL
Tempo: 0                             # segundos de espera
```

O modelo das warps novas fica em `comandos/warp.yml` (`modelo`). Um `warps.yml` antigo é convertido sozinho, com as warps liberadas para todos.

## Homes

Ficam no banco de dados escolhido no começo do `config.yml`: **SQLite** (padrão, arquivo `plugins/Essentials/database.db`) ou **MySQL/MariaDB** (`Banco tipo: MYSQL`, com host, porta, nome, usuário, senha e número de conexões). O pool de conexões é o HikariCP, que o servidor baixa sozinho na primeira inicialização (`libraries` do `plugin.yml`). Com SQLite o banco usa 3 arquivos juntos (`database.db`, `database.db-wal` e `database.db-shm`), o que evita perda de dados se o servidor cair; copie os três ao fazer backup. Todas as gravações acontecem fora da thread principal e em ordem, e as homes ficam em memória, então nenhum comando espera o disco. Com MySQL compartilhado por mais de um servidor, as homes de quem entra são relidas do banco no login. Trocar de banco exige reiniciar o servidor. Mundos sem home: `Home blacklist world` em `config.yml`.

## Proteção de comandos

Na seção `PROTEÇÃO DE COMANDOS` da `config.yml`. Com `Protecao comandos ativar: true`, os jogadores só usam os comandos de `Protecao comandos permitidos` (curinga `*` no final) e os dos plugins de `Protecao comandos plugins`; o resto é negado com o erro de comando desconhecido e some do autocompletar. `plugin:comando` é sempre negado. Quem tem a permissão `permissao-admin` (e os OPs) passa direto, e quem tem `Protecao comandos staff permissao` ganha também as listas `staff`. Vem desligada por padrão; `Protecao comandos bloqueados` esconde comandos mesmo de plugins liberados (por padrão, o `/tag`, quando a proteção está ligada), e vale até para a staff.

## Sudo, tag, iteminfo, borda e whitelist

| Comando | Permissão | Padrão |
|---|---|---|
| `/sudo <jogador> <mensagem ou /comando>` | `essentials.sudo` | OP |
| `/tag <jogador> [grupo]` | `essentials.tag` | OP |
| `/iteminfo` | `essentials.iteminfo` | OP |
| `/worldborderset <mundo> <tamanho> <x> <z> <tempo>` | `essentials.worldborderset` | OP |
| `/whitelist <on\|off\|add\|remove\|list>` | `essentials.whitelist` | OP |

Com a whitelist ligada, só entram os jogadores da lista e os OPs; o estado (`Whitelist ativar`) e a mensagem (`Whitelist kick mensagem`) ficam em `config.yml`, e os nomes em `whitelist.yml`. O `/whitelist` do Minecraft continua em `/minecraft:whitelist`.

## Spawners

`/mobspawner <player|all> <tipo> <quantia>` (`essentials.mobspawner`). Item, chances, nomes e texturas ficam em `spawner.yml`. Quebrar um spawner com Toque Suave sempre faz o item dele cair no chão. Com `Ativar: false` na seção `Chances` do `spawner.yml`, ele cai sempre; com `true`, cai só conforme a porcentagem (`Chance`) do grupo de maior `Ordem` entre as permissões do jogador em `Chances` (quem não tem nenhuma dessas permissões não o recebe, e quando não cai o spawner se perde). Quem atualiza de uma versão antiga não perde nada: o valor de `Spawner silktouch` da `config.yml` é levado para o `spawner.yml` uma vez, e a linha sai da `config.yml`. `ativado: false` em `comandos/mobspawner.yml` desliga o sistema inteiro. Com `CustomSkull: true`, o item tem a aparência da cabeça do mob, mas não é um bloco: o clique no chão já coloca o spawner, sem a cabeça aparecer antes (agachado, também sobre baús e portas). Todos os mobs já vêm com cabeça e nome; o que faltar no `spawner.yml` do servidor é completado pelo que vem dentro do plugin, então não é preciso apagar o arquivo ao atualizar.

## Tab e scoreboard por mundo

`tab.yml` cuida da lista de jogadores (Tab): `Cabecalho`, `Rodape` e a seção `Grupos`, com prefixo e sufixo
na lista (`tabprefix`/`tabsuffix`) e acima da cabeça (`tagprefix`/`tagsuffix`). O grupo do jogador é o
principal dele no LuckPerms (ou no Vault), com o mesmo nome; sem plugin de permissões vale a permissão
`group.<nome>`; quem não casa com nenhum usa `_DEFAULT_`. A ordem da seção também ordena a lista
(`Ordenar por grupo`).

`scoreboard.yml` é o scoreboard lateral, e cada mundo pode ter o seu: a seção `Mundos` usa o nome do mundo
como chave (maiúsculas não importam), com `Titulo` e `Linhas` próprios (no máximo 15). O mundo que não está
na lista usa o `Padrao` (apagar a seção de um mundo basta para ele voltar ao `Padrao`), e o que faltar
em um mundo vem do `Padrao`. Só existe um `Ativar`, no começo do arquivo. Ao mudar de mundo o jogador vê o scoreboard do novo na hora.

Nos dois arquivos valem `&`, `&#RRGGBB`, degradê (`<#FFA600>texto</#DBDBDB>`), os placeholders `{player}`,
`{online}`, `{ping}` e `{world}` e, com o PlaceholderAPI, qualquer `%placeholder%`. `Ativar: false` desliga o
sistema (o jogador volta ao scoreboard normal do servidor) e `/essentials reload` aplica as mudanças.
Cada jogador passa a ter um scoreboard próprio do Essentials; se outro plugin (como o TAB) também cuida da
lista ou do scoreboard, desligue um dos dois. Não funciona em servidores sem scoreboards por jogador (Folia).

## Encantamentos acima de 10

O jogo só tem nome para os níveis de 1 a 10 e mostra `enchantment.level.100` acima disso. Nesses itens o
plugin esconde as linhas de encantamento do jogo e escreve as próprias na descrição (com `numero`, em todos os itens encantados), conforme
`Encantamento nivel` na `config.yml`: `romano`, `numero` ou `desligado`. Itens que já existiam são
corrigidos ao entrar no servidor ou ao passar o item pela barra de atalhos.
