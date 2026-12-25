# Kits, homes e warps

[← Voltar ao início](../../README.md)

Cada kit e cada warp tem o próprio arquivo; as homes ficam no banco de dados.

## Kits

Cada kit é um arquivo em `plugins/Essentials/kits/<nome>.yml`:

```yaml
nome: "bedrock"
nome-exibido: "Bedrock"                  # aceita cores com &
permissao: "essentials.kit.bedrock"      # "" = todos
espera: 86400                            # segundos (ou "1d", "12h"...)
itens:                                   # um item por linha
  - "rO0ABXNyABpvcmcu..."
```

- O nome do kit é o nome do arquivo, e a linha `criado` é preenchida pelo plugin.
- Depois de editar na mão, use `/essentials reload`.
- Também são lidos os itens no formato Java antigo (`rO0AB...`) e em texto (`'{DataVersion:4671,components:{...},count:1,id:"minecraft:stick"}'`,
  sempre entre aspas simples), e os formatos podem ser misturados. Ao salvar o kit pelo jogo, todos passam para o formato do Paper.
- Um item feito em uma versão do Minecraft mais nova que a do servidor é recusado: o kit fica de fora e o console mostra o erro.
- Um `kits-criados.yml` antigo é incorporado aos kits e apagado.

Tempo dos kits: `s` segundos, `min` minutos, `h` horas, `d` dias, `m` meses (30 dias).

## Homes

`/home` (ou `/homes`) mostra a lista das homes em páginas. Clicar em uma home vai até ela, e passar o mouse mostra o nome e se ela é privada ou pública. Os textos ficam em `homes.mensagens` do `comandos/home.yml`, e a quantidade por página em `homes.por-pagina`.

Toda home nasce **privada**. `/publica <nome>` (ou `/home publica <nome>`) deixa qualquer jogador ir até ela com `/home <jogador> <nome>`, mesmo com o dono offline; `/privar <nome>` (ou `/home privada <nome>`) fecha de novo. Mover a home com `/sethome` mantém a escolha. Quem tenta ir a uma home privada recebe a mesma resposta de uma que não existe.

## Warps

Cada warp é um arquivo em `plugins/Essentials/warps/<nome>.yml`:

```yaml
# (o arquivo criado pelo plugin já vem com um comentário em cima de cada opção)
nome: "arena"
permissao: "essentials.warp.arena"    # "" = todos
chat: "&aVocê foi teleportado para a warp {warp}"
titulo: "&aVocê foi teleportado"
actionbar: "&aVocê foi teleportado"
local: "mapa;4002.49;117.0;3998.42;0.15;-1.44"   # mundo;x;y;z;yaw;pitch
espera: 0                             # segundos de espera
som: "NONE"                           # ex. ENTITY_ENDERMAN_TELEPORT
particula: "NONE"                     # ex. PORTAL
```

Warps e kits novos são criados com comentários, a partir de `modelos`, em `src/main/resources/idiomas`. Os arquivos antigos sem nenhum comentário recebem os mesmos ao ligar o servidor, sem mudar os valores; quem já tem comentários próprios fica como está, e os comandos do jogo só trocam os valores.

O modelo das warps novas fica em `comandos/warp.yml` (`modelo`). Um `warps.yml` antigo é convertido sozinho, com as warps liberadas para todos.
