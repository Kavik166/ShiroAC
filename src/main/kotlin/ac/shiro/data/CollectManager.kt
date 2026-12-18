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
package ac.shiro.data

import ac.shiro.Shiro
import ac.shiro.config.ConfigManager
import ac.shiro.player.ShiroPlayer
import ac.shiro.scheduler.SchedulerService
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Level

@Suppress("TooManyFunctions")
class CollectManager(
  private val plugin: Shiro,
  private val configManager: ConfigManager,
  private val scheduler: SchedulerService,
  private val uploader: DatasetUploader,
) {
  val activeSessions: MutableMap<UUID, CollectSession> = ConcurrentHashMap()
  private val windows: MutableMap<UUID, AttackWindowTracker> = ConcurrentHashMap()
  private val unsavedSessions: MutableMap<UUID, CollectSession> = ConcurrentHashMap()

  private val participants = ConcurrentHashMap.newKeySet<UUID>()
  @Volatile private var expires = 0L
  private val autoLabel = "UNLABELED auto"

  fun available() = configManager.settings.collect.upload && System.currentTimeMillis() < expires

  private val notices = ConcurrentHashMap<UUID, Any>()
  private val optOut by lazy { org.bukkit.NamespacedKey(plugin, "no_auto_recording") }
  @Volatile private var automatic = false

  fun updateLease(enabled: Boolean, all: Boolean = false) {
    automatic = enabled && all
    expires = if (enabled) System.currentTimeMillis() + 90000 else 0L
    if (!available()) {
      notices.clear()
      participants.toList().forEach { leave(it) }
    }
  }

  fun invite(player: org.bukkit.entity.Player) {
    val uuid = player.uniqueId
    if (!automatic || !available() || uuid in participants || notices.containsKey(uuid)) return
    val token = Any()
    if (notices.putIfAbsent(uuid, token) != null) return
    scheduler.runSync(player) {
      if (!player.isOnline || notices[uuid] !== token || !available() || !automatic) {
        notices.remove(uuid, token)
        return@runSync
      }
      if (player.persistentDataContainer.has(optOut, org.bukkit.persistence.PersistentDataType.BYTE)) return@runSync
      player.sendMessage("Shiro · Через 10 секунд начнётся запись движений в бою с ником и UUID для обучения античита. Отказаться на этом сервере — /shiro dc leave")
      scheduler.runLater(player, {
        synchronized(this) {
          if (player.isOnline && notices[uuid] === token && automatic && available() &&
              !player.persistentDataContainer.has(optOut, org.bukkit.persistence.PersistentDataType.BYTE)) {
            participants.add(uuid)
          }
        }
      }, 200L)
    }
  }

  fun optOut(player: org.bukkit.entity.Player) {
    player.persistentDataContainer.set(optOut, org.bukkit.persistence.PersistentDataType.BYTE, 1.toByte())
    leave(player.uniqueId)
  }

  fun join(player: org.bukkit.entity.Player): Boolean {
    val uuid = player.uniqueId
    player.persistentDataContainer.remove(optOut)
    if (!available()) return false
    participants.add(uuid)
    return true
  }

  @Synchronized fun leave(uuid: UUID) {
    notices.remove(uuid)
    participants.remove(uuid)
    if (activeSessions[uuid]?.label == autoLabel) stopCollecting(uuid)
  }

  fun participantCount() = participants.size
  fun autoWindows() = activeSessions.values.filter { it.label == autoLabel }.sumOf { it.windowCount() }

  @Synchronized fun startCollecting(shiroPlayer: ShiroPlayer, label: String): Boolean {
    val uuid = shiroPlayer.uuid
    if (activeSessions.containsKey(uuid)) return false
    if (label != autoLabel) {
      shiroPlayer.tracking.pendingSequenceBreak = true
      shiroPlayer.tracking.pendingBufferReset = true
    }

    activeSessions[uuid] =
      CollectSession(
        sessionId = UUID.randomUUID(),
        playerUuid = uuid,
        playerName = shiroPlayer.player.name,
        label = label,
        serverVersion = plugin.server.version,
        clientVersion = shiroPlayer.user.clientVersion.protocolVersion,
      )
    windows[uuid] = AttackWindowTracker()
    return true
  }

  @Synchronized fun stopCollecting(uuid: UUID): Boolean {
    val session = removeSession(uuid) ?: return false
    // runAsync only starts on the next heartbeat, so the write is not guaranteed by shutdown.
    unsavedSessions[session.sessionId] = session
    scheduler.runAsync {
      if (unsavedSessions.remove(session.sessionId, session)) {
        writeSession(session)?.let(uploader::upload)
      }
    }
    return true
  }

  /** Sends saved sessions that never reached the backend (it was down, or the server stopped). */
  fun uploadPending() {
    scheduler.runAsync { uploader.uploadPending(plugin.dataFolder) }
  }

  private fun writeSession(session: CollectSession): java.io.File? =
    try {
      session.save(plugin.dataFolder)
    } catch (e: IOException) {
      plugin.logger.log(Level.SEVERE, "Failed to save data for ${session.playerName}", e)
      null
    }

  @Synchronized fun cancelCollecting(uuid: UUID): Boolean = removeSession(uuid) != null

  fun getSession(uuid: UUID): CollectSession? = activeSessions[uuid]

  fun saveAll() {
    val uuids = activeSessions.keys.toList()
    for (uuid in uuids) {
      val session = removeSession(uuid) ?: continue
      writeSession(session)
    }
    for ((id, session) in unsavedSessions) {
      if (unsavedSessions.remove(id, session)) {
        writeSession(session)
      }
    }
  }

  fun getCurrentProgress(uuid: UUID): Int = windows[uuid]?.ticksSinceAttack ?: -1

  fun getPostWindow(): Int = configManager.settings.collect.post

  fun onTick(shiroPlayer: ShiroPlayer) {
    val uuid = shiroPlayer.uuid
    if (uuid in participants) {
      val current = activeSessions[uuid]
      if (!available() || current == null || (current.label == autoLabel &&
          (current.windowCount() >= 150 || System.currentTimeMillis() - current.startTime.toEpochMilli() >= 300000))) {
        synchronized(this) {
          if (!available()) leave(uuid)
          else if (uuid in participants && current === activeSessions[uuid]) {
            if (current != null) stopCollecting(uuid)
            startCollecting(shiroPlayer, autoLabel)
          }
        }
      }
    }
    val session = activeSessions[uuid]
    if (session == null) {
      windows.remove(uuid)
      return
    }

    val tracker = windows.getOrPut(uuid) { AttackWindowTracker() }
    val collect = configManager.settings.collect
    val tracking = shiroPlayer.tracking
    val pvp = tracking.windowStartThisTick && tracking.windowStartKind == TickData.START_MELEE_PLAYER
    // Keep training windows distinct from PvP. They must not trigger live checks.
    if (tracking.dummyAttackThisTick && !pvp) shiroPlayer.tickBuffer.markAttack()
    tracker.onTick(
      shiroPlayer.tickBuffer,
      pvp || tracking.dummyAttackThisTick,
      if (pvp) TickData.START_MELEE_PLAYER else TickData.START_MELEE_LIVING_OTHER,
      collect.post,
    ) { ticks, attackIndex, kind ->
      val window =
        shiroPlayer.tickBuffer.extractWindow(
          collect.pre,
          collect.post,
          ticks,
          attackIndex,
          kind,
        )
      if (window != null) synchronized(this) {
        if (activeSessions[uuid] === session) session.addWindow(window)
      }
    }
  }

  private fun removeSession(uuid: UUID): CollectSession? {
    val session = activeSessions.remove(uuid) ?: return null
    windows.remove(uuid)
    return session
  }
}
