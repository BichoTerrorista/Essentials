# Rede Velocity

[← Voltar ao início](../../README.md)

O `/lobby` e o `/online` conversam com o proxy sem precisar de nada instalado nele.

## /lobby em uma rede Velocity

Coloque a jar em cada servidor onde o `/lobby` deve funcionar e escreva em `comandos/lobby.yml` os nomes dos
lobbies como estão no `velocity.toml`, que precisa ter `bungee-plugin-message-channel = true` (o padrão).
Se um lobby estiver cheio ou desligado, o próximo da lista é tentado depois de 5 segundos.
O Essentials não é instalado no Velocity.

## /online em uma rede Velocity

Mostra cada servidor do `velocity.toml` com os jogadores dele, pelo mesmo canal do `/lobby`. Em `comandos/online.yml`,
`servidores-ocultos` esconde servidores (ex.: o de login) e `mostrar-servidores: false` volta a mostrar só o atual.
Em `nomes-dos-servidores` você escolhe o nome e a cor de cada um.
O vanish só é descontado no servidor onde o comando foi usado: nos outros, o Velocity conta todos.
