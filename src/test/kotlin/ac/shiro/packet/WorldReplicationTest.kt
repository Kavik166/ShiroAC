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
package ac.shiro.packet

import ac.shiro.player.ShiroPlayer
import com.github.retrooper.packetevents.event.PacketSendEvent
import com.github.retrooper.packetevents.netty.buffer.ByteBufHelper
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.verify
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.Test

class WorldReplicationTest {
  @Test
  fun `bad palette invalidates only this column and the next chunk still decodes`() {
    val buf = Any()
    val header = Any()
    val event = mockk<PacketSendEvent>(relaxed = true)
    val player = mockk<ShiroPlayer>(relaxed = true)
    every { event.byteBuf } returns buf
    every { event.lastUsedWrapper } returns null
    mockkStatic(ByteBufHelper::class) {
      every { ByteBufHelper.readerIndex(buf) } returns 3
      every { ByteBufHelper.readerIndex(buf, 3) } returns buf
      every { ByteBufHelper.readableBytes(buf) } returns 64
      every { ByteBufHelper.duplicate(buf) } returns header
      every { ByteBufHelper.readInt(header) } returnsMany listOf(-7, 42)
      val result = WorldReplication.readColumn<String>(event, player) {
        throw ArrayIndexOutOfBoundsException(16)
      }
      assertNull(result)
      assertEquals("ok", WorldReplication.readColumn(event, player) { "ok" })
      verify(exactly = 1) {
        ByteBufHelper.readerIndex(buf, 3)
        player.compensatedWorld.onChunkUnload(-7, 42)
        event.lastUsedWrapper = null
      }
    }
  }
}
