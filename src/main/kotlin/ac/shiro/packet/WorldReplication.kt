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
package ac.shiro.packet

import ac.shiro.player.ShiroPlayer
import com.github.retrooper.packetevents.PacketEvents
import com.github.retrooper.packetevents.event.PacketSendEvent
import com.github.retrooper.packetevents.netty.buffer.ByteBufHelper
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerBlockChange
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerChunkData
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerMultiBlockChange
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUnloadChunk
import java.util.concurrent.atomic.AtomicBoolean
import java.util.logging.Logger

internal object WorldReplication {
  private val warned = AtomicBoolean()

  // PacketEvents can fail inside ListPalette before a column is available.
  // Keep the original outgoing bytes and discard any stale copy of this column.
  internal inline fun <T> readColumn(event: PacketSendEvent, player: ShiroPlayer, read: () -> T): T? {
    val buf = event.byteBuf
    val start = ByteBufHelper.readerIndex(buf)
    val previous = event.lastUsedWrapper
    return try {
      read()
    } catch (failure: IndexOutOfBoundsException) {
      event.lastUsedWrapper = previous
      ByteBufHelper.readerIndex(buf, start)
      if (ByteBufHelper.readableBytes(buf) >= 2 * Int.SIZE_BYTES) {
        val header = ByteBufHelper.duplicate(buf)
        player.compensatedWorld.onChunkUnload(
          ByteBufHelper.readInt(header),
          ByteBufHelper.readInt(header),
        )
      }
      warnOnce(failure)
      null
    }
  }

  internal fun warnOnce(failure: IndexOutOfBoundsException) {
    if (warned.compareAndSet(false, true)) {
      Logger.getLogger("Shiro").warning(
        "Skipped unreadable chunk data (${failure.message}). Further chunk warnings suppressed."
      )
    }
  }

  fun onChunk(event: PacketSendEvent, player: ShiroPlayer) {
    val col = readColumn(event, player) { WrapperPlayServerChunkData(event).column } ?: return
    val sections = col.chunks ?: return
    player.compensatedWorld.onChunkLoad(col.x, col.z, sections)
  }

  fun onUnload(event: PacketSendEvent, player: ShiroPlayer) {
    val unload = WrapperPlayServerUnloadChunk(event)
    player.compensatedWorld.onChunkUnload(unload.chunkX, unload.chunkZ)
  }

  fun onBlock(event: PacketSendEvent, player: ShiroPlayer) {
    val blockChange = WrapperPlayServerBlockChange(event)
    val pos = blockChange.blockPosition
    val state = blockChange.blockState
    player.latencyUtils.addRealTimeTask(player.lastSentTransaction()) {
      player.compensatedWorld.setBlock(pos.x, pos.y, pos.z, state)
    }
  }

  fun onMultiBlock(event: PacketSendEvent, player: ShiroPlayer) {
    val multi = WrapperPlayServerMultiBlockChange(event)
    val version = PacketEvents.getAPI().serverManager.version.toClientVersion()
    val changes = multi.blocks.map { Triple(it.x, it.y, it.z) to it.getBlockState(version) }
    player.latencyUtils.addRealTimeTask(player.lastSentTransaction()) {
      for ((at, state) in changes) {
        player.compensatedWorld.setBlock(at.first, at.second, at.third, state)
      }
    }
  }
}
