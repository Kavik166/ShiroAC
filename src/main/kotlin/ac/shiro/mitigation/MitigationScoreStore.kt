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
package ac.shiro.mitigation

import ac.shiro.database.DatabaseManager
import ac.shiro.database.StoredScore
import ac.shiro.player.ShiroPlayer
import ac.shiro.scheduler.SchedulerService
import ac.shiro.utils.WallClock

class MitigationScoreStore(
  private val databaseManager: DatabaseManager,
  private val scheduler: SchedulerService,
  private val settings: MitigationSettingsSource,
  private val clock: WallClock,
) {

  fun restoreOnLogin(shiroPlayer: ShiroPlayer) {
    val score = settings().score
    if (!score.persistEnabled) return

    scheduler.runAsync {
      val available = databaseManager.isAvailable
      val stored = databaseManager.database.loadMitigationScore(shiroPlayer.uuid)
      shiroPlayer.scoreLoaded = available && databaseManager.isAvailable
      if (stored == null) return@runAsync
      if (!shiroPlayer.player.isOnline) return@runAsync

      val now = clock()
      val age = now - stored.updatedAt
      if (age < 0L || age > score.persistTtlMillis) return@runAsync

      val decayed = ScoreMath.decay(stored.score, age, score.halfLifeMillis)
      scheduler.runSync(shiroPlayer.player) {
        if (!shiroPlayer.player.isOnline) return@runSync
        shiroPlayer.mitigation.restore(decayed, now, score)
        shiroPlayer.mitigation.history = ScoreHistory(stored.sessions, stored.days, stored.lastDay)
      }
    }
  }

  fun save(shiroPlayer: ShiroPlayer) {
    if (!settings().score.persistEnabled || !shiroPlayer.scoreLoaded) return

    val state = shiroPlayer.mitigation
    val seen = state.history
    if (state.score == 0.0 && seen == ScoreHistory.EMPTY) return

    databaseManager.database.saveMitigationScore(
      shiroPlayer.uuid,
      StoredScore(
        score = state.score,
        updatedAt = clock(),
        sessions = seen.sessions,
        days = seen.days,
        lastDay = seen.lastDay,
      ),
    )
  }
}
