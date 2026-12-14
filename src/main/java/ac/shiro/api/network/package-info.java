/**
 * State shared between Shiro servers over Redis, such as suspicious players published by other
 * servers.
 *
 * <p>The entry point is {@link ac.shiro.api.network.NetworkService}, obtained from {@link
 * ac.shiro.api.Shiro#network()}.
 *
 * @since 2.1.0
 */
@NullMarked
package ac.shiro.api.network;

import org.jspecify.annotations.NullMarked;
