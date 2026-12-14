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
@file:Suppress("LongParameterList", "TooManyFunctions")

package ac.shiro.mitigation

import ac.shiro.Shiro
import ac.shiro.alert.AlertManager
import ac.shiro.alert.AlertType
import ac.shiro.api.impl.Sessions
import ac.shiro.api.impl.apiTier
import ac.shiro.api.impl.event.MitigationChangeEventImpl
import ac.shiro.api.impl.event.ShiroEvents
import ac.shiro.config.ConfigManager
import ac.shiro.debug.DebugCategory
import ac.shiro.debug.DebugManager
import ac.shiro.platform.scheduler.TaskHandle
import ac.shiro.player.PlayerDataManager
import ac.shiro.player.ShiroPlayer
import ac.shiro.scheduler.SchedulerService
import ac.shiro.utils.Message
import ac.shiro.utils.Messages
import ac.shiro.utils.WallClock
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private const val PERIOD_TICKS = 20L
private const val ANSWER_STALE_MILLIS = 3_000L
private const val DEFAULT_COMBAT_TICKS = 64
private const val RELOAD = "configuration reloaded"

class MitigationRuntime(
  private val messages: Messages,
  private val plugin: Shiro,
  private val playerDataManager: PlayerDataManager,
  private val configManager: ConfigManager,
  private val alertManager: AlertManager,
  private val skip: MitigationSkip,
  private val engine: RuleEngine,
  private val stamps: HitStamps,
  private val debugManager: DebugManager,
  private val scheduler: SchedulerService,
  private val logStore: MitigationLogStore,
  private val settings: MitigationSettingsSource,
  private val clock: WallClock,
  private val events: ShiroEvents,
  private val sessions: Sessions,
) {

  private var handle: TaskHandle? = null

  fun enable() {
    plugin.server.pluginManager.registerEvents(
      MitigationChannelListener(playerDataManager, stamps, events, sessions),
      plugin,
    )
    handle = scheduler.runTimer({ tick() }, PERIOD_TICKS, PERIOD_TICKS)
  }

  fun disable() {
    handle?.cancel()
    handle = null
    playerDataManager.getPlayers().forEach { release(it, async = false) }
    stamps.clear()
  }

  fun reload() {
    val fresh = settings().rules.associateBy { it.id }
    playerDataManager.getPlayers().forEach { shiroPlayer ->
      val state = shiroPlayer.mitigation
      val appliedId = state.applied?.id
      val before = state.appliedTier
      if (appliedId != null && fresh[appliedId] == null) {
        release(shiroPlayer)
        announce(shiroPlayer, RuleChange(appliedId, null, RELOAD), before)
        return@forEach
      }
      state.updatePhase { phase ->
        phase.copy(
          matched = phase.matched?.let { fresh[it.id] },
          applied = phase.applied?.let { fresh[it.id] },
          spent = phase.spent?.let { fresh[it.id] },
        )
      }
      if (state.appliedTier != before) {
        announce(shiroPlayer, RuleChange(appliedId, appliedId, RELOAD), before)
      }
    }
  }

  fun clearFor(shiroPlayer: ShiroPlayer) {
    release(shiroPlayer)
  }

  internal fun tick() {
    playerDataManager.getPlayers().forEach(::advance)
  }

  fun factsFor(shiroPlayer: ShiroPlayer): RuleFacts {
    val now = clock()
    val state = shiroPlayer.mitigation
    val ai = shiroPlayer.detection
    val heard = state.lastAnswerAtMillis
    val listening = heard != 0L && now - heard <= ANSWER_STALE_MILLIS
    return RuleFacts(
      score = state.score,
      buffer = ai.primaryBuffer,
      probability = if (listening) ai.lastCheatProbability else 0.0,
      answers = state.answers,
      sessions = state.history.sessions,
      days = state.history.days,
      onlineMillis = now - shiroPlayer.joinTime,
      inCombat =
        shiroPlayer.combat.ticksSinceAttack <=
          (configManager.streamProfile?.primary?.span ?: DEFAULT_COMBAT_TICKS),
      probabilityHolds = if (listening) state.probabilityHolds() else emptyMap(),
      labelBuffers = primaryOnly(ai.labelBufferSnapshot()),
      labelProbabilities = if (listening) primaryOnly(ai.lastLabelProbabilities) else emptyMap(),
    )
  }

  private fun primaryOnly(values: Map<String, Double>): Map<String, Double> = values.filterKeys {
    '/' !in it
  }

  private fun advance(shiroPlayer: ShiroPlayer) {
    val state = shiroPlayer.mitigation
    val applying = state.appliedTier
    val wasApplied = state.applied
    val startedAt = state.appliedAtMillis
    val peak = state.peakScore

    val facts = factsFor(shiroPlayer)
    val reason = skip.skipReason(shiroPlayer)

    val change = engine.evaluate(state, facts, reason)
    if (state.applied !== wasApplied && wasApplied != null && startedAt != 0L) {
      log(shiroPlayer, wasApplied, applying, startedAt, peak)
    }
    trackPeak(state, wasApplied)

    countTowardsRepeat(shiroPlayer)

    if (change != null) announce(shiroPlayer, change, applying)
    tellStaff(shiroPlayer, applying)
  }

  private fun countTowardsRepeat(shiroPlayer: ShiroPlayer) {
    val state = shiroPlayer.mitigation
    if (state.countedThisSession || state.matched == null) return
    state.countedThisSession = true

    val today =
      Instant.ofEpochMilli(clock()).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    val seen = state.history
    val firstEver = seen.sessions == 0
    state.history =
      ScoreHistory(
        sessions = seen.sessions + 1,
        days = if (!firstEver && today == seen.lastDay) seen.days else seen.days + 1,
        lastDay = today,
      )
  }

  private fun trackPeak(state: MitigationState, wasApplied: MitigationRule?) {
    val score = state.score
    state.updatePhase { phase ->
      phase.copy(
        peakScore =
          when {
            phase.applied == null -> 0.0
            phase.applied !== wasApplied -> score
            else -> maxOf(phase.peakScore, score)
          }
      )
    }
  }

  private fun log(
    shiroPlayer: ShiroPlayer,
    rule: MitigationRule,
    tier: MitigationTier,
    startedAt: Long,
    peak: Double,
    async: Boolean = true,
  ) {
    if (async) {
      scheduler.runAsync { logStore.record(shiroPlayer, rule, tier, startedAt, peak) }
    } else {
      logStore.record(shiroPlayer, rule, tier, startedAt, peak)
    }
  }

  private fun release(shiroPlayer: ShiroPlayer, async: Boolean = true) {
    val state = shiroPlayer.mitigation
    val running = state.applied
    if (running != null && state.appliedAtMillis != 0L) {
      log(
        shiroPlayer,
        running,
        state.appliedTier,
        state.appliedAtMillis,
        maxOf(state.peakScore, state.score),
        async,
      )
    }
    val now = clock()
    state.updatePhase { RulePhase(onsetAtMillis = now, holdUntilMillis = now) }
  }

  private fun tellStaff(shiroPlayer: ShiroPlayer, was: MitigationTier) {
    val state = shiroPlayer.mitigation
    val now = state.appliedTier
    if (now == was || !now.atLeast(FIRST_GAMEPLAY_TIER) || now.ordinal <= was.ordinal) return

    alertManager.send(
      messages.getMessage(
        Message.MITIGATIONS_ALERT,
        "player",
        shiroPlayer.player.name,
        "tier",
        state.tierName,
        "score",
        format(state.score),
        "active",
        state.applied?.id ?: "-",
      ),
      AlertType.MITIGATION,
    )
  }

  private fun announce(shiroPlayer: ShiroPlayer, change: RuleChange, previous: MitigationTier) {
    val state = shiroPlayer.mitigation
    debugManager.log(
      DebugCategory.MITIGATION,
      "${shiroPlayer.player.name} ${change.from ?: "-"} -> ${change.to ?: "-"} " +
        "at ${format(state.score)}: ${change.reason}",
    )
    events.publish(
      MitigationChangeEventImpl(
        sessions.of(shiroPlayer),
        apiTier(previous.name) ?: ac.shiro.api.mitigation.MitigationTier.NONE,
        apiTier(state.appliedTier.name) ?: ac.shiro.api.mitigation.MitigationTier.NONE,
        change.from,
        change.to,
        null,
      )
    )
  }

  private fun format(value: Double): String = String.format(Locale.US, "%.2f", value)
}
