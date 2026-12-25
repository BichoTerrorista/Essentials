# Menus, comandos e placeholders personalizados

[← Voltar ao início](../../README.md)

Tudo o que você cria fica em `plugins/Essentials/personalizados`.

## Menus personalizados

Cada menu é um arquivo em `plugins/Essentials/personalizados/menus/` (vem com o `MenuCash.yml` de exemplo):

```yaml
comando: "lojacash|shop"            # comandos que abrem, separados por |. "" = só abre pelo "abrir:" de outro menu
permissao: ""                       # "" = todos
titulo: "&8[&6Loja Cash&8] &nMenu da loja"
tamanho: 36                         # 9, 18, 27, 36, 45 ou 54
itens:
  tags:                             # nome livre
    slot: 10                        # começa em 0
    clique-esquerdo: "/tags"
    clique-direito: ""              # "" = não faz nada
    material: "NAME_TAG"            # ou o código de uma textura de cabeça
    nome: "&e&lLOJA DAS TAGS"
    brilho: true
    descricao:
      - "&7Clique para ver a loja"
```

- `"/comando"`: o jogador executa, com as permissões dele. Não aparece "issued server command" no console.
- `"console: comando"`: o console executa, sem barra. `{jogador}` é o nome de quem clicou.
- `"abrir: arquivo.yml"` (ou `"open: arquivo.yml"`): abre outro menu da pasta, sem usar comando. A `permissao` do outro menu continua valendo.
- O formato antigo (`sudo {player} /comando`) continua aceito, e os menus antigos são passados para o novo ao ligar o servidor.
- Depois de executar um comando, o menu fecha, a não ser que o comando tenha aberto outro.
- Um menu pode usar o nome de um comando do plugin: com `kit` em `comando`, `/kit` abre o menu e `/kit <nome>` continua pegando o kit.
- Mudanças valem com `/essentials reload`; um nome novo em `comando` só depois de reiniciar.
- Menus sem comentários no começo das linhas recebem os do exemplo ao ligar o servidor, sem mudar valores, ordem nem os comentários entre os itens.

## Comandos personalizados

Ficam em `plugins/Essentials/personalizados/comandos.yml`, um bloco por comando dentro de `comandos:`. Opção vazia ou apagada não é usada:

```yaml
comandos:
  c1:                                 # nome livre, sem repetir
    comando: "fazenda|roca"           # comando e outros nomes, separados por |
    permissao: ""                     # "" = todos
    actionbar: ""
    titulo: ""
    chat: "&aIndo para a fazenda, {jogador}!"
    transmissao:                      # o mesmo, para todos os jogadores online
      actionbar: ""
      titulo: ""
      chat: ""
    forcar-comando: "/irwarp fazenda" # o jogador executa este comando
    som: "ENTITY_PLAYER_LEVELUP"
    precisa-argumento: false          # true = exige um texto depois do comando
    uso: "&cUse: /fazenda"            # enviada quando falta o texto
```

- `{jogador}` é o jogador e `{args}` é o que ele escreveu depois do comando. As mensagens aceitam também os placeholders do PlaceholderAPI.
- O `forcar-comando` é executado com as permissões do próprio jogador. Se ele voltar para o mesmo comando, é ignorado, com um aviso no console.
- O nome de um comando que o plugin já tem não pode ser usado (aparece um aviso no console).
- Mudanças valem com `/essentials reload`; um nome novo em `comando` só depois de reiniciar.

## Placeholders personalizados

Ficam em `plugins/Essentials/personalizados/placeholders.yml` e, com o PlaceholderAPI instalado, valem em qualquer plugin que aceite placeholders:

```yaml
placeholders:
  custom1:                            # nome livre, sem repetir
    nome: "status_voo"                # vira %essentials_status_voo%
    origem: "%player_is_flying%"      # decide qual dos dois textos aparece
    texto-vazio: "&7No chão"          # origem vazia, false, no, não ou de um plugin que não está instalado
    texto-preenchido: "&aVoando"      # origem com qualquer outro valor
```

Mudanças e placeholders novos valem com `/essentials reload`.
