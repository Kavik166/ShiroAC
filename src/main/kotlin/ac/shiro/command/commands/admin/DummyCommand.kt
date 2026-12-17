package ac.shiro.command.commands.admin

import ac.shiro.command.ShiroCommand
import ac.shiro.command.shiroCommand
import ac.shiro.sender.Sender
import ac.shiro.training.TrainingDummies
import ac.shiro.utils.Message
import ac.shiro.utils.Messages
import org.bukkit.entity.Player
import org.incendo.cloud.CommandManager
import org.incendo.cloud.description.Description

class DummyCommand(private val dummies: TrainingDummies, private val messages: Messages) : ShiroCommand {
  override fun register(manager: CommandManager<Sender>) {
    manager.shiroCommand {
      literal("dummy").permission("shiro.dummy").handler { execute(it.sender(), false) }
    }
    manager.shiroCommand {
      literal("dummy").literal("spawn").permission("shiro.dummy").handler { execute(it.sender(), false) }
    }
    manager.shiroCommand {
      literal("dummy").literal("remove", Description.empty(), "stop")
        .permission("shiro.dummy").handler { execute(it.sender(), true) }
    }
  }

  private fun execute(sender: Sender, remove: Boolean) {
    val player = sender.nativeSender
    if (player !is Player) {
      messages.sendMessage(player, Message.RUN_AS_PLAYER)
      return
    }
    if (!remove) {
      messages.sendMessage(player, dummies.spawn(player))
      return
    }
    val hits = dummies.remove(player.uniqueId)
    if (hits == null) messages.sendMessage(player, Message.DUMMY_MISSING)
    else messages.sendMessage(player, Message.DUMMY_REMOVED, "hits", hits.toString())
  }
}
