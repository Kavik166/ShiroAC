package ac.shiro.training

import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class DummyMotionTest {
  @Test
  fun `circles the owner at melee distance and jumps from the ground`() {
    val motion = DummyMotion(Random(31))
    val steps = List(120) { assertNotNull(motion.step(2.35, 0.0, true, 0.0) { true }) }
    assertTrue(steps.all { it.x == 0.0 })
    assertTrue(steps.any { it.z < 0 } && steps.any { it.z > 0 })
    assertTrue(steps.count { it.y == 0.42 } in 2..5)
  }

  @Test
  fun `approaches at range and backs up when crowded without jumping in air`() {
    val motion = DummyMotion()
    repeat(100) {
      val step = assertNotNull(motion.step(6.0, 0.0, false, -0.25) { true })
      assertTrue(step.x > 0)
      assertEquals(-0.25, step.y)
    }
    assertTrue(motion.step(0.7, 0.0, true, 0.0) { true }!!.x < 0)
    assertTrue(motion.step(0.0, 0.0, true, 0.0) { true }!!.length().isFinite())
  }

  @Test
  fun `reverses near obstacles and stops at blocked edges`() {
    val motion = DummyMotion(Random(12))
    val first = motion.step(2.35, 0.0, true, 0.0) { true }!!
    val reversed = motion.step(2.35, 0.0, true, 0.0) { it.z * first.z < 0 }!!
    assertEquals(-first.z, reversed.z)
    assertEquals(0.0, motion.step(2.35, 0.0, true, 0.0) { false }!!.length())
  }

  @Test
  fun `knockback survives five ticks before steering resumes`() {
    val motion = DummyMotion()
    motion.hit()
    repeat(5) { assertNull(motion.step(1.0, 1.0, false, 0.17) { true }) }
    assertNotNull(motion.step(1.0, 1.0, true, 0.0) { true })
  }
}
