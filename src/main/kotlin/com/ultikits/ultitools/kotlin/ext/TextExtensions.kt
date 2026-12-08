package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.text.Arg
import com.ultikits.ultitools.text.Messages
import com.ultikits.ultitools.text.Text

/**
 * A deferred message whose arguments read as a list of `name to value` pairs:
 *
 * ```kotlin
 * val greeting = messages.text("greeting", "player" to player.name, "count" to count)
 * ```
 *
 * Shorthand for `messages.text(path, Arg.of(name, value), ...)`. The argument name rules are the
 * framework's (`[a-z0-9_-]+`), and a `null` value is refused with a message that names the
 * argument instead of failing later while rendering.
 *
 * The first pair is required so that this overload never collides with the zero-argument
 * `Messages.text(String, Arg...)` call; pass another pair afterwards when there are more.
 *
 * @param path the namespace-relative message path
 * @param first the first named argument
 * @param rest the remaining named arguments
 * @throws IllegalArgumentException when a name is invalid or a value is `null`
 */
fun Messages.text(
    path: String,
    first: Pair<String, Any?>,
    vararg rest: Pair<String, Any?>,
): Text {
    val args = ArrayList<Arg>(rest.size + 1)
    args += argOf(first)
    for (pair in rest) {
        args += argOf(pair)
    }
    return text(path, *args.toTypedArray())
}

private fun argOf(pair: Pair<String, Any?>): Arg {
    val value = pair.second ?: throw IllegalArgumentException(
        "Message argument '${pair.first}' has a null value; use an empty string or a non-null value",
    )
    return Arg.of(pair.first, value)
}
