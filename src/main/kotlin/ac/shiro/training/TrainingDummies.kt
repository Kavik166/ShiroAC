package ac.shiro.training

import ac.shiro.Shiro
import ac.shiro.data.CollectManager
import ac.shiro.platform.scheduler.PlatformScheduler
import ac.shiro.platform.scheduler.TaskHandle
import ac.shiro.utils.Message
import ac.shiro.utils.Messages
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.entity.Mannequin
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityPortalEvent
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerChangedWorldEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.util.BoundingBox

class TrainingDummies(
  private val plugin: Shiro,
  private val scheduler: PlatformScheduler,
  private val messages: Messages,
  private val collection: CollectManager,
) : Listener, AutoCloseable {
  private class Session(val player: Player, val body: Mannequin) {
    val owner = player.uniqueId
    val id = body.entityId
    val motion = DummyMotion()
    var task: TaskHandle? = null
    var ticks = 0
    var hits = 0
    var lastHit = -10
  }

  private val byOwner = ConcurrentHashMap<UUID, Session>()
  private val byEntity = ConcurrentHashMap<Int, Session>()

  enum class Hit { NORMAL, PRACTICE, RECORD }

  // Packet threads only read immutable identifiers. Never access Bukkit entities here.
  fun classifyHit(player: UUID, id: Int): Hit {
    val session = byEntity[id] ?: return Hit.NORMAL
    return if (session.owner == player && collection.getSession(player) != null) Hit.RECORD
    else Hit.PRACTICE
  }

  fun spawn(player: Player): Message {
    if (byOwner.containsKey(player.uniqueId)) return Message.DUMMY_EXISTS
    val origin = player.location.apply { pitch = 0f }
    val at = origin.clone().add(origin.direction.multiply(2.4))
    if (!clear(at) || player.world.rayTraceBlocks(player.eyeLocation, origin.direction, 2.4) != null) {
      return Message.DUMMY_BLOCKED
    }
    at.yaw += 180f
    val body = player.world.spawn(at, Mannequin::class.java) {
      it.isPersistent = false
      it.isImmovable = false
      it.isSilent = true
      it.isInvulnerable = false
      it.isCustomNameVisible = true
      updateName(it, 0)
    }
    if (!body.isValid) return Message.DUMMY_BLOCKED
    val session = Session(player, body)
    byOwner[session.owner] = session
    byEntity[session.id] = session
    session.task = scheduler.entityScheduler.runAtFixedRate(
      body, plugin, { tick(session) }, { forget(session) }, 1L, 1L
    )
    if (session.task == null) {
      forget(session)
      body.remove()
      return Message.DUMMY_BLOCKED
    }
    return Message.DUMMY_SPAWNED
  }

  private fun clear(at: Location): Boolean {
    val world = at.world ?: return false
    if (!Bukkit.isOwnedByCurrentRegion(at) || !at.isChunkLoaded || !world.worldBorder.isInside(at)) return false
    val box = BoundingBox.of(at, 0.30, 0.0, 0.30)
    val ground = box.clone().expand(0.0, 0.15, 0.0).shift(0.0, -0.16, 0.0)
    return world.hasCollisionsIn(ground) &&
      !world.hasCollisionsIn(box.expand(0.0, 0.9, 0.0).shift(0.0, 0.91, 0.0)) &&
      !at.block.isLiquid
  }

  private fun tick(session: Session) {
    val body = session.body
    val player = session.player
    if (!body.isValid || byOwner[session.owner] !== session || ++session.ticks >= 10 * 60 * 20 ||
      !Bukkit.isOwnedByCurrentRegion(player) || !player.isOnline || player.world !== body.world ||
      player.location.distanceSquared(body.location) > 16.0 * 16.0) {
      dispose(session)
      return
    }

    val at = body.location
    val delta = player.location.subtract(at).toVector()
    if (delta.x != 0.0 || delta.z != 0.0) body.setRotation(at.setDirection(delta).yaw, 0f)
    val next = session.motion.step(delta.x, delta.z, body.isOnGround, body.velocity.y) { step ->
      clear(at.clone().add(step.x * 4, 0.0, step.z * 4))
    }
    if (next != null) body.velocity = next
  }

  @Suppress("DEPRECATION")
  private fun updateName(body: Mannequin, hits: Int) {
    body.customName = "${messages.rawMessage(Message.DUMMY_NAME)} $hits"
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  fun onDamage(event: EntityDamageEvent) {
    val session = byEntity[event.entity.entityId] ?: return
    event.isCancelled = true
    if (event !is EntityDamageByEntityEvent || event.cause != EntityDamageEvent.DamageCause.ENTITY_ATTACK ||
      event.damager !== session.player || session.ticks - session.lastHit < 5) return
    session.lastHit = session.ticks
    session.motion.hit()
    val body = session.body
    updateName(body, ++session.hits)
    body.playHurtAnimation(0f)
    val away = body.location.subtract(session.player.location).toVector().setY(0.0)
    if (away.lengthSquared() > 0.001) away.normalize().multiply(0.24)
    body.velocity = away.setY(if (body.isOnGround) 0.24 else body.velocity.y)
  }

  @EventHandler
  fun onInteract(event: PlayerInteractEntityEvent) {
    if (byEntity.containsKey(event.rightClicked.entityId)) event.isCancelled = true
  }

  @EventHandler
  fun onPortal(event: EntityPortalEvent) {
    if (byEntity.containsKey(event.entity.entityId)) event.isCancelled = true
  }

  @EventHandler
  fun onQuit(event: PlayerQuitEvent) { remove(event.player.uniqueId) }

  @EventHandler
  fun onWorldChange(event: PlayerChangedWorldEvent) { remove(event.player.uniqueId) }

  @EventHandler
  fun onDeath(event: PlayerDeathEvent) { remove(event.entity.uniqueId) }

  fun remove(owner: UUID): Int? {
    val session = byOwner.remove(owner) ?: return null
    // A distant Folia region owns its own cleanup on the next entity tick.
    if (Bukkit.isOwnedByCurrentRegion(session.body)) dispose(session)
    return session.hits
  }

  private fun forget(session: Session) {
    byOwner.remove(session.owner, session)
    byEntity.remove(session.id, session)
  }

  private fun dispose(session: Session) {
    forget(session)
    session.task?.cancel()
    if (session.body.isValid) session.body.remove()
  }

  override fun close() {
    byEntity.values.toList().forEach { session ->
      runCatching { dispose(session) }
        .onFailure { plugin.logger.warning("Could not remove training dummy: ${it.message}") }
    }
  }
}
