/*
 * This file is part of Shiro, a modified version of Shard (https://github.com/KaelusAI/Shard).
 * Copyright (C) 2026 Shiro contributors
 *
 * Shiro is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Shiro is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package ac.shiro.ai.stream

import ac.shiro.Shiro
import ac.shiro.config.Backoff
import ac.shiro.config.LocalAiSettings
import ac.shiro.config.ProfileStore
import ac.shiro.data.TickBuffer
import ac.shiro.data.TickData
import ac.shiro.http.Json
import ac.shiro.http.ShiroHttp
import ac.shiro.server.AIServer
import ac.shiro.server.ApiCooldown
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executor
import java.util.logging.Logger
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.bukkit.plugin.PluginDescriptionFile
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/**
 * The plugin's real streaming code against a running Shiro backend.
 *
 * Skipped unless SHIRO_BACKEND_URL (e.g. http://127.0.0.1:8000/v2/inference), SHIRO_BACKEND_KEY and
 * SHIRO_FIXTURE (shiro-backend/tests/vectors/plugin_fixture.json) are set. The fixture holds the
 * official shard-2-nano test recordings and the reference probability for every window.
 */
class ShiroBackendIntegrationTest {
  @TempDir lateinit var dir: Path

  @Test
  @Suppress("LongMethod")
  fun `real stream code gets reference probabilities from the backend`() {
    val url = System.getenv("SHIRO_BACKEND_URL").orEmpty()
    val key = System.getenv("SHIRO_BACKEND_KEY").orEmpty()
    val fixturePath = System.getenv("SHIRO_FIXTURE").orEmpty()
    assumeTrue(url.isNotBlank() && key.isNotBlank() && fixturePath.isNotBlank())
    val fixture = Json.mapper.readTree(Path.of(fixturePath).toFile())

    val logger = Logger.getLogger("ShiroBackendIntegrationTest")
    val plugin = mockk<Shiro>(relaxed = true)
    every { plugin.description } returns PluginDescriptionFile("Shiro", "1.0.0", "ac.shiro.Shiro")
    val http = ShiroHttp(plugin)
    var clockMs = 0L
    val clock = { clockMs }
    val cooldown = ApiCooldown(Backoff.DEFAULT, clock)
    for (gzip in listOf(true, false)) {
      val server = AIServer(http, url, key, cooldown, "integration-test", gzip)
      val store =
        ProfileStore(
          logger,
          Files.createTempFile(dir, "profile", ".json"),
          { LocalAiSettings(true, emptyMap()) },
          Executor(Runnable::run),
        )
      val transport =
        StreamTransport(
          sender = server::sendStream,
          profiles = { store.current },
          profileFor = store::recent,
          onProfile = { node, crc -> store.accept(node, crc) },
          onManifestRequired = {},
          backingOff = { false },
          clock = clock,
          maxBatch = 4,
        )
      transport.probe(ChunkWriter.probe()).get()
      val profile = assertNotNull(store.current, "the plugin rejected the backend's profile")
      assertEquals("nano", profile.primary.id)

      val verdicts = mutableListOf<Pair<Long, Double>>()
      val others = mutableListOf<Pair<String, Double>>()
      val buffer = TickBuffer(600)
      val stream =
        InferenceStream(
          buffer = { buffer },
          profiles = { store.current },
          service = transport,
          verdicts = Executor(Runnable::run),
          sink = { _, model, end, scores ->
            synchronized(verdicts) {
              // nano is checked against the reference; any extra (shadow) model only for range
              if (model.id == "nano") verdicts += end to scores.single()
              else others += model.id to scores.single()
            }
          },
          clock = clock,
        )
      val rows = fixture.path("rows")
      val n = rows.path("yaw").size()
      for (i in 0 until n) {
        clockMs += TICK_MS
        val seqId = rows.path("sequence_id")[i].asInt(0)
        val attack = rows.path("attack_this_tick")[i].asInt(0) != 0
        buffer.captureRaw {
          it.sequenceId = seqId
          it.tickIndex = rows.path("tick_index")[i].asLong(0)
          it.yaw = rows.path("yaw")[i].asDouble(0.0).toFloat()
          it.pitch = rows.path("pitch")[i].asDouble(0.0).toFloat()
          it.attackThisTick = attack
          it.ticksSinceAttack = rows.path("ticks_since_attack")[i].asInt(0)
          it.teleportTick = rows.path("teleport_tick")[i].asInt(0) != 0
        }
        stream.onRow(
          buffer.currentSeq(),
          seqId,
          if (attack) TickData.START_MELEE_PLAYER else null,
          null,
        )
        buffer.advance()
        settle(transport)
      }
      settle(transport)

      val expected = fixture.path("expected")
      val tolerance = fixture.path("tolerance").asDouble(1e-5)
      assertTrue(verdicts.size >= MIN_VERDICTS, "only ${verdicts.size} verdicts (gzip=$gzip)")
      assertEquals(
        verdicts.size,
        verdicts.map { it.first }.toSet().size,
        "a window was scored twice",
      )
      for ((end, p) in verdicts) {
        val want = expected.path(end.toString())
        assertTrue(want.isNumber, "the backend scored row $end, which ends no valid window")
        assertTrue(
          abs(p - want.asDouble(0.0)) <= tolerance,
          "row $end: backend $p, reference ${want.asDouble(0.0)} (gzip=$gzip)",
        )
      }
      assertEquals(0L, stream.counters.entryErrors.get(), "entry errors")
      assertTrue(others.all { it.second in 0.0..1.0 }, "a shadow model scored outside 0..1")
      if (profile.active.size > 1) assertTrue(others.isNotEmpty(), "the second model never scored")
      transport.stop()
    }
  }

  private fun settle(transport: StreamTransport) {
    val deadline = System.nanoTime() + SETTLE_TIMEOUT_NS
    while (System.nanoTime() < deadline) {
      transport.drain()
      if (transport.queued == 0 && transport.concurrentRequests == 0) return
      Thread.sleep(2)
    }
    error("requests did not settle")
  }

  private companion object {
    const val TICK_MS = 50L
    const val MIN_VERDICTS = 10
    const val SETTLE_TIMEOUT_NS = 10_000_000_000L
  }
}
