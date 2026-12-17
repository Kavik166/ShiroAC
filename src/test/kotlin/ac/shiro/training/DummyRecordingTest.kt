package ac.shiro.training

import ac.shiro.config.CollectWindow
import ac.shiro.config.ConfigManager
import ac.shiro.config.ShiroSettings
import ac.shiro.data.CollectManager
import ac.shiro.data.CollectSession
import ac.shiro.data.TickBuffer
import ac.shiro.data.TickData
import ac.shiro.packet.ClientActions
import ac.shiro.player.ShiroPlayer
import ac.shiro.player.state.TrackingState
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class DummyRecordingTest {
  @Test
  fun `practice is ignored while explicit recording captures a separate non PvP window`() {
    val player = mockk<ShiroPlayer>(relaxed = true)
    val owner = UUID.randomUUID()
    val tracking = TrackingState()
    val buffer = TickBuffer(16)
    every { player.uuid } returns owner
    every { player.tracking } returns tracking
    every { player.tickBuffer } returns buffer
    every { player.compensatedEntities.getEntity(45) } returns mockk { every { isPlayer } returns false }
    val dummies = mockk<TrainingDummies>()
    every { dummies.classifyHit(owner, 45) } returnsMany listOf(TrainingDummies.Hit.PRACTICE, TrainingDummies.Hit.RECORD)
    val actions = ClientActions(mockk(), mockk(), dummies)
    actions.attack(45, player)
    assertFalse(tracking.attackThisTick)
    assertFalse(tracking.windowStartThisTick)
    actions.attack(45, player)
    assertTrue(tracking.attackThisTick)
    assertTrue(tracking.dummyAttackThisTick)
    assertFalse(tracking.windowStartThisTick)
    assertEquals(TickData.TARGET_LIVING_OTHER, tracking.attackTargetType)

    val config = mockk<ConfigManager>()
    every { config.settings } returns ShiroSettings.DEFAULT.copy(collect = CollectWindow(0, 2))
    val collection = CollectManager(mockk(), config, mockk(), mockk())
    val session = mockk<CollectSession>()
    val window = slot<List<TickData>>()
    every { session.addWindow(capture(window)) } returns Unit
    collection.activeSessions[owner] = session
    repeat(2) {
      buffer.captureRaw { row -> row.sequenceId = 1 }
      collection.onTick(player)
      buffer.advance()
      tracking.onTickEnd()
      assertFalse(tracking.dummyAttackThisTick)
    }
    assertEquals(2, window.captured.size)
    assertTrue(window.captured.all { it.windowStartKind == TickData.START_MELEE_LIVING_OTHER })
  }

  @Test
  fun `aborted tick cannot open a training window later`() {
    val tracking = TrackingState()
    tracking.dummyAttackThisTick = true
    tracking.onTickAborted()
    assertFalse(tracking.dummyAttackThisTick)
  }
}
