# Development

[← Back to the start](../../README.en.md)

For those who want to build it or change the code.

## Build

```powershell
.\gradlew.bat build
```

The jar is written to `build/libs/Essentials-<version>.jar`.

## Versions

The plugin is compiled for Java 21 against the Paper 1.21 API, so it runs on servers with Java 21 (1.21.x) and Java 25 (26.x). What only exists in newer versions is in separate classes (`essentials.compat`), chosen at startup according to the server:

| Feature | Newer versions | Older versions |
|---|---|---|
| /workbench and /anvil | game menus, 1.21.4+ (items are returned on close) | regular table and anvil |
| Game rules (instant respawn, day cycle) | GameRules (26.1+) | GameRule |
| Textured head on the spawner | item components (1.21.3+) | plain spawner, no texture |
| /iteminfo (model data) | component (1.21.5+) | number |
| Slots above the limit | PlayerServerFullCheckEvent (1.21.6+) | PlayerLoginEvent |

The build uses Paper 26.3 only to run the tests and `runServer`.

## How to add a command

1. Create the file in the three sets of `src/main/resources/idiomas`, with the same options on the same lines: `pt-BR/comandos/<name>.yml`,
   `en-US/commands/<name>.yml` and `antigo/comandos/<name>.yml` (a copy of the `pt-BR` one). If the English name is different, add it to `ENGLISH_FILES`, in the `Language` class.
2. Add the Portuguese path to the `Dictionary.FILES` list.
3. Create a class that extends `FeatureCommand` (use `GameModeCommand` as a model). The code always uses the Portuguese names.
4. Add the class to the `commands` list in `Essentials#onEnable`.
