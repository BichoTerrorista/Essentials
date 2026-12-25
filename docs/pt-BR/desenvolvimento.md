# Desenvolvimento

[← Voltar ao início](../../README.md)

Para quem quer compilar ou mexer no código.

## Build

```powershell
.\gradlew.bat build
```

A jar fica em `build/libs/Essentials-<versão>.jar`.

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

## Como adicionar um comando

1. Criar o arquivo nos três conjuntos de `src/main/resources/idiomas`, com as mesmas opções nas mesmas linhas:
   `pt-BR/comandos/<nome>.yml`, `en-US/commands/<nome>.yml` e `antigo/comandos/<nome>.yml` (uma cópia do `pt-BR`).
   Precisam ter `ativado`, `comando`, `outros-nomes`, `permissoes.usar`, `permissoes.outros` e `mensagens`.
   Se o nome em inglês for outro, acrescente-o em `ENGLISH_FILES`, na classe `Language`.
2. Acrescentar o caminho em português à lista `Dictionary.FILES`.
3. Criar uma classe que estende `FeatureCommand` (use `GameModeCommand` como modelo). No código, os nomes são sempre os em português.
4. Adicionar a classe à lista `commands` em `Essentials#onEnable`.
