/*
 * This file is part of Shard - https://github.com/KaelusAI/Shard
 * Copyright (C) 2026 KaelusAI
 *
 * This file contains code derived from GrimAC.
 * The original authors of GrimAC are credited below.
 *
 * Copyright (c) 2021-2026 GrimAC, DefineOutside and contributors.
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
package ac.shiro.command

import ac.shiro.Shiro
import ac.shiro.sender.Sender
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.incendo.cloud.SenderMapper
import org.incendo.cloud.bukkit.CloudBukkitCapabilities
import org.incendo.cloud.execution.ExecutionCoordinator
import org.incendo.cloud.paper.LegacyPaperCommandManager

class CommandManager(
  private val plugin: Shiro,
  private val commandRegister: CommandRegister,
  private val senderMapper: SenderMapper<CommandSender, Sender>,
) {
  private var cloudManager: LegacyPaperCommandManager<Sender>? = null

  fun registerCommands() {
    if (cloudManager != null) {
      return
    }

    val manager = setupCloud(plugin) ?: return

    commandRegister.registerCommands(manager)
    cloudManager = manager
    if (lateLoad) {
      // Players online during `plugman load` would not see the new commands until they relog.
      plugin.server.onlinePlayers.forEach { runCatching { it.updateCommands() } }
    }
  }

  fun startCommands() {
    commandRegister.startCommands()
  }

  /**
   * True when the plugin is enabled on a running server (PlugMan and similar). Paper hands out
   * Brigadier commands only through its COMMANDS lifecycle event, which fires at startup and never
   * again, so a late load must use the plain Bukkit command map instead.
   */
  private val lateLoad: Boolean by lazy {
    runCatching { Bukkit.getCurrentTick() > 0 }.getOrDefault(false)
  }

  private fun setupCloud(plugin: Shiro): LegacyPaperCommandManager<Sender>? {
    val manager =
      try {
        LegacyPaperCommandManager(plugin, ExecutionCoordinator.simpleCoordinator(), senderMapper)
      } catch (e: Exception) {
        plugin.logger.severe("Failed to initialize Cloud Command Manager: ${e.message}")
        e.printStackTrace()
        return null
      }

    if (!lateLoad && manager.hasCapability(CloudBukkitCapabilities.NATIVE_BRIGADIER)) {
      manager.registerBrigadier()
    } else if (manager.hasCapability(CloudBukkitCapabilities.ASYNCHRONOUS_COMPLETION)) {
      manager.registerAsynchronousCompletions()
    }

    return manager
  }
}
