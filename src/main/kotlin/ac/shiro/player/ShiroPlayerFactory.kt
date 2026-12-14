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
package ac.shiro.player

import ac.shiro.config.ConfigManager
import ac.shiro.detection.InferenceServices
import ac.shiro.scheduler.SchedulerService
import ac.shiro.utils.Messages
import com.github.retrooper.packetevents.protocol.player.User
import java.util.logging.Logger

@Suppress("LongParameterList")
class ShiroPlayerFactory(
  private val logger: Logger,
  private val configManager: ConfigManager,
  private val exemptManager: ExemptManager,
  private val scheduler: SchedulerService,
  private val messages: Messages,
  private val aiServices: InferenceServices,
) {
  fun create(user: User): ShiroPlayer =
    ShiroPlayer(
      user,
      logger,
      configManager,
      exemptManager,
      scheduler,
      messages,
      aiServices,
    )
}
