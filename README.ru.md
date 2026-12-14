<div align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/assets/banner-dark.svg">
    <img alt="Shiro" src=".github/assets/banner-light.svg" width="380">
  </picture>

  <p>Бесплатный античит с открытым кодом и нейросетью для серверов Minecraft.</p>

  <p>
    <a href="README.md">English</a>
    ·
    <a href="README.ru.md"><b>Русский</b></a>
    ·
    Сайт (скоро)
    ·
    Панель (скоро)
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
      <img alt="Лицензия GPL-3.0" src="https://img.shields.io/badge/license-GPL--3.0-blue">
    </a>
  </p>
  <p>
    <img alt="Built with Claude" src="https://img.shields.io/badge/Built%20with-Claude-D97757?logo=claude&logoColor=white">
    <img alt="Built with Gemini" src="https://img.shields.io/badge/Built%20with-Gemini-8E75B2?logo=googlegemini&logoColor=white">
  </p>
</div>

Сопровождение ShiroAC — [Kavik166](https://github.com/Kavik166)

[Скачать Shiro 1.0.0](https://github.com/Kavik166/ShiroAC/releases/download/v1.0.0/Shiro-1.0.0.jar) · Paper/Folia 1.21.11 · Java 21

## Что такое Shiro

Shiro — боевой античит с открытым кодом для серверов Minecraft. Нейросеть смотрит, как игрок ведёт
мышь вокруг каждого удара, и находит KillAura и аимботы.

## Важно перед установкой

AI-проверка Shiro работает на **вашем собственном бекенде Shiro** — без чужого облака, лимитов и подписок.
Укажите плагину адрес бекенда и ключ API:

```yaml
ai:
  enabled: true
  server: "https://ваш-бекенд/v2/inference"   # или http://127.0.0.1:8000/v2/inference на той же машине
  api-key: "shiro_..."
```

Бекенд использует модель **Nano** (0,07% ложных срабатываний на окно при пороге 0,9) и может параллельно
крутить вашу собственную модель в теневом режиме.

Если бекенда пока нет, выключите AI-проверку (`ai.enabled: false`).

## Требования

- Сервер Paper или Folia **1.21.11** (Java 21)
- JDK 21 или новее для сборки из исходников
- Запущенный бекенд Shiro для AI-проверки

## Установка

1. Скачайте последний `Shiro-<версия>.jar` из [Releases](https://github.com/Kavik166/ShiroAC/releases).
2. Положите его в папку `plugins/` сервера.
3. Запустите сервер один раз, чтобы Shiro создал свои конфиги.
4. Укажите `ai.server` и `ai.api-key` в `plugins/Shiro/config.yml`.
5. При необходимости настройте хранилище: по умолчанию SQLite, поддерживаются MySQL и MariaDB.
6. Если стоит WorldGuard, отдельные регионы можно исключить из AI-проверки.
7. Выполните `/shiro reload`. В консоли появится `[AI] Model profile none -> ...: Nano, primary Nano`.

## Конфигурационные файлы

- [`config.yml`](src/main/resources/config.yml): бекенд AI, база данных, Redis и сетевые оповещения, пакеты
- [`monitor.yml`](src/main/resources/monitor.yml): выводы, лимиты, темы и форматирование `/shiro monitor` и `/shiro view`
- [`punishments.yml`](src/main/resources/punishments.yml): лестница наказаний
- [`mitigations.yml`](src/main/resources/mitigations.yml): ослабление ударов подозреваемых игроков
- [`messages/messages_ru.yml`](src/main/resources/messages/messages_ru.yml), [`messages_en.yml`](src/main/resources/messages/messages_en.yml): сообщения

Все подсказки в конфигах на русском.

## Основные команды

| Команда | Что делает |
| --- | --- |
| `/shiro alerts` | Включить/выключить оповещения о нарушениях |
| `/shiro suspicious <list\|top\|flagged>` | Подозрительные и уже флаганутые игроки онлайн |
| `/shiro profile <игрок>` | Профиль игрока вживую |
| `/shiro monitor <игрок>` | Данные AI по игроку в реальном времени |
| `/shiro monitor add\|remove\|clear` | Следить за несколькими игроками сразу |
| `/shiro monitor output <вид>` | Где рисовать монитор: action bar, боссбар, боковая панель, чат, таб |
| `/shiro view` | Режим наблюдения за игроками рядом |
| `/shiro logs [страница]` | Последние нарушения |
| `/shiro history <игрок> [страница]` | История нарушений игрока |
| `/shiro stats` | Статистика античита на сервере |
| `/shiro dc <start\|stop\|cancel\|status>` | Запись датасетов (`LEGIT` / `CHEAT`) для обучения своей модели |
| `/shiro reload` | Перечитать конфиги |

Полный список — `/shiro help` в игре. Права начинаются с `shiro.`.

## Сборка из исходников

```bash
git clone https://github.com/Kavik166/ShiroAC.git
cd ShiroAC
./gradlew shadowJar
```

Готовый jar: `build/libs/Shiro-<версия>.jar`.

## Сделано с помощью ИИ

Shiro создан с помощью ИИ-ассистентов:

- **Claude** (Anthropic) — протокол бекенда, самостоятельный хостинг, обучение моделей и переименование
- **Gemini** (Google)
- **[ChatGPT (Codex)](https://github.com/codex)** (OpenAI) — подготовил репозиторий GitHub и опубликовал Shiro 1.0.0.

## Авторы и лицензия

Shiro — изменённая версия античита с открытым кодом **Shard** и распространяется, как и оригинал, под
**GNU GPL v3.0**. API в `src/main/java/ac/shiro/api` и модель Nano — Apache-2.0. Подробности и список
изменений — в [NOTICE.md](NOTICE.md).
