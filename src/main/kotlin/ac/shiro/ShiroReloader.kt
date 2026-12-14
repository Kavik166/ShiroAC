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
package ac.shiro

import ac.shiro.ai.label.VerdictResolver
import ac.shiro.alert.AlertManager
import ac.shiro.api.event.config.ConfigurationArea
import ac.shiro.api.impl.event.ConfigurationChangeEventImpl
import ac.shiro.api.impl.event.ShiroEvents
import ac.shiro.config.ConfigManager
import ac.shiro.config.LocaleManager
import ac.shiro.debug.DebugManager
import ac.shiro.mitigation.MitigationRuntime
import ac.shiro.monitor.MonitorServices
import ac.shiro.network.NetworkServices
import ac.shiro.scheduler.SchedulerService
import ac.shiro.server.AIServerProvider

@Suppress("LongParameterList")
class ShiroReloader(
  private val configManager: ConfigManager,
  private val localeManager: LocaleManager,
  private val debugManager: DebugManager,
  private val alertManager: AlertManager,
  private val aiServerProvider: AIServerProvider,
  private val mitigationRuntime: MitigationRuntime,
  private val monitor: MonitorServices,
  private val network: NetworkServices,
  private val scheduler: SchedulerService,
  private val events: ShiroEvents,
) {
  fun reload() {
    configManager.reloadConfig()
    VerdictResolver.forgetReports()
    localeManager.reload()
    debugManager.reload()
    alertManager.reload()
    aiServerProvider.reload()
    mitigationRuntime.reload()
    monitor.runtime.reload()
    monitor.view.reload()
    network.stopMirrors()
    scheduler.runAsync { network.restart() }
    events.publish(ConfigurationChangeEventImpl(ConfigurationArea.entries.toSet()))
  }

  fun reloadConnection() {
    configManager.reloadConfig()
    aiServerProvider.reload()
  }
}
