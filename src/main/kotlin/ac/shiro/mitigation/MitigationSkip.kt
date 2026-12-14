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

import ac.shiro.player.ShiroPlayer

const val NO_MITIGATE_PERMISSION = "shiro.nomitigate"

enum class SkipReason {
  TURNED_OFF,
  EXEMPT,
  CHECKS_DISABLED,
  NO_MITIGATE,
  BEDROCK,
  DISABLED_REGION,
  TOO_FEW_ANSWERS,
}

class MitigationSkip(private val settings: MitigationSettingsSource) {

  fun skipReason(shiroPlayer: ShiroPlayer): SkipReason? {
    val config = settings()
    if (!config.enabled) return SkipReason.TURNED_OFF

    val skip = config.skip

    if (shiroPlayer.exemptManager.isDisabled(shiroPlayer)) return SkipReason.CHECKS_DISABLED
    if (shiroPlayer.exemptManager.isExempt(shiroPlayer)) return SkipReason.EXEMPT
    if (shiroPlayer.exemptManager.isMitigationExempt(shiroPlayer)) return SkipReason.NO_MITIGATE
    if (skip.bedrock && shiroPlayer.isBedrockExempt) return SkipReason.BEDROCK
    if (skip.followAiRegions && shiroPlayer.ai.inDisabledRegion) return SkipReason.DISABLED_REGION
    if (shiroPlayer.mitigation.answers < config.score.minAnswers) return SkipReason.TOO_FEW_ANSWERS

    return null
  }
}
