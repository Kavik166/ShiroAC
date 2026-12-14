/*
 * This file is part of ShardAPI, licensed under the Apache License 2.0.
 *
 *  Copyright (c) 2026 KaelusAI
 *  Copyright (c) contributors
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package ac.shiro.api;

import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Looks up the running Shiro in the Bukkit services manager.
 *
 * <p>Shiro registers its {@link Shiro} instance when it enables and unregisters it when it
 * disables.
 *
 * @see Shiro
 * @since 2.1.0
 */
public final class ShiroProvider {
  private ShiroProvider() {
    throw new AssertionError();
  }

  /**
   * Returns the running Shiro.
   *
   * <p>Call from {@code onEnable} or later, with Shiro listed in {@code depend} or {@code
   * softdepend}.
   *
   * @return the registered Shiro instance
   * @throws IllegalStateException if no Shiro is registered. The message names the cause: ShiroAPI
   *     shaded into the calling plugin, Shiro not installed, or Shiro not enabled yet.
   */
  public static Shiro get() {
    return find().orElseThrow(() -> new IllegalStateException(diagnose()));
  }

  /**
   * Returns the running Shiro if one is registered.
   *
   * @return the registered Shiro instance, or an empty {@link Optional} if Shiro is not installed,
   *     not enabled yet or already disabled
   */
  public static Optional<Shiro> find() {
    RegisteredServiceProvider<Shiro> registration =
        Bukkit.getServicesManager().getRegistration(Shiro.class);
    return registration == null ? Optional.empty() : Optional.of(registration.getProvider());
  }

  private static String diagnose() {
    for (Class<?> service : Bukkit.getServicesManager().getKnownServices()) {
      if (service.getName().equals(Shiro.class.getName()) && service != Shiro.class) {
        String jar = Shiro.class.getProtectionDomain().getCodeSource().getLocation().toString();
        return "ShiroAPI is shaded into " + jar + "; depend on it compileOnly";
      }
    }
    Plugin plugin = Bukkit.getPluginManager().getPlugin("Shiro");
    if (plugin == null) {
      return "Shiro is not installed";
    }
    return "Shiro is not enabled yet: add depend/softdepend and call from onEnable, not from a"
        + " constructor or onLoad";
  }
}
