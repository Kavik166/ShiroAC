<div align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset=".github/assets/banner-dark.svg">
    <img alt="Shiro" src=".github/assets/banner-light.svg" width="380">
  </picture>

  <p>Бесплатный античит с открытым кодом и нейросетью для серверов Minecraft.</p>

  <p>
    <a href="https://shiro.mrizac.ru">Сайт и панель Shiro</a>
    ·
    <a href="https://github.com/Kavik166/ShiroAC/releases">Скачать плагин</a>
    ·
    <a href="https://netrix.pw">Netrix</a>
  </p>

  <p>
    <a href="https://github.com/Kavik166/ShiroAC/actions/workflows/ci.yml">
      <img alt="Проверки сборки" src="https://github.com/Kavik166/ShiroAC/actions/workflows/ci.yml/badge.svg">
    </a>
    <img alt="Minecraft 1.21.11" src="https://img.shields.io/badge/Minecraft-1.21.11-3C8527?logo=minecraft&logoColor=white">
    <img alt="Paper | Folia" src="https://img.shields.io/badge/Paper%20%7C%20Folia-1.21.11-2F2F2F">
    <a href="LICENSE">
      <img alt="Лицензия GPL-3.0" src="https://img.shields.io/badge/GNU-GPL--3.0-blue">
    </a>
  </p>
</div>

**Команда ShiroAC** · [Kavik166](https://github.com/Kavik166) — сопровождение проекта · [Scaflinn12](https://github.com/Scaflinn12) — участник команды

## Что такое Shiro

Shiro — античит с открытым кодом для Minecraft. Нейросеть анализирует движения прицела до и после удара, чтобы обнаруживать KillAura и автоматическое наведение.

## Установка

Для сборки и запуска нужны Java 21 и сервер Paper или Folia 1.21.11.

1. Скачайте [последнюю версию Shiro](https://github.com/Kavik166/ShiroAC/releases) или соберите JAR из исходников.
2. Поместите JAR в папку `plugins/` и запустите сервер. Плагин создаст папку `plugins/Shiro/`.
3. Откройте [панель Shiro](https://shiro.mrizac.ru), создайте сервер и нажмите «Сгенерировать код».
4. Выполните в игре `/shiro connect КОД`, подставив полученный код. Плагин сохранит адрес и ключ автоматически.

## Подключение к серверу Shiro

В новых конфигурациях этой версии уже указан сервер Shiro. Если вы обновляете плагин, проверьте адрес в `plugins/Shiro/config.yml`. При ручной настройке замените `API-KEY` своим ключом и выполните `/shiro reload`.

```yaml
ai:
  enabled: true
  server: "https://shiro.mrizac.ru/v2/inference"
  api-key: "API-KEY"

connect:
  panel-url: "https://shiro.mrizac.ru"
```

Настройки, сохранённые через `/shiro connect`, имеют приоритет над адресом и ключом в YAML. Не публикуйте ключ или код подключения. Если используете собственный сервер обработки, укажите его полный адрес с путём `/v2/inference`.

## Поддержка ProtocolLib

Начиная с 1.0.2, Shiro автоматически использует установленный ProtocolLib для обработки ударов в пакетах `USE_ENTITY`. Отдельные пакеты `ATTACK`, движение и состояние мира по-прежнему обрабатывает PacketEvents. Он уже входит в обычный JAR Shiro.

Установите совместимую с сервером версию ProtocolLib и перезапустите сервер. При подключении в консоли появится `Shiro: ProtocolLib handles USE_ENTITY attacks`. Если ProtocolLib отсутствует, Shiro продолжит работать через PacketEvents.

Чтобы отключить интеграцию, измените параметр в `plugins/Shiro/config.yml` и перезапустите Shiro.

```yaml
protocol-lib:
  enabled: false
```

## Загрузка через PlugMan

В сборке 1.0.1 со встроенным PacketEvents исправлено падение при `/plugman load Shiro`, когда для подключённого игрока ещё нет данных PacketEvents. Если игрок остался без проверки, попросите его перезайти. Для первой регистрации флага WorldGuard `shiro-checks` может понадобиться полный перезапуск сервера.

## Конфигурационные файлы

- [`config.yml`](src/main/resources/config.yml): подключение к нейросети, база данных, Redis и сетевые оповещения, пакеты
- [`monitor.yml`](src/main/resources/monitor.yml): выводы, лимиты, темы и форматирование `/shiro monitor` и `/shiro view`
- [`punishments.yml`](src/main/resources/punishments.yml): лестница наказаний
- [`mitigations.yml`](src/main/resources/mitigations.yml): ослабление ударов подозреваемых игроков
- [`messages/messages_ru.yml`](src/main/resources/messages/messages_ru.yml), [`messages_en.yml`](src/main/resources/messages/messages_en.yml): сообщения

Все подсказки в конфигах на русском.

## Основные команды

| Команда | Что делает |
| --- | --- |
| `/shiro connect <код>` | Связать сервер с панелью Shiro |
| `/shiro alerts` | Включить/выключить оповещения о нарушениях |
| `/shiro suspicious <list\|top\|flagged>` | Список подозрительных игроков и игроков с нарушениями |
| `/shiro profile <игрок>` | Профиль игрока вживую |
| `/shiro monitor <игрок>` | Данные AI по игроку в реальном времени |
| `/shiro monitor add\|remove\|clear` | Следить за несколькими игроками сразу |
| `/shiro monitor output <вид>` | Выбор места для вывода показателей |
| `/shiro view` | Режим наблюдения за игроками рядом |
| `/shiro logs [страница]` | Последние нарушения |
| `/shiro history <игрок> [страница]` | История нарушений игрока |
| `/shiro stats` | Статистика античита на сервере |
| `/shiro dummy` | Вызвать личного манекена для тренировки ударов |
| `/shiro dummy remove` | Убрать манекена и посмотреть число попаданий |
| `/shiro dc <start\|stop\|cancel\|status>` | Запись датасетов (`LEGIT` / `CHEAT`) для обучения своей модели |
| `/shiro reload` | Перечитать конфиги |

Полный список — `/shiro help` в игре. Права начинаются с `shiro.`.

### Тренировка с манекеном

На Paper или Folia 1.21.11 встаньте на ровную площадку и введите `/shiro dummy`. Право `shiro.dummy` по умолчанию есть у операторов. Манекен двигается вокруг вас, прыгает и отлетает от ударов. Счётчик над головой учитывает только ваши прямые удары с интервалом от 5 тиков.

Манекен исчезнет через 10 минут, при удалении дальше чем на 16 блоков, выходе, смерти или смене мира. Для досрочного завершения используйте `/shiro dummy remove`.

Для отдельной записи тренировки без читов введите `/shiro dc start Ник LEGIT dummy`, подставив свой ник. После последнего удара подождите несколько секунд и сохраните запись через `/shiro dc stop Ник`. Удары по манекену помечаются отдельно от PvP и не запускают боевую проверку.

## Сборка из исходников

```bash
git clone https://github.com/Kavik166/ShiroAC.git
cd ShiroAC
./gradlew shadowJar
```

Готовый JAR находится в `build/libs/Shiro-<версия>.jar`.

## Авторы и лицензия

Shiro — изменённая версия античита с открытым кодом **Shard** и распространяется, как и оригинал, под
**GNU GPL v3.0**. API в `src/main/java/ac/shiro/api` и модель Nano — Apache-2.0. Подробности и список
изменений — в [NOTICE.md](NOTICE.md).
