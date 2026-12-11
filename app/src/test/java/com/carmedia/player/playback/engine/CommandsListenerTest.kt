package com.carmedia.player.playback.engine

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy

/**
 * Regression (2026-12-12): a `Player.Listener by delegate` wrapper compiled to a class that only
 * had onAvailableCommandsChanged — Kotlin does not delegate Java default methods — so the session
 * stopped seeing position/state/track events. Every listener method must reach the delegate.
 */
class CommandsListenerTest {

    @Test
    fun everyListenerMethodIsForwarded() {
        val received = mutableListOf<String>()
        val delegate = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Player.Listener::class.java)) { _, m, _ ->
            if (m.declaringClass == Player.Listener::class.java) received += m.signature()
            null
        } as Player.Listener
        val ours = Player.Commands.EMPTY
        val wrapper = CommandsListener(delegate) { ours }

        val methods = Player.Listener::class.java.methods.filter { !Modifier.isStatic(it.modifiers) }
        for (m in methods) m.invoke(wrapper, *m.parameterTypes.map(::dummy).toTypedArray())

        assertEquals(methods.map { it.signature() }.sorted(), received.sorted())
    }

    @Test
    fun availableCommandsAreReplacedByTheQueues() {
        var got: Player.Commands? = null
        val delegate = object : Player.Listener {
            override fun onAvailableCommandsChanged(availableCommands: Player.Commands) { got = availableCommands }
        }
        // Distinct instances (Commands.Builder needs android.util on the JVM): identity is what counts.
        val ours = allocate.invoke(unsafe, Player.Commands::class.java) as Player.Commands
        CommandsListener(delegate) { ours }.onAvailableCommandsChanged(Player.Commands.EMPTY)
        assertSame(ours, got)
    }

    private fun Method.signature() = name + parameterTypes.joinToString(",", "(", ")") { it.simpleName }

    private fun dummy(type: Class<*>): Any? = when {
        type == Boolean::class.javaPrimitiveType -> false
        type == Int::class.javaPrimitiveType -> 0
        type == Long::class.javaPrimitiveType -> 0L
        type == Float::class.javaPrimitiveType -> 0f
        type == List::class.java -> emptyList<Any>()
        Modifier.isAbstract(type.modifiers) && !type.isInterface ->
            type.fields.first { Modifier.isStatic(it.modifiers) && type.isAssignableFrom(it.type) }.get(null) // e.g. Timeline.EMPTY
        type.isInterface -> Proxy.newProxyInstance(javaClass.classLoader, arrayOf(type)) { _, _, _ -> null }
        else -> allocate.invoke(unsafe, type) // no constructor run: the values are only passed through
    }

    // sun.misc.Unsafe via reflection: unit tests compile against android.jar, which does not have it.
    private val unsafeClass = Class.forName("sun.misc.Unsafe")
    private val unsafe = unsafeClass.getDeclaredField("theUnsafe").apply { isAccessible = true }.get(null)
    private val allocate = unsafeClass.getMethod("allocateInstance", Class::class.java)
}
