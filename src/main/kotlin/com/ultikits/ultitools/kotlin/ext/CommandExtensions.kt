package com.ultikits.ultitools.kotlin.ext

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.ultikits.ultitools.abstracts.command.CommandContext
import com.ultikits.ultitools.command.BrigadierCommand
import com.ultikits.ultitools.text.Messages
import io.papermc.paper.command.brigadier.CommandSourceStack
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

/**
 * Kotlin helpers for framework commands.
 *
 * The annotation-based command model stays the same; these helpers remove the casts and the
 * `player == null` checks from a command body:
 *
 * ```kotlin
 * @CmdMapping(format = "backpack <name>")
 * fun open(@CmdParam("name") name: String, context: CommandContext) {
 *     val player = context.requirePlayer()
 *     context.reply(messages, "backpack.opened", "name" to name)
 * }
 * ```
 */

/**
 * The parsed command parameter [name] as [T].
 *
 * @throws IllegalArgumentException when the parameter is missing or has another type
 */
inline fun <reified T> CommandContext.param(name: String): T {
    val value = getParam(name)
        ?: throw IllegalArgumentException("Command parameter '$name' is missing")
    return value as? T
        ?: throw IllegalArgumentException(
            "Command parameter '$name' is ${value::class.java.name}, not ${T::class.java.name}",
        )
}

/**
 * The parsed command parameter [name], or `null` when it is missing.
 */
fun CommandContext.paramOrNull(name: String): Any? = getParam(name)

/**
 * The sending player, or `null` when the command came from the console or a command block.
 */
fun CommandContext.playerOrNull(): Player? = if (isPlayer) player else null

/**
 * The sending player.
 *
 * @throws IllegalStateException when the command came from the console or a command block
 */
fun CommandContext.requirePlayer(): Player =
    playerOrNull() ?: throw IllegalStateException("This command must be run by a player")

/**
 * Sends the message at [path] with the named [first] and [rest] arguments to this sender.
 */
fun CommandSender.reply(
    messages: Messages,
    path: String,
    first: Pair<String, Any?>,
    vararg rest: Pair<String, Any?>,
) {
    messages.send(this, messages.text(path, first, *rest))
}

/**
 * Sends the message at [path] to the command's sender.
 */
fun CommandContext.reply(
    messages: Messages,
    path: String,
    first: Pair<String, Any?>,
    vararg rest: Pair<String, Any?>,
) {
    sender.reply(messages, path, first, *rest)
}

/**
 * A [BrigadierCommand] whose tree is built from [block].
 *
 * Register the returned object as a container bean, for example from a `@Bean` method:
 *
 * ```kotlin
 * @Bean
 * fun backpack(): BrigadierCommand = brigadierCommand("backpack", aliases = listOf("bp")) {
 *     executes { context -> ...; 1 }
 * }
 * ```
 *
 * @param label the root literal, in lower case
 * @param aliases additional root literals
 * @param description the help text
 * @param block configures the root node
 */
fun brigadierCommand(
    label: String,
    aliases: Collection<String> = emptyList(),
    description: String? = null,
    block: LiteralArgumentBuilder<CommandSourceStack>.() -> Unit,
): BrigadierCommand {
    val node = LiteralArgumentBuilder.literal<CommandSourceStack>(label).apply(block).build()
    return object : BrigadierCommand {
        override fun node() = node
        override fun aliases(): Collection<String> = aliases
        override fun description(): String? = description
    }
}
