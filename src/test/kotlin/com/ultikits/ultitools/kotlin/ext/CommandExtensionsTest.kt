package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.abstracts.command.CommandContext
import com.ultikits.ultitools.text.Arg
import com.ultikits.ultitools.text.Messages
import com.ultikits.ultitools.text.Text
import java.lang.reflect.Proxy
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock

/** Kotlin helpers for command bodies and programmatic Brigadier commands. */
class CommandExtensionsTest {

    /** A messages proxy that records the text arguments and the sent texts. */
    private class RecordingMessages {
        val textArguments = mutableListOf<List<Arg>>()
        val sent = mutableListOf<Text>()

        val messages: Messages = Proxy.newProxyInstance(
            Messages::class.java.classLoader,
            arrayOf(Messages::class.java),
        ) { proxy, method, args ->
            when (method.name) {
                "text" -> {
                    textArguments += (args!![1] as Array<*>).map { it as Arg }
                    Text.plain("ok")
                }
                "send" -> {
                    sent += args!![1] as Text
                    null
                }
                "toString" -> "MessagesProxy"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args!![0]
                else -> throw UnsupportedOperationException(method.name)
            }
        } as Messages
    }

    /** Parsed parameters are read through the reified typed helper. */
    @Test
    fun readsTypedParameters() {
        val context = CommandContext.builder()
            .sender(mock(CommandSender::class.java))
            .parsedParams(mapOf("name" to "Steve", "count" to 3))
            .build()

        assertThat(context.param<String>("name")).isEqualTo("Steve")
        assertThat(context.param<Int>("count")).isEqualTo(3)
        assertThat(context.paramOrNull("name")).isEqualTo("Steve")
        assertThat(context.paramOrNull("missing")).isNull()
    }

    /** A missing or mismatched parameter names the parameter and the type. */
    @Test
    fun reportsBadParameters() {
        val context = CommandContext.builder()
            .sender(mock(CommandSender::class.java))
            .parsedParams(mapOf("name" to "Steve"))
            .build()

        assertThatThrownBy { context.param<String>("missing") }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("missing")

        assertThatThrownBy { context.param<Int>("name") }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("name")
            .hasMessageContaining("Int")
    }

    /** Player access is nullable for console commands and strict on demand. */
    @Test
    fun resolvesPlayerSender() {
        val player = mock(Player::class.java)
        val playerContext = CommandContext.builder().sender(player).build()
        val consoleContext = CommandContext.builder().sender(mock(CommandSender::class.java)).build()

        assertThat(playerContext.playerOrNull()).isSameAs(player)
        assertThat(playerContext.requirePlayer()).isSameAs(player)
        assertThat(consoleContext.playerOrNull()).isNull()
        assertThatThrownBy { consoleContext.requirePlayer() }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("player")
    }

    /** A reply resolves the message path and the named arguments for the sender. */
    @Test
    fun repliesWithNamedArguments() {
        val recorder = RecordingMessages()
        val sender = mock(CommandSender::class.java)

        sender.reply(recorder.messages, "greeting", "name" to "Steve")

        assertThat(recorder.sent).hasSize(1)
        assertThat(recorder.textArguments.single().map { it.name() }).containsExactly("name")
        assertThat(recorder.textArguments.single().single()).isInstanceOf(Arg.Unparsed::class.java)
    }

    /** The command context overload replies through its sender. */
    @Test
    fun commandContextReplies() {
        val recorder = RecordingMessages()
        val context = CommandContext.builder()
            .sender(mock(CommandSender::class.java))
            .build()

        context.reply(recorder.messages, "greeting", "name" to "Steve")

        assertThat(recorder.sent).hasSize(1)
    }

    /** A lambda builds a Brigadier root with its aliases and description. */
    @Test
    fun buildsBrigadierCommand() {
        val command = brigadierCommand(
            label = "backpack",
            aliases = listOf("bp"),
            description = "Open the backpack",
        ) {
            executes { 1 }
        }

        assertThat(command.node().literal).isEqualTo("backpack")
        assertThat(command.aliases()).containsExactly("bp")
        assertThat(command.description()).isEqualTo("Open the backpack")
    }
}
