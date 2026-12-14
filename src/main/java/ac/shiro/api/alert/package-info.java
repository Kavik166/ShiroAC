/**
 * Staff alerts: subscriptions to alert channels and alerts sent by plugins.
 *
 * <p>The entry point is {@link ac.shiro.api.alert.AlertService}, obtained from {@link
 * ac.shiro.api.Shiro#alerts()}. Alerts about to be delivered are observable through {@link
 * ac.shiro.api.event.alert.AlertEvent}.
 *
 * @since 2.1.0
 */
@NullMarked
package ac.shiro.api.alert;

import org.jspecify.annotations.NullMarked;
