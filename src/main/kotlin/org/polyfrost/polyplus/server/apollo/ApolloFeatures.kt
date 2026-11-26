package org.polyfrost.polyplus.server.apollo

import org.apache.logging.log4j.LogManager
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.reflect.KClass

/**
 * Routes decoded [ApolloMessage]s to the feature that shows them. Features register a handler per message class
 * (several may share one) and a reset that runs when the session ends, so nothing a server set carries over to the next one.
 */
object ApolloFeatures {
    private val LOGGER = LogManager.getLogger("PolyPlus/Apollo")
    private val handlers = ConcurrentHashMap<KClass<*>, CopyOnWriteArrayList<(ApolloMessage) -> Unit>>()
    private val resets = CopyOnWriteArrayList<Runnable>()
    private val unhandledLogged = ConcurrentHashMap.newKeySet<KClass<*>>()

    @Suppress("UNCHECKED_CAST")
    fun <T : ApolloMessage> on(type: KClass<T>, handler: (T) -> Unit) {
        handlers.computeIfAbsent(type) { CopyOnWriteArrayList() } += handler as (ApolloMessage) -> Unit
    }

    inline fun <reified T : ApolloMessage> on(noinline handler: (T) -> Unit) = on(T::class, handler)

    fun onReset(reset: Runnable) {
        resets += reset
    }

    fun handle(message: ApolloMessage) {
        val handlers = handlers[message::class]
        if (handlers.isNullOrEmpty()) {
            if (unhandledLogged.add(message::class)) LOGGER.debug("No feature handles Apollo {}", message::class.qualifiedName)
            return
        }
        for (handler in handlers) runCatching { handler(message) }.onFailure { LOGGER.error("Apollo {} failed", message::class.simpleName, it) }
    }

    fun reset() {
        for (reset in resets) runCatching { reset.run() }.onFailure { LOGGER.error("Apollo reset failed", it) }
    }
}
