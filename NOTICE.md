# Notice

**Shiro** is a modified version of **Shard** (https://github.com/KaelusAI/Shard),
Copyright (C) 2026 KaelusAI, DefineOutside and contributors, licensed under the
GNU General Public License v3.0 (see [LICENSE](LICENSE)). Shiro is distributed under the same license.

The original copyright and license notices at the top of the source files are kept as they are,
as the license requires.

## Changes made for Shiro (2026-10-22)

- Renamed the plugin, packages (`ac.shard` -> `ac.shiro`), commands (`/shard` -> `/shiro`),
  permissions (`shard.*` -> `shiro.*`) and texts from Shard to Shiro; version 1.0.0.
- Works with a self-hosted backend (`shiro-backend`) instead of the Shard cloud: new defaults for
  `ai.server`, a visible `ai.api-key`, optional `ai.allow-insecure-http`; the panel and website
  are "coming soon" (`connect.panel-url: "скоро"`).
- Collect recordings (`/shiro dc`) are uploaded to the backend for training (`ai.collect.upload`).
- Removed bStats metrics (they reported to the original Shard project) and the legacy `sloth`
  command aliases and permissions.
- The first punishment step in `punishments.yml` only alerts staff.
- Build fixes: Floodgate API 2.2.4-SNAPSHOT and the opencollab releases repository; LF line endings.

## Third-party code

- `src/main/java/ac/shiro/api/` is **ShardAPI 2.1.0** by KaelusAI
  (https://github.com/KaelusAI/ShardAPI), Apache License 2.0, included as source with the
  package renamed from `ac.shard.api` to `ac.shiro.api` and the class names changed from
  `Shard*` to `Shiro*`. Its original license headers are kept.
- The AI model used by the backend, **Shard 2 Nano**, is by KaelusAI, Apache License 2.0
  (https://huggingface.co/kaelusai/shard-2-nano).
