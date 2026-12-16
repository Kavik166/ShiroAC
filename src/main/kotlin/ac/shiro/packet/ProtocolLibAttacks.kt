package ac.shiro.packet

import ac.shiro.player.PlayerDataManager
import com.comphenix.protocol.PacketType
import com.comphenix.protocol.ProtocolLibrary
import com.comphenix.protocol.events.ListenerPriority
import com.comphenix.protocol.events.PacketAdapter
import com.comphenix.protocol.events.PacketEvent
import com.comphenix.protocol.wrappers.EnumWrappers.EntityUseAction
import java.util.concurrent.atomic.AtomicBoolean
import java.util.logging.Level
import org.bukkit.plugin.Plugin

/** Loaded only when ProtocolLib is enabled. The separate ATTACK packet stays on PacketEvents. */
object ProtocolLibAttacks {
  fun install(
    plugin: Plugin,
    protocol: Plugin,
    players: PlayerDataManager,
    actions: ClientActions,
  ): AutoCloseable {
    val manager = checkNotNull(ProtocolLibrary.getProtocolManager())
    val type = PacketType.Play.Client.USE_ENTITY
    check(type.isSupported && !manager.isClosed)
    val enabled = AtomicBoolean(false)
    val active = { enabled.get() && protocol.isEnabled && !manager.isClosed }
    val modern = plugin.server.bukkitVersion.substringBefore('-').split('.')[1].toInt() >= 17
    val listener =
      object : PacketAdapter(plugin, ListenerPriority.MONITOR, type) {
        override fun onPacketReceiving(event: PacketEvent) {
          if (!active() || event.isCancelled || event.isPlayerTemporary) return
          val target =
            runCatching {
                val packet = event.packet
                val action =
                  if (modern) packet.enumEntityUseActions.read(0).action
                  else packet.entityUseActions.read(0)
                if (action != EntityUseAction.ATTACK) return
                packet.integers.read(0)
              }
              .getOrElse {
                if (enabled.getAndSet(false)) {
                  plugin.logger.log(
                    Level.WARNING,
                    "Cannot decode USE_ENTITY, reverting to PacketEvents",
                    it,
                  )
                }
                return
              }
          val player = players.getPlayer(event.player) ?: return
          actions.attack(target, player)
        }
      }
    manager.addPacketListener(listener)
    actions.protocolActive = active
    enabled.set(true)
    return AutoCloseable {
      enabled.set(false)
      actions.protocolActive = null
      if (!manager.isClosed) manager.removePacketListener(listener)
    }
  }
}
