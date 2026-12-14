package io.github.retrooper.packetevents.bstats.bukkit

import io.github.retrooper.packetevents.bstats.charts.CustomChart
import org.bukkit.plugin.Plugin

/**
 * Replaces the bStats client bundled inside PacketEvents (it ignores the bStats setting).
 *
 * The original starts a "bStats-Metrics" thread that is never stopped, so every `plugman
 * unload`/`reload` left a whole copy of Shiro in memory. This one does nothing.
 */
@Suppress("UNUSED_PARAMETER", "unused")
class Metrics(plugin: Plugin, serviceId: Int) {
  fun addCustomChart(chart: CustomChart) {}

  fun shutdown() {}
}
