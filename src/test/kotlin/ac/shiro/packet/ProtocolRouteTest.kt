package ac.shiro.packet

import ac.shiro.player.ShiroPlayer
import com.github.retrooper.packetevents.event.PacketReceiveEvent
import io.mockk.Called
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test

class ProtocolRouteTest {
  @Test
  fun `active ProtocolLib route skips the PacketEvents decoder`() {
    val actions = ClientActions(mockk(), mockk(), mockk())
    val event = mockk<PacketReceiveEvent>()
    val player = mockk<ShiroPlayer>()
    actions.protocolActive = { true }
    actions.onInteract(event, player)
    verify { listOf(event, player) wasNot Called }
  }
}
