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
@file:Suppress("ReturnCount")

package ac.shiro.mitigation

import ac.shiro.api.event.mitigation.MitigationApplyEvent
import ac.shiro.api.impl.Sessions
import ac.shiro.api.impl.apiTier
import ac.shiro.api.impl.event.MitigationApplyEventImpl
import ac.shiro.api.impl.event.ShiroEvents
import ac.shiro.api.mitigation.MitigationChannel
import ac.shiro.api.mitigation.MitigationTier
import ac.shiro.player.PlayerDataManager
import ac.shiro.player.ShiroPlayer
import kotlin.random.Random
import org.bukkit.entity.EnderCrystal
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.entity.TNTPrimed
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityRegainHealthEvent
import org.bukkit.event.entity.ProjectileLaunchEvent

private const val SURVIVES_BY = 0.5

@Suppress("TooManyFunctions")
class MitigationChannelListener(
  private val playerDataManager: PlayerDataManager,
  private val stamps: HitStamps,
  private val events: ShiroEvents,
  private val sessions: Sessions,
  private val random: Random = Random.Default,
) : Listener {

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  fun onDamage(event: EntityDamageByEntityEvent) {
    val victim = event.entity as? Player ?: return
    val direct = event.damager
    val attacker = causingPlayer(direct)

    if (attacker == null) {
      scaleStamped(event, victim, direct?.uniqueId)
      boostIncoming(event, victim)
      return
    }
    if (attacker.uniqueId == victim.uniqueId) return
    boostIncoming(event, victim)

    val shiroPlayer = playerDataManager.getPlayer(attacker) ?: return

    if (direct !is Projectile && cancelled(shiroPlayer, victim)) {
      event.isCancelled = true
      return
    }

    val channel = if (direct is Projectile) EffectChannel.PROJECTILE else EffectChannel.MELEE
    scale(event, shiroPlayer, channel, multiplierFrom(shiroPlayer, direct, channel))
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  fun onLaunch(event: ProjectileLaunchEvent) {
    val projectile = event.entity
    val shooter = projectile.shooter as? Player ?: return
    val shiroPlayer = playerDataManager.getPlayer(shooter) ?: return
    stamps.remember(
      projectile.uniqueId,
      shiroPlayer.uuid,
      multiplier(shiroPlayer, EffectChannel.PROJECTILE),
    )
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  fun onCrystalHit(event: EntityDamageByEntityEvent) {
    val crystal = event.entity as? EnderCrystal ?: return
    val attacker = causingPlayer(event.damager) ?: return
    val shiroPlayer = playerDataManager.getPlayer(attacker) ?: return
    stamps.remember(
      crystal.uniqueId,
      shiroPlayer.uuid,
      multiplier(shiroPlayer, EffectChannel.CRYSTAL),
    )
  }

  private fun causingPlayer(direct: org.bukkit.entity.Entity?): Player? =
    when (direct) {
      is Player -> direct
      is Projectile -> direct.shooter as? Player
      is TNTPrimed -> direct.source as? Player
      else -> null
    }

  private fun multiplierFrom(
    shiroPlayer: ShiroPlayer,
    direct: org.bukkit.entity.Entity?,
    channel: EffectChannel,
  ): Double =
    if (direct is Projectile) {
      stamps.take(direct.uniqueId)?.multiplier ?: 1.0
    } else {
      multiplier(shiroPlayer, channel)
    }

  private fun scaleStamped(
    event: EntityDamageByEntityEvent,
    victim: Player,
    subject: java.util.UUID?,
  ) {
    val stamp = subject?.let { stamps.peek(it) } ?: return
    if (stamp.owner == victim.uniqueId) return
    val shiroPlayer = playerDataManager.getPlayer(stamp.owner) ?: return
    scale(event, shiroPlayer, EffectChannel.CRYSTAL, stamp.multiplier)
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  fun onHeal(event: EntityRegainHealthEvent) {
    val player = event.entity as? Player ?: return
    val shiroPlayer = playerDataManager.getPlayer(player) ?: return
    val multiplier = multiplier(shiroPlayer, EffectChannel.HEALING)
    if (multiplier >= 1.0) return
    if (vetoed(shiroPlayer, EffectChannel.HEALING, multiplier, null)) return
    event.amount = event.amount * multiplier
  }

  private fun cancelled(shiroPlayer: ShiroPlayer, victim: Entity): Boolean {
    val chance = shiroPlayer.mitigation.chanceFor(EffectChannel.CANCEL)
    if (chance <= 0.0 || random.nextDouble() >= chance) return false
    return !vetoed(shiroPlayer, EffectChannel.CANCEL, chance, victim)
  }

  private fun boostIncoming(event: EntityDamageByEntityEvent, victim: Player) {
    val shiroPlayer = playerDataManager.getPlayer(victim) ?: return
    val multiplier = multiplier(shiroPlayer, EffectChannel.INCOMING)
    if (multiplier <= 1.0) return
    if (vetoed(shiroPlayer, EffectChannel.INCOMING, multiplier, event.damager)) return

    val survivable = event.finalDamage < victim.health
    event.damage = event.damage * multiplier

    if (!survivable || event.finalDamage < victim.health) return
    val room = (victim.health - SURVIVES_BY) / event.finalDamage
    event.damage = event.damage * room.coerceIn(0.0, 1.0)
  }

  private fun scale(
    event: EntityDamageByEntityEvent,
    shiroPlayer: ShiroPlayer,
    channel: EffectChannel,
    multiplier: Double,
  ) {
    if (multiplier >= 1.0) return
    if (vetoed(shiroPlayer, channel, multiplier, event.entity)) return
    event.damage = event.damage * multiplier
  }

  private fun multiplier(shiroPlayer: ShiroPlayer, channel: EffectChannel): Double =
    shiroPlayer.mitigation.multiplierFor(channel)

  private fun vetoed(
    shiroPlayer: ShiroPlayer,
    channel: EffectChannel,
    effect: Double,
    counterpart: Entity?,
  ): Boolean {
    if (!events.wants(MitigationApplyEvent::class.java)) return false
    val state = shiroPlayer.mitigation
    val event =
      MitigationApplyEventImpl(
        sessions.of(shiroPlayer),
        MitigationChannel.valueOf(channel.name),
        apiTier(state.appliedTier.name) ?: MitigationTier.NONE,
        state.applied?.id,
        effect,
        counterpart,
      )
    return events.fire(event).isCancelled
  }
}
