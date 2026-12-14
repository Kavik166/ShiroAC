/*
 * This file is part of Shard - https://github.com/KaelusAI/Shard
 * Copyright (C) 2026 KaelusAI
 *
 * Shard is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Shard is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package ac.shiro.detection

import ac.shiro.alert.AlertManager
import ac.shiro.api.impl.event.ShiroEvents
import ac.shiro.config.ConfigManager
import ac.shiro.debug.DebugManager
import ac.shiro.mitigation.MitigationScorer
import ac.shiro.mitigation.MitigationSkip
import ac.shiro.punishment.PunishmentManager
import ac.shiro.region.RegionProvider
import ac.shiro.scheduler.SchedulerService
import ac.shiro.server.AIServerProvider
import ac.shiro.utils.Messages
import java.util.logging.Logger

@Suppress("LongParameterList")
class InferenceServices(
  val logger: Logger,
  val configManager: ConfigManager,
  val regionProvider: RegionProvider,
  val alertManager: AlertManager,
  val debugManager: DebugManager,
  val scheduler: SchedulerService,
  val mitigationScorer: MitigationScorer,
  val serverProvider: AIServerProvider,
  val punishments: PunishmentManager,
  val messages: Messages,
  val events: ShiroEvents,
  val predictions: Predictions,
  val mitigationSkip: MitigationSkip,
)
