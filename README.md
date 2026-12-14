<div align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/assets/banner-dark.svg">
    <img alt="Shiro" src=".github/assets/banner-light.svg" width="380">
  </picture>

  <p>An AI-powered, free and open-source anti-cheat for Minecraft servers.</p>

  <p>
    <a href="README.md"><b>English</b></a>
    ·
    <a href="README.ru.md">Русский</a>
    ·
    Website (soon)
    ·
    Panel (soon)
    ·
    <a href="https://netrix.pw">Netrix</a>
  </p>

  <p>
    <a href="https://github.com/Kavik166/ShiroAC/actions/workflows/ci.yml">
      <img alt="CI" src="https://github.com/Kavik166/ShiroAC/actions/workflows/ci.yml/badge.svg">
    </a>
    <img alt="Minecraft 1.21.11" src="https://img.shields.io/badge/Minecraft-1.21.11-3C8527?logo=minecraft&logoColor=white">
    <img alt="Paper | Folia" src="https://img.shields.io/badge/Paper%20%7C%20Folia-supported-2F2F2F">
    <a href="LICENSE">
      <img alt="License GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue">
    </a>
  </p>
  <p>
    <img alt="Built with Claude" src="https://img.shields.io/badge/Built%20with-Claude-D97757?logo=claude&logoColor=white">
    <img alt="Built with Gemini" src="https://img.shields.io/badge/Built%20with-Gemini-8E75B2?logo=googlegemini&logoColor=white">
  </p>
</div>

Maintainer: [Kavik166](https://github.com/Kavik166)

[Download Shiro 1.0.0](https://github.com/Kavik166/ShiroAC/releases/download/v1.0.0/Shiro-1.0.0.jar) · Paper/Folia 1.21.11 · Java 21

## What Shiro is

Shiro is an open-source combat anti-cheat for Minecraft servers. A neural network looks at how the
player moves the mouse around every hit and detects killaura and aim assist.

## Important before you install

Shiro's AI check runs on **your own Shiro backend** - no third-party cloud, no limits, no subscription.
Point the plugin at the backend and give it an API key:

```yaml
ai:
  enabled: true
  server: "https://your-backend/v2/inference"   # or http://127.0.0.1:8000/v2/inference on the same machine
  api-key: "shiro_..."
```

The backend serves the **Nano** model (0.07% false positives per window at its 0.9 threshold) and can
run a second model of your own next to it in shadow mode.

If you have no backend yet, disable the AI check for now (`ai.enabled: false`).

## Requirements

- A Paper or Folia server, built for **1.21.11** (Java 21)
- JDK 21 or newer to build from source
- A running Shiro backend for the AI check

## Installation

1. Download the latest `Shiro-<version>.jar` from [Releases](https://github.com/Kavik166/ShiroAC/releases).
2. Put it into the server's `plugins/` folder.
3. Start the server once so Shiro can create its configuration files.
4. Set `ai.server` and `ai.api-key` in `plugins/Shiro/config.yml`.
5. If needed, configure storage: SQLite is the default, MySQL and MariaDB are supported.
6. If WorldGuard is installed, specific regions can be excluded from the AI check.
7. Run `/shiro reload`. The console shows `[AI] Model profile none -> ...: Nano, primary Nano`.

## Configuration files

- [`config.yml`](src/main/resources/config.yml): AI backend, database, Redis and network alerts, alerts, packets
- [`monitor.yml`](src/main/resources/monitor.yml): outputs, limits, themes and formatting for `/shiro monitor` and `/shiro view`
- [`punishments.yml`](src/main/resources/punishments.yml): punishment ladder
- [`mitigations.yml`](src/main/resources/mitigations.yml): weakening the hits of suspected players
- [`messages/messages_ru.yml`](src/main/resources/messages/messages_ru.yml), [`messages_en.yml`](src/main/resources/messages/messages_en.yml): messages

The comments in the configuration files are in Russian.

## Main commands

| Command | Purpose |
| --- | --- |
| `/shiro alerts` | Toggle violation alerts |
| `/shiro suspicious <list\|top\|flagged>` | Review suspicious or previously flagged online players |
| `/shiro profile <player>` | Open a player's live profile |
| `/shiro monitor <player>` | Watch AI data for one player in real time |
| `/shiro monitor add\|remove\|clear` | Watch several players at once |
| `/shiro monitor output <type>` | Draw the monitor on the action bar, boss bar, sidebar, chat or tab list |
| `/shiro view` | Toggle observation mode for nearby players |
| `/shiro logs [page]` | View recent violations |
| `/shiro history <player> [page]` | View a player's stored violation history |
| `/shiro stats` | View server-side anti-cheat stats |
| `/shiro dc <start\|stop\|cancel\|status>` | Record labelled datasets (`LEGIT` / `CHEAT`) for training your own model |
| `/shiro reload` | Reload the configuration |

For the full command list, use `/shiro help` in game. Permissions start with `shiro.`.

## Building from source

```bash
git clone https://github.com/Kavik166/ShiroAC.git
cd ShiroAC
./gradlew shadowJar
```

The plugin jar lands in `build/libs/Shiro-<version>.jar`.

## Built with AI

Shiro was built with the help of AI assistants:

- **Claude** (Anthropic) - the backend protocol, the self-hosted setup, the training pipeline and the rename
- **Gemini** (Google)
- **[ChatGPT (Codex)](https://github.com/codex)** (OpenAI) — prepared the GitHub repository and published Shiro 1.0.0.

## Credits and license

Shiro is a modified version of the open-source **Shard** anti-cheat and is distributed under the
**GNU GPL v3.0**, like the original. The API in `src/main/java/ac/shiro/api` and the Nano model are
Apache-2.0. Details and the list of changes: [NOTICE.md](NOTICE.md).
