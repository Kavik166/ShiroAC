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
package ac.shiro.alert

import ac.shiro.utils.Message

enum class AlertType(
  val permission: String,
  val enabledMessage: Message,
  val disabledMessage: Message,
) {
  REGULAR("shiro.alerts", Message.ALERTS_ENABLED, Message.ALERTS_DISABLED),
  BRAND("shiro.brand", Message.BRAND_ALERTS_ENABLED, Message.BRAND_ALERTS_DISABLED),
  SUSPICIOUS(
    "shiro.suspicious.alerts",
    Message.SUSPICIOUS_ALERTS_ENABLED,
    Message.SUSPICIOUS_ALERTS_DISABLED,
  ),
  MITIGATION(
    "shiro.mitigations.alerts",
    Message.MITIGATION_ALERTS_ENABLED,
    Message.MITIGATION_ALERTS_DISABLED,
  ),
  CUSTOM("shiro.alerts.custom", Message.ALERTS_ENABLED, Message.ALERTS_DISABLED);

  val api: ac.shiro.api.alert.AlertType
    get() =
      when (this) {
        REGULAR -> ac.shiro.api.alert.AlertType.FLAG
        BRAND -> ac.shiro.api.alert.AlertType.BRAND
        SUSPICIOUS -> ac.shiro.api.alert.AlertType.SUSPICIOUS
        MITIGATION -> ac.shiro.api.alert.AlertType.MITIGATION
        CUSTOM -> ac.shiro.api.alert.AlertType.CUSTOM
      }

  companion object {
    fun of(api: ac.shiro.api.alert.AlertType): AlertType = entries.first { it.api == api }
  }
}
