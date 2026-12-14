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

import ac.shiro.api.impl.ShiroImpl
import ac.shiro.api.impl.event.ShiroEvents
import ac.shiro.command.CommandManager
import ac.shiro.data.CollectManager
import ac.shiro.data.CollectSession
import ac.shiro.database.DatabaseManager
import ac.shiro.http.ShiroHttp
import ac.shiro.mitigation.MitigationRuntime
import ac.shiro.monitor.MonitorServices
import ac.shiro.network.NetworkServices
import ac.shiro.packet.PacketListener
import ac.shiro.packet.PacketSendListener
import ac.shiro.player.ExemptManager
import ac.shiro.player.PlayerDataManager
import ac.shiro.player.PlayerThreadRefreshListener
import ac.shiro.scheduler.SchedulerService
import ac.shiro.server.AIServerProvider
import ac.shiro.telemetry.TelemetryService
import com.github.retrooper.packetevents.PacketEvents
import com.github.retrooper.packetevents.netty.channel.ChannelHelper
import java.util.logging.Level
import java.util.logging.Logger
import net.kyori.adventure.platform.bukkit.BukkitAudiences
import org.bukkit.plugin.ServicePriority

class ShiroCore
@Suppress("LongParameterList")
constructor(
  private val plugin: Shiro,
  private val playerDataManager: PlayerDataManager,
  private val aiServerProvider: AIServerProvider,
  private val commandManager: CommandManager,
  private val databaseManager: DatabaseManager,
  private val network: NetworkServices,
  private val packetEvents: PacketEventsLoader,
  private val packetListener: PacketListener,
  private val sendListener: PacketSendListener,
  private val monitor: MonitorServices,
  private val mitigationRuntime: MitigationRuntime,
  private val shiroApi: ShiroImpl,
  private val events: ShiroEvents,
  private val exemptions: ExemptManager,
  private val adventure: BukkitAudiences,
  private val scheduler: SchedulerService,
  private val telemetryService: TelemetryService,
  private val collectManager: CollectManager,
  private val http: ShiroHttp,
  private val logger: Logger,
  private val refreshListener: PlayerThreadRefreshListener,
) {
  fun enable() {
    databaseManager.start()
    aiServerProvider.start()
    plugin.server.servicesManager.register(
      ac.shiro.api.Shiro::class.java,
      shiroApi,
      plugin,
      ServicePriority.Normal,
    )
    plugin.server.pluginManager.registerEvents(events, plugin)
    plugin.server.pluginManager.registerEvents(exemptions, plugin)
    scheduler.runTimerAsync({ exemptions.sweep() }, SWEEP_MILLIS, SWEEP_MILLIS)
    CollectSession.sweepStaging(plugin.dataFolder)
    collectManager.uploadPending()
    commandManager.registerCommands()
    initializePacketRuntime()
    plugin.server.pluginManager.registerEvents(refreshListener, plugin)
    mitigationRuntime.enable()
    monitor.runtime.enable()
    scheduler.runAsync { network.start() }
    telemetryService.start()
    commandManager.startCommands()
  }

  fun disable() {
    runCatching { PacketEvents.getAPI().eventManager.unregisterListener(packetListener) }
    runCatching { PacketEvents.getAPI().eventManager.unregisterListener(sendListener) }
    runCatching { PacketEvents.getAPI().eventManager.unregisterListener(monitor.slotObserver) }
    runCatching { monitor.runtime.disable() }
    // Saves must finish before the scheduler stops running queued work.
    runCatching { collectManager.saveAll() }
    runCatching { playerDataManager.saveAllBuffersSync() }
    runCatching { scheduler.cancelTasks() }
    runCatching { telemetryService.stop() }
    runCatching { events.shutdown() }
    runCatching { shiroApi.close() }
    runCatching {
      plugin.server.servicesManager.unregister(ac.shiro.api.Shiro::class.java, shiroApi)
    }
    runCatching { mitigationRuntime.disable() }
    runCatching { aiServerProvider.stop() }
    runCatching { network.shutdown() }
    runCatching { adventure.close() }
    runCatching { databaseManager.stop() }
    runCatching { telemetryService.sendFarewell() }
    runCatching { http.close() }
  }

  private fun initializePacketRuntime() {
    PacketEvents.getAPI().eventManager.registerListener(packetListener)
    PacketEvents.getAPI().eventManager.registerListener(sendListener)
    PacketEvents.getAPI().eventManager.registerListener(monitor.slotObserver)
    monitor.view.start()
    packetEvents.init()
    trackAlreadyOnlinePlayers()
    scheduler.runTimer({ pollAllPlayers() }, 1L, 1L)
  }

  private fun trackAlreadyOnlinePlayers() {
    for (player in plugin.server.onlinePlayers) {
      val user = runCatching { PacketEvents.getAPI().playerManager.getUser(player) }.getOrNull()
      if (user == null) {
        logger.warning("No PacketEvents user for ${player.name}; leaving them untracked")
        continue
      }
      playerDataManager.handleUserLogin(user, player)
    }
  }

  @Suppress("TooGenericExceptionCaught")
  private fun pollAllPlayers() {
    for (shiroPlayer in playerDataManager.getSessions()) {
      try {
        if (!ChannelHelper.isOpen(shiroPlayer.user.channel)) {
          playerDataManager.handleUserDisconnect(shiroPlayer.user)
        } else if (shiroPlayer.isAttached) {
          shiroPlayer.pollData()
        }
      } catch (e: Exception) {
        logger.log(Level.WARNING, "Polling ${shiroPlayer.name} failed", e)
      }
    }
  }

  private companion object {
    const val SWEEP_MILLIS = 1_000L
  }
}
