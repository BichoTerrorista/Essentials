<div align="center">

# Essentials

**O essencial para o seu servidor Paper em um plugin só: leve, organizado e fácil de configurar.**

[![Build](https://github.com/BichoTerrorista/Essentials/actions/workflows/build.yml/badge.svg)](https://github.com/BichoTerrorista/Essentials/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/BichoTerrorista/Essentials?label=release&color=ffb300)](https://github.com/BichoTerrorista/Essentials/releases/latest)
![Paper](https://img.shields.io/badge/Paper-1.21%20%E2%86%92%2026.x-2f7de1)
![Java](https://img.shields.io/badge/Java-21%2B-e76f00)

**Português** · [English](README.en.md)

[**⬇️ Baixar**](https://github.com/BichoTerrorista/Essentials/releases/latest) · [Comandos](docs/pt-BR/comandos.md) · [Configuração](docs/pt-BR/configuracao.md) · [Reportar um problema](https://github.com/BichoTerrorista/Essentials/issues)

</div>

---

## ✨ Destaques

- 🧭 **Teleporte:** spawn, homes públicas e privadas, warps, TPA, lojas e `/back`.
- 🎒 **Kits:** criados e editados dentro do jogo, com espera e prévia.
- 🖼️ **Visual:** scoreboard por mundo, tab com grupos, MOTD, boas-vindas e anúncios automáticos.
- 🧩 **Crie o que quiser:** menus, comandos e placeholders próprios, sem programar.
- ⚙️ **Sistemas:** spawners com cabeça do mob, stack de mobs e itens, elevador e proteção de comandos.
- 🌐 **Rede Velocity:** `/lobby` e `/online` funcionam sem instalar nada no proxy.
- 🇧🇷 🇺🇸 **Dois idiomas:** pastas, opções, comentários e mensagens em português ou inglês.
- 🚀 **Feito para ser leve:** banco de dados e arquivos fora da thread principal.

## 📋 Requisitos

| | |
|---|---|
| **Servidor** | Paper 1.21 até 26.x |
| **Java** | 21 ou mais novo (25 no Paper 26.x) |
| **Banco de dados** | SQLite, já pronto para usar, ou MySQL/MariaDB |

Nenhum outro plugin é obrigatório. Se estiverem instalados, o Essentials aproveita:

| Plugin | Para quê |
|---|---|
| [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI) | placeholders nas mensagens, no scoreboard e no tab, e o `%essentials_nick%` |
| [LuckPerms](https://luckperms.net) | grupos do tab e o `/tag` |
| Vault | desconto de money ao morrer e grupos, com outros plugins |
| WorldGuard | regiões onde não se pode voar |

> [!NOTE]
> No Folia o plugin liga, mas o tab e o scoreboard não funcionam, e ele ainda foi pouco testado lá.

## 📦 Instalação

1. Baixe a jar em [Releases](https://github.com/BichoTerrorista/Essentials/releases/latest).
2. Coloque em `plugins/` e ligue o servidor.
3. Ajuste os arquivos em `plugins/Essentials/` e use `/essentials reload`.

Para usar em inglês, troque `idioma: "pt-BR"` por `idioma: "en-US"` no começo da `config.yml` e reinicie.

**Atualizando?** Só troque a jar e reinicie. As opções novas entram sozinhas nos seus arquivos, sem mudar o que você editou.

## ⌨️ Comandos

Todos podem ser renomeados, ganhar outros nomes ou ser desligados. Clique para abrir cada grupo:

<details>
<summary><b>🧭 Teleporte</b></summary>

| Comando | O que faz |
|---|---|
| `/spawn` | vai para o spawn (ou para o spawn VIP) |
| `/home` `/homes` `/sethome` `/delhome` | homes, com limite por permissão |
| `/publica` `/privar` | abre ou fecha uma home para os outros |
| `/warp` `/setwarp` `/delwarp` | warps, cada uma com a própria permissão |
| `/tpa` `/tpaccept` `/tpdeny` `/tptoggle` | pedidos de teleporte |
| `/loja` `/vip` | loja e loja VIP |
| `/back` | volta ao último local ou ao local da morte |
| `/tp` `/tphere` | teleporte da equipe |
| `/lobby` | vai para um lobby da rede Velocity |
| `/setspawn` `/setspawnvip` `/setloja` `/setlojavip` | define os locais |

</details>

<details>
<summary><b>🎒 Kits e itens</b></summary>

| Comando | O que faz |
|---|---|
| `/kit` `/verkit` | pega ou só olha um kit |
| `/createkit` `/editarkit` `/delkit` | cria, edita e apaga kits sem sair do jogo |
| `/editaritem` | nome, descrição, brilho, flags e quantia do item na mão |
| `/enchant` `/iteminfo` `/skull` | encanta, mostra os dados do item e dá cabeças |
| `/compactar` `/derreter` `/stack` | compacta em blocos, derrete e junta poções |
| `/workbench` `/bigorna` `/echest` `/trash` | bancada, bigorna, enderchest e lixeira em qualquer lugar |
| `/hat` `/giveall` `/mobspawner` | item na cabeça, item para todos e spawners |

</details>

<details>
<summary><b>✨ Jogador</b></summary>

| Comando | O que faz |
|---|---|
| `/nick` | muda a cor do nome, com hexadecimal e degradê |
| `/fly` `/god` `/heal` `/feed` | voo, invencibilidade, vida e fome |
| `/luz` `/potion` | visão noturna e efeitos de poção |
| `/online` `/ping` | jogadores de cada servidor da rede e latência |

</details>

<details>
<summary><b>🛡️ Equipe</b></summary>

| Comando | O que faz |
|---|---|
| `/gm` | modo de jogo |
| `/vanish` | fica invisível para os jogadores |
| `/invsee` | vê e edita o inventário de outro jogador |
| `/sudo` | faz um jogador falar ou usar um comando |
| `/tag` | muda o grupo de um jogador no LuckPerms |
| `/clearchat` `/whitelist` `/worldborderset` | limpa o chat, controla a whitelist e a borda do mundo |
| `/essentials reload` | recarrega as configurações |

</details>

📖 [Lista completa, com as permissões](docs/pt-BR/comandos.md)

## 🗂️ Configuração

Cada coisa no seu lugar, com um comentário em cima de cada opção:

```
plugins/Essentials/
├── config.yml        # configurações gerais
├── comandos/         # nome, permissões e mensagens de cada comando
├── sistemas/         # anúncios, scoreboard, spawners, stack e tab
├── personalizados/   # seus menus, comandos e placeholders
├── kits/             # um arquivo por kit
├── warps/            # um arquivo por warp
└── dados/            # o que o plugin salva sozinho
```

As mensagens aceitam cores (`&a`), hexadecimal (`&#FFA600`) e degradê. Mensagem `""` não é enviada, e permissão `""` libera para todos.

## 📚 Documentação

| Guia | O que tem |
|---|---|
| [Comandos e permissões](docs/pt-BR/comandos.md) | tabela completa, `/nick` e whitelist |
| [Configuração](docs/pt-BR/configuracao.md) | idioma, `config.yml`, banco de dados e proteção de comandos |
| [Kits, homes e warps](docs/pt-BR/kits-homes-warps.md) | como criar e editar cada um |
| [Personalizados](docs/pt-BR/personalizados.md) | menus, comandos e placeholders próprios |
| [Sistemas](docs/pt-BR/sistemas.md) | tab, scoreboard, anúncios, spawners, stack e elevador |
| [Rede Velocity](docs/pt-BR/velocity.md) | `/lobby` e `/online` |
| [Desenvolvimento](docs/pt-BR/desenvolvimento.md) | compilar e adicionar comandos |

## 🔨 Compilar

Precisa do JDK 25.

```bash
./gradlew build        # Windows: .\gradlew.bat build
```

A jar fica em `build/libs/`.

## 🐛 Encontrou um problema?

Abra uma [issue](https://github.com/BichoTerrorista/Essentials/issues) com a versão do servidor, a do plugin e o erro do console. Não envie senhas nem a parte do banco de dados da `config.yml`.

---

<div align="center">

Feito por **drakogamercraft**

</div>
