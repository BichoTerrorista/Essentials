# Velocity network

[← Back to the start](../../README.en.md)

`/lobby` and `/online` talk to the proxy without anything installed on it.

## /lobby on a Velocity network

Put the jar on each server where `/lobby` should work and write in `commands/lobby.yml` the names of the lobbies as they are in
`velocity.toml`, which must have `bungee-plugin-message-channel = true` (the default). If a lobby is full or off, the next one is tried after 5 seconds.
Essentials is not installed on Velocity.

## /online on a Velocity network

Shows each server of `velocity.toml` with its players, through the same channel as `/lobby`. In `commands/online.yml`,
`hidden-servers` hides servers (e.g. the login one) and `show-servers: false` goes back to showing only this one.
`server-names` sets the name and color of each one.
Vanished players are only left out on the server where the command was used: on the others, Velocity counts everyone.
