/**
 * Public API of the Shiro anticheat.
 *
 * <p>The entry point is {@link ac.shiro.api.ShiroProvider#get()}, which returns the {@link
 * ac.shiro.api.Shiro} root. The root hands out one service per area (players, detection,
 * punishments, mitigation, exemptions, alerts, history, network) and the {@link
 * ac.shiro.api.event.EventBus}. Types in this package are shared by those services. Every type is
 * null-marked, so a value is non-null unless annotated {@code @Nullable}.
 *
 * @since 2.1.0
 */
@NullMarked
package ac.shiro.api;

import org.jspecify.annotations.NullMarked;
