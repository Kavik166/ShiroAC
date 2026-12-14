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
package ac.shiro.command.commands.info

import ac.shiro.monitor.core.MonitorSettingsService
import ac.shiro.monitor.hud.MonitorHudService
import ac.shiro.monitor.hud.MonitorOutputRegistry
import ac.shiro.sender.Sender
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.incendo.cloud.CommandManager
import org.incendo.cloud.execution.ExecutionCoordinator
import org.incendo.cloud.internal.CommandRegistrationHandler

class MonitorCommandTreeTest {
  private class TestManager :
    CommandManager<Sender>(
      ExecutionCoordinator.simpleCoordinator(),
      CommandRegistrationHandler.nullCommandRegistrationHandler(),
    ) {
    override fun hasPermission(sender: Sender, permission: String): Boolean = true
  }

  private fun registerAll(): TestManager {
    val manager = TestManager()
    MonitorCommand(
        mockk(relaxed = true),
        mockk(relaxed = true),
        mockk(relaxed = true),
        mockk(relaxed = true),
      )
      .register(manager)
    MonitorSettingsCommand(
        mockk(relaxed = true),
        mockk<MonitorSettingsService>(relaxed = true),
        mockk<MonitorHudService>(relaxed = true),
        mockk<MonitorOutputRegistry>(relaxed = true),
        mockk(relaxed = true),
        mockk(relaxed = true),
      )
      .register(manager)
    MonitorInfoCommand(
        mockk(relaxed = true),
        mockk<MonitorSettingsService>(relaxed = true),
        mockk<MonitorHudService>(relaxed = true),
        mockk<MonitorOutputRegistry>(relaxed = true),
      )
      .register(manager)
    return manager
  }

  private fun chains(manager: TestManager): List<String> =
    manager.commands().map { command ->
      command.components().joinToString(" ") { component -> component.name() }
    }

  @Test
  fun `every monitor command registers without a duplicate chain`() {
    val registered = chains(registerAll())

    assertTrue(registered.isNotEmpty())
    assertEquals(registered.size, registered.toSet().size, "two commands claim the same chain")
  }

  @Test
  fun `the whole documented command surface is present`() {
    val registered = chains(registerAll()).toSet()

    val expected =
      listOf(
        "shiro monitor",
        "shiro monitor target",
        "shiro monitor add target",
        "shiro monitor remove target",
        "shiro monitor clear",
        "shiro monitor auto",
        "shiro monitor all",
        "shiro monitor suspicious",
        "shiro monitor manual",
        "shiro monitor stop",
        "shiro monitor list",
        "shiro monitor reset",
        "shiro monitor settings",
        "shiro monitor help",
        "shiro monitor output",
        "shiro monitor output output",
        "shiro monitor output add output",
        "shiro monitor output remove output",
        "shiro monitor set output output",
        "shiro monitor set chat style",
        "shiro monitor mode mode",
        "shiro monitor set mode mode",
        "shiro monitor theme theme",
        "shiro monitor set theme theme",
        "shiro monitor name mode",
        "shiro monitor set name mode",
        "shiro monitor ping state",
        "shiro monitor set ping state",
        "shiro monitor dmg state",
        "shiro monitor set dmg state",
        "shiro monitor trend state",
        "shiro monitor set trend state",
        "shiro prob",
        "shiro prob target",
      )

    assertTrue(
      expected.all { it in registered },
      "missing: ${expected.filterNot { it in registered }}",
    )
  }
}
