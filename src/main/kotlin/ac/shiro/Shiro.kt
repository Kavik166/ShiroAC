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

import ac.shiro.config.ConfigManager
import ac.shiro.di.shiroModules
import ac.shiro.integration.ShiroFlags
import ac.shiro.packet.ProtocolLibAttacks
import ac.shiro.training.TrainingDummies
import java.sql.DriverManager
import java.util.logging.Level
import org.bukkit.plugin.java.JavaPlugin
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin

class Shiro : JavaPlugin() {
  private var protocolBridge: AutoCloseable? = null
  private var dummies: TrainingDummies? = null
  private var core: ShiroCore? = null
  private val packetEventsLoader = PacketEventsLoader(this)
  private var packetEventsLoadFailure: Throwable? = null
  private var runtimeStopped = false

  override fun onLoad() {
    packetEventsLoadFailure = runCatching { packetEventsLoader.load() }.exceptionOrNull()
    if (server.pluginManager.getPlugin("WorldGuard") != null) {
      runCatching { ShiroFlags.register(logger) }
        .onFailure { logger.log(Level.WARNING, "Failed to register WorldGuard flags", it) }
    }
  }

  override fun onEnable() {
    runtimeStopped = false
    packetEventsLoadFailure?.let { failure ->
      handleEnableFailure(failure)
      return
    }

    runCatching(::enableRuntime).onFailure(::handleEnableFailure)
  }

  override fun onDisable() {
    shutdownRuntime()
  }

  private fun enableRuntime() {
    val koinApp = startKoin { modules(shiroModules(this@Shiro, packetEventsLoader)) }
    core = koinApp.koin.get()
    core?.enable()
    dummies = koinApp.koin.get<TrainingDummies>().also { server.pluginManager.registerEvents(it, this) }
    val protocol = server.pluginManager.getPlugin("ProtocolLib")
    if (protocol?.isEnabled != true) return
    val settings = koinApp.koin.get<ConfigManager>().config
    if (settings.getBoolean("protocol-lib.enabled", true)) {
      runCatching {
          ProtocolLibAttacks.install(this, protocol, koinApp.koin.get(), koinApp.koin.get())
        }
        .onSuccess {
          protocolBridge = it
          logger.info("Shiro: ProtocolLib handles USE_ENTITY attacks")
        }
        .onFailure { logger.log(Level.WARNING, "Using PacketEvents instead of ProtocolLib", it) }
    }
  }

  private fun handleEnableFailure(failure: Throwable) {
    logger.log(Level.SEVERE, "Shiro failed to start and will disable itself safely.", failure)
    shutdownRuntime()
    server.pluginManager.disablePlugin(this)
  }

  private fun shutdownRuntime() {
    if (runtimeStopped) {
      return
    }
    runtimeStopped = true

    runCatching { protocolBridge?.close() }
    protocolBridge = null
    runCatching { dummies?.close() }
    dummies = null
    runCatching { core?.disable() }
    core = null
    runCatching { stopKoin() }
    packetEventsLoader.shutdown()
    deregisterOwnDrivers()
  }

  /**
   * JDBC drivers loaded from this jar stay in DriverManager and pin the old plugin copy after
   * `plugman unload`/`reload`, so they are removed here.
   */
  private fun deregisterOwnDrivers() {
    val own = javaClass.classLoader
    runCatching {
      for (driver in DriverManager.getDrivers().toList()) {
        if (driver.javaClass.classLoader === own) {
          runCatching { DriverManager.deregisterDriver(driver) }
        }
      }
    }
  }
}
