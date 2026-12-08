package com.ultikits.ultitools.kotlin.checks

/**
 * One Kotlin-shape problem found by a check.
 *
 * [location] is a fully qualified class or `class#member` name, [message] says what is wrong, and
 * [remedy] says what to change. Callers decide whether a finding fails a build, a module load or a
 * test; `requireValid` turns a list of findings into one exception.
 */
data class KotlinCheckFinding(
    val kind: Kind,
    val location: String,
    val message: String,
    val remedy: String,
) {
    enum class Kind {
        OBJECT_ENTITY,
        UNSUPPORTED_OBJECT,
        IMMUTABLE_COLUMN,
        DELEGATED_PROPERTY,
        MISSING_NO_ARG_CONSTRUCTOR,
        FINAL_CLASS,
        FINAL_METHOD,
        SUSPEND_METHOD,
        SUSPEND_CALLBACK,
    }

    /** One-line rendering used in exception messages and logs. */
    fun render(): String = "$location: $message $remedy"
}

/**
 * Turns findings into a readable refusal, or returns normally when there are none.
 */
internal fun requireNoFindings(findings: List<KotlinCheckFinding>, subject: String) {
    if (findings.isEmpty()) {
        return
    }
    throw IllegalStateException(
        buildString {
            append(subject).append(" has unsupported Kotlin shapes:\n")
            findings.forEach { append("  - ").append(it.render()).append('\n') }
        }.trimEnd(),
    )
}
