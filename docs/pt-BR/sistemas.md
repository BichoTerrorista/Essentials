# Sistemas

[← Voltar ao início](../../README.md)

O que você liga, desliga e ajusta em `plugins/Essentials/sistemas` e na `config.yml`.

## Tab e scoreboard por mundo

`sistemas/tab.yml` cuida da lista de jogadores (Tab): `cabecalho`, `rodape` e a seção `grupos`, com prefixo e sufixo
na lista (`tab-prefixo`/`tab-sufixo`) e acima da cabeça (`tag-prefixo`/`tag-sufixo`). O grupo do jogador é o
principal dele no LuckPerms (ou no Vault), com o mesmo nome; sem plugin de permissões vale a permissão
`group.<nome>`; quem não casa com nenhum usa `_DEFAULT_`. A ordem da seção também ordena a lista
(`ordenar-por-grupo`).

`sistemas/scoreboard.yml` é o scoreboard lateral, e cada mundo pode ter o seu: a seção `mundos` usa o nome do mundo
como chave (maiúsculas não importam), com `titulo` e `linhas` próprios (no máximo 15). O mundo que não está
na lista usa o `padrao` (apagar a seção de um mundo basta para ele voltar ao `padrao`), e o que faltar
em um mundo vem do `padrao`. Só existe um `ativado`, no começo do arquivo. Ao mudar de mundo o jogador vê o scoreboard do novo na hora.

Nos dois arquivos valem `&`, `&#RRGGBB`, degradê (`<#FFA600>texto</#DBDBDB>`), os placeholders `{jogador}`,
`{online}`, `{ping}` e `{mundo}` e, com o PlaceholderAPI, qualquer `%placeholder%`. `ativado: false` desliga o
sistema (o jogador volta ao scoreboard normal do servidor) e `/essentials reload` aplica as mudanças.
Cada jogador passa a ter um scoreboard próprio do Essentials; se outro plugin (como o TAB) também cuida da
lista ou do scoreboard, desligue um dos dois. Não funciona em servidores sem scoreboards por jogador (Folia).

## Anúncios automáticos

Ficam no `sistemas/anuncios.yml`, e `/essentials reload` aplica as mudanças. Vêm desligados: edite os exemplos e coloque `ativado: true`.

| Opção | O que faz |
|---|---|
| `ativado` | liga ou desliga todos |
| `aleatorio` | `true` sorteia; `false` segue a `ordem` de cada um |
| `intervalo` | segundos entre um anúncio e outro |
| `chat` | lista de linhas; `- ""` é uma linha em branco e `[]` não envia |
| `titulo` | `"título\nl subtítulo"`; `""` não mostra |
| `actionbar` | uma linha; `""` não mostra |
| `som` | ex.: `ENTITY_PLAYER_LEVELUP`; `""` não toca |

Um anúncio só volta depois que todos os outros apareceram, e nunca sai duas vezes seguidas, mesmo no aleatório.
A quebra de linha pode ser `\nl`, `/nl` ou `<nl>`. Links com `https://` no chat são clicáveis.

## Spawners

`/mobspawner <jogador|todos> <tipo> <quantia>` (`essentials.mobspawner`). Item, chances, nomes e texturas ficam em `sistemas/spawner.yml`. Quebrar um spawner com Toque Suave sempre faz o item dele cair no chão. Com `ativado: false` na seção `chances` do `spawner.yml`, ele cai sempre; com `true`, cai só conforme a porcentagem (`chance`) do grupo de maior `ordem` entre as permissões do jogador em `chances` (quem não tem nenhuma dessas permissões não o recebe, e quando não cai o spawner se perde). Quem atualiza de uma versão antiga não perde nada: o valor de `Spawner silktouch` da `config.yml` é levado para o `spawner.yml` uma vez, e a linha sai da `config.yml`. `ativado: false` em `comandos/mobspawner.yml` desliga o sistema inteiro. Com `cabeca-personalizada: true`, o item tem a aparência da cabeça do mob, mas não é um bloco: o clique no chão já coloca o spawner, sem a cabeça aparecer antes (agachado, também sobre baús e portas). Todos os mobs já vêm com cabeça e nome; o que faltar no `spawner.yml` do servidor é completado pelo que vem dentro do plugin, então não é preciso apagar o arquivo ao atualizar.

## Stack de mobs e de itens

Tudo fica no `sistemas/stack.yml`, e `/essentials reload` aplica as mudanças também no que já está no mundo.

- **Mobs:** os que nascem de spawner se juntam em um só, com a quantidade em cima. Cada morte tira um mob por spawner no chunk e
  multiplica drops e XP. Equipamento e itens que não empilham nunca são multiplicados, e o mob do stack não pega itens do chão.
  `/kill` e o void removem o stack todo.
- **Itens:** itens iguais próximos viram um só, que pode passar de 64. Jogadores e funis pegam o que couber e o resto fica no chão;
  mobs não pegam itens de um stack maior que um pack. Itens de outros plugins (com nome próprio, dono ou que não podem ser pegos) ficam de fora.

O plugin `StackMobs` separado não é mais necessário: os stacks que ele criou continuam valendo. Com os dois instalados, o Essentials
deixa os mobs com ele e avisa no console. Um plugin que recolhe itens do chão sozinho (ímã, por exemplo) só enxerga um pack do stack,
e o resto se perde: nesse caso use `ativado: false` na seção `itens`. Pelo mesmo motivo, recolha os itens do chão antes de remover o Essentials.

## Elevador

Blocos de ferro na mesma coluna, com dois blocos de ar em cima de cada um. Pular sobe um andar; agachar desce um.
A bossbar com o andar só aparece quando existe outro andar acima ou abaixo. Bloco, distância, espera, textos, cor e som
ficam nas opções `elevador-...` da `config.yml`. Não use junto com o plugin `Elevador` separado: os dois agiriam ao mesmo tempo.

## Encantamentos acima de 10

O jogo só tem nome para os níveis de 1 a 10 e mostra `enchantment.level.100` acima disso. Nesses itens o
plugin esconde as linhas de encantamento do jogo e escreve as próprias na descrição (com `numero`, em todos os itens encantados), conforme
`encantamento-nivel` na `config.yml`: `romano`, `numero` ou `desligado`. Itens que já existiam são
corrigidos ao entrar no servidor ou ao passar o item pela barra de atalhos.
