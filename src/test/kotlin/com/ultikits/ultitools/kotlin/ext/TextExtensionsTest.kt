package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.text.Arg
import com.ultikits.ultitools.text.Messages
import com.ultikits.ultitools.text.Text
import java.lang.reflect.Proxy
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/** Pair-based message arguments. */
class TextExtensionsTest {

    /** One recorded `Messages.text` call. */
    private data class Recorded(val path: String, val args: List<Arg>)

    /** A messages proxy that records the arguments and returns a marker text. */
    private fun recordingMessages(): Pair<Messages, MutableList<Recorded>> {
        val records = mutableListOf<Recorded>()
        val messages = Proxy.newProxyInstance(
            Messages::class.java.classLoader,
            arrayOf(Messages::class.java),
        ) { proxy, method, args ->
            when (method.name) {
                "text" -> {
                    val path = args!![0] as String
                    val messageArgs = (args[1] as Array<*>).map { it as Arg }
                    records += Recorded(path, messageArgs)
                    Text.plain("ok")
                }
                "toString" -> "MessagesProxy"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args!![0]
                else -> throw UnsupportedOperationException(method.name)
            }
        } as Messages
        return messages to records
    }

    /** Pairs become named arguments with the framework's own kinds. */
    @Test
    fun convertsPairsToArguments() {
        val (messages, records) = recordingMessages()

        messages.text("greeting", "name" to "Steve", "count" to 3)

        assertThat(records).hasSize(1)
        assertThat(records.single().path).isEqualTo("greeting")
        assertThat(records.single().args.map { it.name() }).containsExactly("name", "count")
        assertThat(records.single().args[0]).isInstanceOf(Arg.Unparsed::class.java)
        assertThat((records.single().args[0] as Arg.Unparsed).value()).isEqualTo("Steve")
        assertThat(records.single().args[1]).isInstanceOf(Arg.Numeric::class.java)
        assertThat((records.single().args[1] as Arg.Numeric).value()).isEqualTo(3)
    }

    /** A null value is refused before the framework sees it, naming the argument. */
    @Test
    fun rejectsNullValue() {
        val (messages, records) = recordingMessages()

        assertThatThrownBy { messages.text("greeting", "name" to null) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("name")
        assertThat(records).isEmpty()
    }

    /** The framework's name rule still applies. */
    @Test
    fun rejectsInvalidArgumentName() {
        val (messages, _) = recordingMessages()

        assertThatThrownBy { messages.text("greeting", "Bad Name" to 1) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("Invalid argument name")
    }
}
