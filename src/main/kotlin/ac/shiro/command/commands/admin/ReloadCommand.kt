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
package ac.shiro.command.commands.admin

import ac.shiro.ShiroReloader
import ac.shiro.command.ShiroCommand
import ac.shiro.command.shiroCommand
import ac.shiro.scheduler.SchedulerService
import ac.shiro.sender.Sender
import ac.shiro.utils.Message
import ac.shiro.utils.Messages
import org.incendo.cloud.CommandManager
import org.incendo.cloud.context.CommandContext

class ReloadCommand(
  private val messages: Messages,
  private val reloader: ShiroReloader,
  private val scheduler: SchedulerService,
) : ShiroCommand {
  override fun register(manager: CommandManager<Sender>) {
    manager.shiroCommand {
      literal("reload").permission("shiro.reload").handler { execute(it) }
    }
  }

  private fun execute(context: CommandContext<Sender>) {
    val sender = context.sender().nativeSender
    messages.sendMessage(sender, Message.RELOAD_START)
    scheduler.runSync {
      reloader.reload()
      messages.sendMessage(sender, Message.RELOAD_SUCCESS)
    }
  }
}
