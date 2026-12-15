# Авторские права и лицензии

**Shiro** — изменённая версия [Shard](https://github.com/KaelusAI/Shard).
Copyright (C) 2026 KaelusAI, DefineOutside and contributors.
Оба проекта распространяются по [GNU General Public License v3.0](LICENSE).
В исходных файлах сохранены оригинальные уведомления об авторских правах и лицензиях.

## Изменения от 22 октября 2026 года

- В версии 1.0.0 плагин переименован в Shiro. Обновлены пакеты (`ac.shard` → `ac.shiro`), команды (`/shard` → `/shiro`), права (`shard.*` → `shiro.*`) и сообщения.
- Добавлена поддержка собственного сервера `shiro-backend`. Изменён адрес `ai.server`, добавлены настройки `ai.api-key` и `ai.allow-insecure-http`. Изначально панель была отключена.
- Записи `/shiro dc` можно отправлять для обучения через `ai.collect.upload`.
- Удалены метрики bStats, которые отправлялись в проект Shard, и старые команды и права `sloth`.
- Первая ступень наказаний в `punishments.yml` только оповещает персонал.
- Обновлены сборка с Floodgate API 2.2.4-SNAPSHOT, репозиторий OpenCollab и окончания строк LF.

## Изменения от 15 декабря 2026 года

- Встроенный PacketEvents 2.13.0 при загрузке пропускает подключения, для которых ещё нет объекта пользователя. Изменение применяется при сборке в `PacketEventsLateLoad.java`.
- Адреса панели и сервера обработки по умолчанию используют `shiro.mrizac.ru`.

## Сторонние компоненты

- В `src/main/java/ac/shiro/api/` включены исходники [ShardAPI 2.1.0](https://github.com/KaelusAI/ShardAPI) от KaelusAI по лицензии Apache 2.0. Пакет `ac.shard.api` переименован в `ac.shiro.api`, классы `Shard*` — в `Shiro*`. Исходные лицензионные заголовки сохранены.
- Сервер обработки использует модель [Shard 2 Nano](https://huggingface.co/kaelusai/shard-2-nano) от KaelusAI по лицензии Apache 2.0.
