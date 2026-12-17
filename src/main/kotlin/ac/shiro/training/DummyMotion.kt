package ac.shiro.training

import kotlin.math.hypot
import kotlin.random.Random
import org.bukkit.util.Vector

/** One tick per call. Leave vertical acceleration and collisions to Minecraft. */
internal class DummyMotion(private val random: Random = Random.Default) {
  private var side = if (random.nextBoolean()) 1 else -1
  private var turnIn = random.nextInt(16, 36)
  private var jumpIn = random.nextInt(20, 45)
  private var recoil = 0

  fun hit() {
    recoil = 5
    turn()
    jumpIn = random.nextInt(14, 36)
  }

  private fun turn() {
    side = -side
    turnIn = random.nextInt(16, 36)
  }

  fun step(dx: Double, dz: Double, grounded: Boolean, currentY: Double, safe: (Vector) -> Boolean): Vector? {
    if (recoil > 0) {
      recoil--
      return null
    }
    if (--turnIn <= 0) turn()
    val distance = hypot(dx, dz)
    val x = if (distance < 0.01) 1.0 else dx / distance
    val z = if (distance < 0.01) 0.0 else dz / distance
    val approach = ((distance - 2.35) * 0.24).coerceIn(-0.15, 0.20)
    val strafe = if (distance > 3.2) 0.07 else 0.15
    fun direction() = Vector(x * approach - z * side * strafe, currentY, z * approach + x * side * strafe)
    var velocity = direction()
    if (grounded && !safe(velocity)) {
      turn()
      velocity = direction()
      if (!safe(velocity)) return Vector(0.0, currentY, 0.0)
    }
    if (--jumpIn <= 0 && grounded) {
      velocity.y = 0.42
      jumpIn = random.nextInt(25, 56)
    }
    return velocity
  }
}
