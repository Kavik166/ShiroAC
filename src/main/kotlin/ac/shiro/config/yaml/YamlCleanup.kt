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
package ac.shiro.config.yaml

import org.spongepowered.configurate.ConfigurationNode
import org.spongepowered.configurate.yaml.YamlConfigurationLoader

/*
 * configurate keeps one snakeyaml instance per thread in a ThreadLocal it never clears. Those
 * leftover values sit in the server thread (and async workers) and kept every unloaded copy of
 * Shiro in memory after `plugman unload`/`reload`. These wrappers drop it after each use.
 */
private val yamlHolder =
  runCatching {
      YamlConfigurationLoader::class.java.getDeclaredField("yaml").apply { isAccessible = true }
    }
    .getOrNull()

private fun YamlConfigurationLoader.forgetThreadYaml() {
  runCatching { (yamlHolder?.get(this) as? ThreadLocal<*>)?.remove() }
}

fun YamlConfigurationLoader.loadClean(): org.spongepowered.configurate.CommentedConfigurationNode =
  try {
    load()
  } finally {
    forgetThreadYaml()
  }

fun YamlConfigurationLoader.saveClean(node: ConfigurationNode) {
  try {
    save(node)
  } finally {
    forgetThreadYaml()
  }
}
