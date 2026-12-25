# Configuração

[← Voltar ao início](../../README.md)

Todos os arquivos já vêm com um comentário em cima de cada opção; aqui fica o que vale saber além deles.

## Idioma

Tudo existe em português e em inglês: pastas, nomes de arquivos, opções, comentários, textos, comandos e console.
A escolha fica no começo da `config.yml`; reinicie o servidor depois de mudar.

```yaml
idioma: "pt-BR"     # ou "en-US"
```

Para começar um servidor novo já em inglês, crie `plugins/Essentials/config.yml` só com a linha `language: "en-US"` antes de ligar.

Ao mudar de idioma (e ao atualizar de uma versão anterior), o plugin converte os arquivos que já existem:

- Pastas, arquivos, nomes das opções e comentários passam para o idioma escolhido.
- Os textos que ainda são os originais do plugin são traduzidos. **O que você escreveu fica como está**, inclusive nomes de kits, warps e menus.
- Os nomes de comandos que ainda são os originais também mudam (`/luz` vira `/light`, `/bigorna` vira `/anvil`). Confira os menus e
  outros plugins que usam esses comandos.
- **As permissões não mudam**: são as mesmas nos dois idiomas.
- Os placeholders valem nos dois idiomas: `{jogador}` e `{player}` são a mesma coisa.

## Arquivos no servidor

```
plugins/Essentials/
├── config.yml          # configurações gerais: servidor, boas vindas, mundos, itens, economia...
├── comandos/           # um arquivo por comando; alguns juntam comandos parecidos:
│   ├── home.yml        # homes e os limites por permissão
│   ├── kit.yml         # /kit, /verkit, /createkit, /editarkit e /delkit
│   ├── loja.yml        # /loja, /vip, /setloja e /setlojavip
│   ├── potion.yml      # /potion e /stack
│   ├── spawn.yml       # /spawn, /setspawn e /setspawnvip
│   ├── teleporte.yml   # /tp e /tphere
│   ├── tpa.yml         # /tpa, /tpaccept, /tpdeny e /tptoggle
│   ├── warp.yml        # /warp, /setwarp e /delwarp
│   └── ...
├── sistemas/           # o que você liga, desliga e ajusta
│   ├── anuncios.yml    # anúncios automáticos
│   ├── scoreboard.yml  # scoreboard lateral, um por mundo
│   ├── spawner.yml     # item, chance ao quebrar, nomes e texturas dos spawners
│   ├── stack.yml       # stack de mobs de spawner e de itens no chão
│   └── tab.yml         # lista de jogadores: cabeçalho, rodapé e grupos
├── personalizados/     # o que você cria
│   ├── comandos.yml    # comandos personalizados
│   ├── placeholders.yml # placeholders personalizados
│   └── menus/          # menus personalizados, um arquivo cada
├── kits/               # um arquivo por kit
├── warps/              # um arquivo por warp
└── dados/              # o que o plugin salva sozinho; não precisa abrir
    ├── database.db     # homes, uso dos kits, preferências, cores do /nick e whitelist (com SQLite)
    └── locations.yml   # spawns e lojas
```

## Formato dos arquivos

Nos arquivos, todo texto fica entre aspas duplas (`usar: "essentials.back"`); números e `true`/`false` ficam sem aspas. Ao ligar, o plugin passa para esse formato os arquivos que usam aspas simples ou nenhuma, sem mudar os valores. Dentro das aspas duplas, `\"` é uma aspa e `\\` é uma barra invertida. Só os itens de kit em texto (`{DataVersion:...}`) continuam entre aspas simples, porque já têm aspas duplas dentro.

- PlaceholderAPI é opcional: se estiver instalado, as mensagens aceitam `%placeholders%`.
- O spawn VIP vale também ao entrar, ao morrer e ao cair no void; sem ele definido, todos vão para o spawn normal.
- O antigo `comandos/setspawn.yml` passa sozinho para dentro do `spawn.yml`, com os mesmos valores.
- Os locais salvos (spawns e lojas) ficam em `dados/locations.yml`; um `spawn-local.yml` antigo é convertido sozinho.
- Todos os comandos vêm com `outros-nomes` de exemplo nos arquivos de `comandos`; `[]` = nenhum.

`/essentials reload` aplica tudo, exceto mudanças em `idioma`, `comando` e `outros-nomes` e a ativação de um
comando que estava desativado quando o servidor ligou. Essas exigem reiniciar.

## Opções do config.yml

| Seção | O que faz | Permissão |
|---|---|---|
| `motd-...` | Texto na lista de servidores; `motd-manutencao` vale com a whitelist ligada | |
| `vagas-...` | Limite de jogadores com `vagas-reservadas` guardadas (300 e 10: os demais entram até 290) | `essentials.vagas.bypass` entra sempre |
| `boas-vindas-...` | Título, actionbar, chat e comandos da primeira entrada. O chat é uma lista: cada `- "..."` é uma linha e `- ""` é uma linha em branco | |
| `voar-mundos-proibidos` / `voar-regioes-proibidas` | Mundos e regiões do WorldGuard sem voo no sobrevivência e aventura | `essentials.fly.bypass` |
| `explosao-mundos-protegidos` | Mundos onde explosões não quebram blocos | |
| `hat-itens-bloqueados` | Itens que o `/hat` não aceita | |
| `desativar-conquistas` | Ninguém ganha conquistas, em nenhum mundo; o livro de receitas continua funcionando | |
| `elevador-...` | Elevador de blocos de ferro ([veja como usar](sistemas.md#elevador)) | |
| `perda-ao-morrer` | Desconta uma porcentagem do money ao morrer; vale a maior `ordem` que o jogador tiver | a de cada item de `porcentagens` |

`voar-regioes-proibidas` precisa do WorldGuard (`__global__` = fora de qualquer região) e `perda-ao-morrer`
precisa do Vault com um plugin de economia. Sem eles, essas duas opções não fazem nada.
OPs têm todas as permissões, então passam pelos bloqueios e recebem a porcentagem da maior `ordem`.

Um comando de boas vindas como `kit inicial` exige um kit com esse nome (`/createkit`) e `permissao: ""`. Por padrão a lista vem vazia.

Uma `config.yml` de uma versão anterior é reorganizada sozinha ao ligar: os valores são mantidos e a
anterior fica em `config-antigo.yml` (ou `config-antigo-v<versão>.yml`, se aquele já existir; em inglês, `config-old.yml`). No formato com
`prefixo`, o `{prefix}` também sai dos arquivos de `comandos`.

## Banco de dados

As homes, o uso dos kits, as preferências, as cores do `/nick` e a whitelist ficam no banco de dados escolhido no começo da `config.yml`:

| `banco-tipo` | Quando usar |
|---|---|
| `"SQLITE"` | padrão, já funciona sozinho; arquivo `plugins/Essentials/dados/database.db` |
| `"MYSQL"` | MySQL ou MariaDB; preencha host, porta, nome, usuário, senha e número de conexões |

- Trocar de banco exige reiniciar o servidor.
- Todas as gravações acontecem fora da thread principal e em ordem, e as homes ficam em memória: nenhum comando espera o disco.
- Com um MySQL compartilhado por mais de um servidor, as homes de quem entra são relidas do banco no login.
- O pool de conexões é o HikariCP, que o servidor baixa sozinho na primeira inicialização.

> [!IMPORTANT]
> O plugin não faz backup sozinho. O SQLite usa 3 arquivos juntos (`database.db`, `database.db-wal` e `database.db-shm`), o que evita perda de
> dados se o servidor cair. Nunca apague o `-wal` e, ao fazer backup, copie os três com o servidor desligado.

## Onde cada coisa é salva

| O quê | Onde |
|---|---|
| Homes | banco de dados |
| Quem já pegou cada kit, e quando | banco de dados, tabela `kit_claims` |
| Whitelist | banco de dados, tabela `whitelist` |
| Escolhas do `/tptoggle` e do `/luz` | banco de dados, tabela `player_prefs` |
| Cor do `/nick` | banco de dados, tabela `nicks` |
| Spawns e lojas | `dados/locations.yml` |
| Local do `/back` | só em memória: some quando o servidor reinicia |

Os dados de versões anteriores (inclusive o `whitelist.yml`, que vira `whitelist.yml.importado`) são migrados sozinhos na primeira inicialização.

## Proteção de comandos

Vem desligada. Com `protecao-comandos-ativado: true` na `config.yml`, os jogadores só usam o que você liberar; o resto recebe o erro de
comando desconhecido e some do autocompletar. `plugin:comando` é sempre negado.

| Opção | O que faz |
|---|---|
| `protecao-comandos-permitidos` | comandos liberados para todos; aceita `*` no final |
| `protecao-comandos-plugins` | libera todos os comandos de um plugin |
| `protecao-comandos-bloqueados` | esconde comandos mesmo de plugins liberados, até para a staff (por padrão, o `/tag`) |
| `protecao-comandos-staff-...` | listas a mais para quem tem `protecao-comandos-staff-permissao` |

Quem tem a permissão `permissao-admin` (e os OPs) não é limitado.

## Atualizar sem apagar arquivos

Ao ligar e no `/essentials reload`, cada opção que falta em um arquivo é escrita nele, com o comentário e no lugar
certo. As linhas que já estavam lá (valores, comentários e ordem) não mudam, e o console mostra o que entrou.
Vale para `config.yml` e os arquivos de `comandos` e `sistemas`.

Quem vem de uma versão com todos os arquivos soltos na pasta não precisa mover nada: ao ligar, o plugin leva cada um para a
pasta certa, sem mudar o conteúdo. Se já houver um no lugar novo, vale o novo e o console avisa. Se algum não puder ser
movido (aberto em outro programa, por exemplo), o plugin não liga e diz qual foi, em vez de começar com um vazio.
Para voltar a uma versão anterior do plugin, coloque os arquivos de volta onde estavam, com o servidor desligado.

Itens de lista própria do servidor não voltam depois de apagados: grupos do `tab.yml`, mundos do `scoreboard.yml`,
grupos de chance do `spawner.yml`, ranks de `perda-ao-morrer`, apelidos de poções, anúncios, comandos e placeholders personalizados.
Já uma opção apagada volta com o valor padrão; para desligar, use `false` ou `""`.
