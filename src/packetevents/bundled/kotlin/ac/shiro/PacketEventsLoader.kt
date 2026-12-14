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
package ac.shiro

import com.github.retrooper.packetevents.PacketEvents
import com.github.retrooper.packetevents.PacketEventsAPI
import io.github.retrooper.packetevents.factory.spigot.SpigotPacketEventsBuilder
import java.util.concurrent.ExecutorService
import java.util.concurrent.TimeUnit
import java.util.logging.Level

class PacketEventsLoader(private val plugin: Shiro) {
  fun load() {
    PacketEvents.setAPI(SpigotPacketEventsBuilder.build(plugin))
    PacketEvents.getAPI()
      .settings
      .checkForUpdates(false)
      .bStats(false)
      .debug(false)
      .fullStackTrace(false)
      .kickOnPacketException(false)
      .reEncodeByDefault(false)
    PacketEvents.getAPI().load()
  }

  fun init() {
    PacketEvents.getAPI().init()
  }

  fun shutdown() {
    val api = PacketEvents.getAPI() ?: return
    // Netty threads must be known before uninjecting: they come from the server channels.
    val ioThreads = runCatching { nettyExecutors(api) }.getOrDefault(emptyList())
    runCatching { dropCloseListeners(api) }
    runCatching {
        when {
          api.isInitialized -> api.terminate()
          api.isLoaded && !api.isTerminated -> shutdownLoadedApi(api)
        }
      }
      .onFailure { exception ->
        plugin.logger.log(Level.WARNING, "Failed to shut down PacketEvents cleanly.", exception)
      }
    forgetHandlerClasses(ioThreads)
  }

  /**
   * PacketEvents adds a close listener to every player connection and never removes it, so an
   * unloaded copy stayed in memory until each of those players logged out.
   */
  private fun dropCloseListeners(api: PacketEventsAPI<*>) {
    val own = javaClass.classLoader
    for (user in api.protocolManager.users) {
      val channel = user.channel ?: continue
      runCatching {
        val future =
          channel.javaClass.getMethod("closeFuture").invoke(channel) ?: return@runCatching
        val remove =
          future.javaClass.methods.first { it.name == "removeListener" && it.parameterCount == 1 }
        for (listener in listenersOf(future)) {
          if (listener.javaClass.classLoader === own) remove.invoke(future, listener)
        }
      }
    }
  }

  /** Netty keeps one listener in a field, or several in a DefaultFutureListeners holder. */
  private fun listenersOf(future: Any): List<Any> {
    val out = ArrayList<Any>()
    var type: Class<*>? = future.javaClass
    while (type != null) {
      for (field in type.declaredFields) {
        if (field.name != "listener" && field.name != "listeners") continue
        field.isAccessible = true
        val value = field.get(future) ?: continue
        if (value.javaClass.simpleName == "DefaultFutureListeners") {
          val inner = value.javaClass.getDeclaredField("listeners").apply { isAccessible = true }
          (inner.get(value) as? Array<*>)?.filterNotNullTo(out)
        } else {
          out.add(value)
        }
      }
      type = type.superclass
    }
    return out
  }

  /** Event loops of the server's network threads (vanilla uses one group for accept and IO). */
  private fun nettyExecutors(api: PacketEventsAPI<*>): List<ExecutorService> {
    val injector = api.injector
    val channels =
      injector.javaClass.getField("injectedConnectionChannels").get(injector) as? Collection<*>
        ?: return emptyList()
    val out = LinkedHashSet<ExecutorService>()
    for (channel in channels) {
      channel ?: continue
      val loop = channel.javaClass.getMethod("eventLoop").invoke(channel) ?: continue
      val group = loop.javaClass.getMethod("parent").invoke(loop) as? Iterable<*> ?: continue
      group.filterIsInstanceTo(out)
    }
    // Netty starts loop threads lazily; submitting to an idle one would start a new thread that
    // remembers this plugin, so only loops that already run (and so may hold the cache) are used.
    return out.filter(::isStarted)
  }

  private fun isStarted(executor: ExecutorService): Boolean {
    var type: Class<*>? = executor.javaClass
    while (type != null) {
      val field =
        type.declaredFields.firstOrNull { it.name == "thread" && it.type == Thread::class.java }
      if (field != null) {
        field.isAccessible = true
        return field.get(executor) != null
      }
      type = type.superclass
    }
    return false
  }

  /**
   * Netty caches handler classes per thread (InternalThreadLocalMap.typeParameterMatcherFindCache).
   * The bundled PacketEvents handlers end up there on the server thread and on every network
   * thread, and that cache kept each unloaded copy of Shiro in memory after `plugman
   * unload`/`reload`.
   */
  private fun forgetHandlerClasses(ioThreads: List<ExecutorService>) {
    val purge =
      runCatching { HandlerCachePurge(javaClass.classLoader) }
        .onFailure { plugin.logger.log(Level.FINE, "Netty cache cleanup unavailable", it) }
        .getOrNull() ?: return
    purge.run()
    val pending = ioThreads.mapNotNull { runCatching { it.submit(purge) }.getOrNull() }
    for (task in pending) {
      runCatching { task.get(PURGE_WAIT_MS, TimeUnit.MILLISECONDS) }
    }
  }

  /** Only JDK and reflection inside, so it still runs while the plugin's class loader closes. */
  private class HandlerCachePurge(private val own: ClassLoader) : Runnable {
    private val mapClass = Class.forName("io.netty.util.internal.InternalThreadLocalMap")
    private val getIfSet = mapClass.getMethod("getIfSet")
    private val findCache = mapClass.getMethod("typeParameterMatcherFindCache")

    override fun run() {
      try {
        val map = getIfSet.invoke(null) ?: return
        val cache = findCache.invoke(map) as? MutableMap<*, *> ?: return
        cache.keys.removeIf { (it as? Class<*>)?.classLoader === own }
      } catch (_: ReflectiveOperationException) {
        // a different Netty version: nothing to clean
      }
    }
  }

  private companion object {
    const val PURGE_WAIT_MS = 1_000L
  }

  private fun shutdownLoadedApi(api: PacketEventsAPI<*>) {
    api.injector.uninject()
    api.eventManager.unregisterAllListeners()
  }
}
