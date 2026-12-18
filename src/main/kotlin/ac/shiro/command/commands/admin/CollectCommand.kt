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

import ac.shiro.command.ShiroCommand
import ac.shiro.command.shiroCommand
import ac.shiro.data.CollectManager
import ac.shiro.player.PlayerDataManager
import ac.shiro.sender.Sender
import ac.shiro.utils.Message
import ac.shiro.utils.Messages
import java.time.Duration
import java.time.Instant
import java.util.Locale
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.incendo.cloud.CommandManager
import org.incendo.cloud.bukkit.parser.PlayerParser
import org.incendo.cloud.context.CommandContext
import org.incendo.cloud.description.Description
import org.incendo.cloud.kotlin.extension.suggestionProvider
import org.incendo.cloud.parser.standard.StringParser
import org.incendo.cloud.suggestion.Suggestion
import org.incendo.cloud.suggestion.SuggestionProvider

class CollectCommand(
  private val messages: Messages,
  private val collectManager: CollectManager,
  private val playerDataManager: PlayerDataManager,
) : ShiroCommand {
  override fun register(manager: CommandManager<Sender>) {
    for (action in listOf("join", "leave")) {
      manager.shiroCommand {
        literal("collect", Description.empty(), "dc").literal(action).handler { ctx ->
          val player = ctx.sender().nativeSender as? Player ?: return@handler
          if (action == "leave") {
            collectManager.optOut(player)
            player.sendMessage("Shiro · Автосбор отключён для вас. Вернуть — /shiro dc join")
          } else if (collectManager.join(player)) {
            player.sendMessage("Shiro · Записываем бои с ником и UUID для обучения. Остановить /shiro dc leave")
          } else player.sendMessage("Shiro · Отказ снят. Автосбор пока недоступен.")
        }
      }
    }

    val typeSuggestions = listOf("LEGIT", "CHEAT").map { Suggestion.suggestion(it) }

    val typeProvider = SuggestionProvider.suggesting<Sender>(typeSuggestions)

    manager.shiroCommand {
      literal("collect", Description.empty(), "dc")
        .literal("start")
        .permission("shiro.collect.start")
        .required("target", PlayerParser.playerParser())
        .required("type", StringParser.stringParser()) { suggestionProvider = typeProvider }
        .optional("details", StringParser.greedyStringParser())
        .handler { start(it) }
    }

    manager.shiroCommand {
      literal("collect", Description.empty(), "dc")
        .literal("stop")
        .permission("shiro.collect.stop")
        .required("target", PlayerParser.playerParser())
        .handler { stop(it) }
    }

    manager.shiroCommand {
      literal("collect", Description.empty(), "dc")
        .literal("cancel")
        .permission("shiro.collect.cancel")
        .required("target", PlayerParser.playerParser())
        .handler { cancel(it) }
    }

    manager.shiroCommand {
      literal("collect", Description.empty(), "dc")
        .literal("status")
        .permission("shiro.collect.status")
        .optional("target", PlayerParser.playerParser())
        .handler { status(it) }
    }
  }

  private fun start(context: CommandContext<Sender>) {
    val sender: CommandSender = context.sender().nativeSender
    val target: Player = context["target"]
    val type = context.get<String>("type").uppercase(Locale.ROOT)
    val details: String = context.getOrDefault("details", "")

    val label = resolveLabel(type, details, sender) ?: return

    val shiroPlayer = playerDataManager.getPlayer(target)
    if (shiroPlayer == null) {
      messages.sendMessage(sender, Message.COLLECT_STATUS_NO_SESSION, "player", target.name)
      return
    }
    if (collectManager.startCollecting(shiroPlayer, label)) {
      messages.sendMessage(
        sender,
        Message.COLLECT_START_SUCCESS,
        "player",
        target.name,
        "status",
        label,
      )
    } else {
      collectManager.stopCollecting(shiroPlayer.uuid)
      collectManager.startCollecting(shiroPlayer, label)
      messages.sendMessage(sender, Message.COLLECT_START_RESTARTED, "player", target.name)
    }
  }

  private fun stop(context: CommandContext<Sender>) {
    val sender: CommandSender = context.sender().nativeSender
    val target: Player = context["target"]

    if (collectManager.stopCollecting(target.uniqueId)) {
      messages.sendMessage(sender, Message.COLLECT_STOP_SUCCESS, "player", target.name)
    } else {
      messages.sendMessage(sender, Message.COLLECT_STOP_FAIL, "player", target.name)
    }
  }

  private fun cancel(context: CommandContext<Sender>) {
    val sender: CommandSender = context.sender().nativeSender
    val target: Player = context["target"]

    if (collectManager.cancelCollecting(target.uniqueId)) {
      messages.sendMessage(sender, Message.COLLECT_CANCEL_SUCCESS, "player", target.name)
    } else {
      messages.sendMessage(sender, Message.COLLECT_STOP_FAIL, "player", target.name)
    }
  }

  private fun status(context: CommandContext<Sender>) {
    val sender: CommandSender = context.sender().nativeSender
    val target: Player? = context.getOrDefault("target", null)

    if (target != null) {
      val session = collectManager.getSession(target.uniqueId)
      if (session != null) {
        val seconds = Duration.between(session.startTime, Instant.now()).toSeconds()
        messages.sendMessage(
          sender,
          Message.COLLECT_STATUS_PLAYER,
          "player",
          target.name,
          "status",
          session.label,
          "time",
          seconds.toString(),
          "ticks",
          session.windowCount().toString(),
        )
      } else {
        messages.sendMessage(
          sender,
          Message.COLLECT_STATUS_NO_SESSION,
          "player",
          target.name,
        )
      }
      return
    }

    messages.sendMessage(sender, Message.COLLECT_STATUS_HEADER)
    if (collectManager.activeSessions.isEmpty()) {
      messages.sendMessage(sender, Message.COLLECT_STATUS_NONE)
      return
    }

    for (session in collectManager.activeSessions.values) {
      val seconds = Duration.between(session.startTime, Instant.now()).toSeconds()
      messages.sendMessage(
        sender,
        Message.COLLECT_STATUS_PLAYER,
        "player",
        session.playerName,
        "status",
        session.label,
        "time",
        seconds.toString(),
        "ticks",
        session.windowCount().toString(),
      )
    }
  }

  private fun resolveLabel(type: String, details: String, sender: CommandSender): String? {
    return when (type) {
      "LEGIT",
      "CHEAT" -> {
        if (details.isEmpty()) {
          messages.sendMessage(sender, Message.COLLECT_DETAILS_REQUIRED)
          null
        } else {
          "$type $details"
        }
      }
      else -> {
        messages.sendMessage(sender, Message.COLLECT_INVALID_TYPE)
        null
      }
    }
  }
}
