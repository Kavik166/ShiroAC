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
package ac.shiro.command.commands.info

import ac.shiro.command.CommandRegister
import ac.shiro.command.requirements.PlayerSenderRequirement
import ac.shiro.command.shiroCommand
import ac.shiro.monitor.core.MonitorTargetMode
import ac.shiro.sender.Sender
import org.bukkit.entity.Player
import org.incendo.cloud.CommandManager
import org.incendo.cloud.context.CommandContext
import org.incendo.cloud.kotlin.MutableCommandBuilder
import org.incendo.cloud.kotlin.extension.suggestionProvider
import org.incendo.cloud.parser.standard.StringParser
import org.incendo.cloud.suggestion.SuggestionProvider

internal const val MONITOR_SELF_PERMISSION = "shiro.monitor.self"
internal const val MONITOR_PARENT_PERMISSION = "shiro.monitor"

internal fun monitorCommand(
  manager: CommandManager<Sender>,
  path: List<String> = emptyList(),
  permission: String = MONITOR_SELF_PERMISSION,
  playerOnly: Boolean = true,
  configure: MutableCommandBuilder<Sender>.() -> Unit,
) {
  manager.shiroCommand {
    literal("monitor").permission(permission)
    if (playerOnly) {
      mutate { it.apply(CommandRegister.REQUIREMENT_FACTORY.create(PlayerSenderRequirement)) }
    }
    path.forEach { literal(it) }
    configure.invoke(this)
  }
}

internal fun probCommand(
  manager: CommandManager<Sender>,
  configure: MutableCommandBuilder<Sender>.() -> Unit,
) {
  manager.shiroCommand {
    literal("prob").permission(MONITOR_SELF_PERMISSION)
    configure.invoke(this)
  }
}

internal fun registerMonitorSetting(
  manager: CommandManager<Sender>,
  key: String,
  argument: String,
  suggestions: SuggestionProvider<Sender>,
  handler: (CommandContext<Sender>) -> Unit,
) {
  listOf(listOf("set", key), listOf(key)).forEach { path ->
    monitorCommand(manager, path = path) {
      required(argument, StringParser.stringParser()) { suggestionProvider = suggestions }
      handler(handler)
    }
  }
}

internal fun canWatchOthers(viewer: Player): Boolean =
  viewer.hasPermission("shiro.monitor.others") || viewer.hasPermission(MONITOR_PARENT_PERMISSION)

internal fun canWatchMany(viewer: Player): Boolean =
  viewer.hasPermission("shiro.monitor.multi") || viewer.hasPermission(MONITOR_PARENT_PERMISSION)

internal fun canWatchAuto(viewer: Player, mode: MonitorTargetMode): Boolean =
  canWatchOthers(viewer) &&
    canWatchMany(viewer) &&
    (viewer.hasPermission("shiro.monitor.${mode.key}") ||
      viewer.hasPermission(MONITOR_PARENT_PERMISSION))
