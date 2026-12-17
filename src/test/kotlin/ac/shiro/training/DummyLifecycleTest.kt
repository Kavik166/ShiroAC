package ac.shiro.training

import ac.shiro.data.CollectManager
import ac.shiro.platform.scheduler.PlatformScheduler
import ac.shiro.platform.scheduler.TaskHandle
import ac.shiro.utils.Message
import ac.shiro.utils.Messages
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import java.util.UUID
import java.util.function.Consumer
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.World
import org.bukkit.entity.Entity
import org.bukkit.entity.Mannequin
import org.bukkit.entity.Player
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.junit.jupiter.api.Test

class DummyLifecycleTest {
  @Test
  fun `one mannequin per owner, melee feedback, optional collection and cleanup`() {
    val world = mockk<World>(relaxed = true)
    val player = mockk<Player>()
    val id = UUID.randomUUID()
    every { player.world } returns world
    every { player.location } answers { Location(world, 0.0, 64.0, 0.0) }
    every { player.eyeLocation } answers { Location(world, 0.0, 65.62, 0.0) }
    every { player.uniqueId } returns id
    val body = mockk<Mannequin>(relaxed = true)
    every { body.entityId } returns 55
    every { body.isValid } returns true
    every { body.location } answers { Location(world, 0.0, 64.0, 2.4) }
    every { body.isOnGround } returns true
    every { world.isChunkLoaded(any<Int>(), any<Int>()) } returns true
    every { world.worldBorder.isInside(any<Location>()) } returns true
    every { world.hasCollisionsIn(any()) } returnsMany listOf(true, false)
    every { world.getBlockAt(any<Location>()).isLiquid } returns false
    every { world.rayTraceBlocks(any(), any(), any()) } returns null
    every { world.spawn(any(), Mannequin::class.java, any<Consumer<Mannequin>>()) } answers {
      thirdArg<Consumer<Mannequin>>().accept(body)
      body
    }

    val scheduler = mockk<PlatformScheduler>()
    val handle = mockk<TaskHandle>(relaxed = true)
    every { scheduler.entityScheduler.runAtFixedRate(body, any(), any(), any(), 1L, 1L) } returns handle
    val messages = mockk<Messages>()
    every { messages.rawMessage(Message.DUMMY_NAME) } returns "Hits"
    val collection = mockk<CollectManager>()
    every { collection.getSession(id) } returns null
    val dummies = TrainingDummies(mockk(), scheduler, messages, collection)
    mockkStatic(Bukkit::class)
    try {
      every { Bukkit.isOwnedByCurrentRegion(any<Location>()) } returns true
      every { Bukkit.isOwnedByCurrentRegion(any<Entity>()) } returns true
      assertEquals(Message.DUMMY_SPAWNED, dummies.spawn(player))
      assertEquals(Message.DUMMY_EXISTS, dummies.spawn(player))
      assertEquals(TrainingDummies.Hit.PRACTICE, dummies.classifyHit(id, 55))
      every { collection.getSession(id) } returns mockk()
      assertEquals(TrainingDummies.Hit.RECORD, dummies.classifyHit(id, 55))
      assertEquals(TrainingDummies.Hit.PRACTICE, dummies.classifyHit(UUID.randomUUID(), 55))
      assertEquals(TrainingDummies.Hit.NORMAL, dummies.classifyHit(id, 56))

      val event = mockk<EntityDamageByEntityEvent>(relaxed = true)
      every { event.entity } returns body
      every { event.cause } returns EntityDamageEvent.DamageCause.ENTITY_ATTACK
      every { event.damager } returns mockk<Player>()
      dummies.onDamage(event)
      verify(exactly = 0) { body.playHurtAnimation(any()) }
      every { event.damager } returns player
      repeat(2) { dummies.onDamage(event) }
      verify(exactly = 1) { body.playHurtAnimation(any()) }
      verify { event.isCancelled = true }
      assertEquals(1, dummies.remove(id))
      assertNull(dummies.remove(id))
      assertEquals(TrainingDummies.Hit.NORMAL, dummies.classifyHit(id, 55))
      verify(exactly = 1) { handle.cancel() }
      verify(exactly = 1) { body.remove() }
    } finally {
      unmockkStatic(Bukkit::class)
    }
  }
}
