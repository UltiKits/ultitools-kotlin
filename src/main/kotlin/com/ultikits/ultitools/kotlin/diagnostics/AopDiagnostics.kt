package com.ultikits.ultitools.kotlin.diagnostics

import com.ultikits.ultitools.annotations.ExceptionCatch
import com.ultikits.ultitools.annotations.Transactional
import com.ultikits.ultitools.kotlin.KotlinMetadata
import com.ultikits.ultitools.kotlin.checks.KotlinCheckFinding
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import kotlin.reflect.KClass

/**
 * Diagnostics for Kotlin classes that ask the framework for AOP advice.
 *
 * Kotlin classes and methods are final by default, so a `@Transactional` or `@ExceptionCatch`
 * declaration that looks correct in Kotlin cannot be proxied by the framework's inheritance-based
 * AOP. A `suspend` function is additionally unresumable by an interceptor. The core reports both
 * cases in its own wording; this library reports them with the Kotlin remedy (`open class`,
 * `open fun` or the `all-open` compiler plugin) so a module author knows what to write.
 *
 * The all-open recipe for Maven is in `docs/USAGE.md` under "Build setup: all-open"; with it
 * applied the compiled class and method are no longer final, and this check passes without an
 * `open` keyword in the source.
 *
 * These findings are advisory: the library does not change how the framework proxies a class.
 */
object AopDiagnostics {

    private val AOP_ANNOTATIONS = listOf(Transactional::class.java, ExceptionCatch::class.java)

    /**
     * Checks one class.
     */
    @JvmStatic
    fun check(type: Class<*>): List<KotlinCheckFinding> {
        if (!KotlinMetadata.isKotlin(type)) {
            return emptyList()
        }
        val annotatedMethods = allMethods(type).filter { method ->
            AOP_ANNOTATIONS.any { annotation -> method.isAnnotationPresent(annotation) }
        }
        val classLevel = AOP_ANNOTATIONS.any { annotation -> type.isAnnotationPresent(annotation) }
        if (!classLevel && annotatedMethods.isEmpty()) {
            return emptyList()
        }

        val findings = mutableListOf<KotlinCheckFinding>()
        if (Modifier.isFinal(type.modifiers)) {
            findings += KotlinCheckFinding(
                KotlinCheckFinding.Kind.FINAL_CLASS,
                type.name,
                "the class is a Kotlin class, and Kotlin classes are final by default, so no proxy can be generated",
                "declare it 'open class ${type.simpleName}', or apply the Kotlin all-open compiler plugin with " +
                    "this framework's AOP annotations as marker annotations (see docs/USAGE.md, " +
                    "\"Build setup: all-open\")",
            )
        }
        for (method in annotatedMethods) {
            val location = "${method.declaringClass.name}#${method.name}"
            if (KotlinMetadata.isSuspend(method)) {
                findings += KotlinCheckFinding(
                    KotlinCheckFinding.Kind.SUSPEND_METHOD,
                    location,
                    "the method is a suspend function, so an inheritance-based interceptor cannot advise it",
                    "make the method non-suspend, or move the transactional or exception-handled work into a " +
                        "regular method the coroutine calls",
                )
            } else if (Modifier.isFinal(method.modifiers)) {
                findings += KotlinCheckFinding(
                    KotlinCheckFinding.Kind.FINAL_METHOD,
                    location,
                    "the method is final (Kotlin's default), so a proxy cannot override it",
                    "declare it 'open fun' (or make the enclosing class open)",
                )
            }
        }
        return findings
    }

    /**
     * Kotlin-first overload of [check].
     */
    fun check(type: KClass<*>): List<KotlinCheckFinding> = check(type.java)

    /**
     * Checks every class in [types], preserving input order.
     */
    fun check(vararg types: KClass<*>): List<KotlinCheckFinding> = types.flatMap { check(it) }

    /**
     * Checks every class in [types], preserving input order.
     */
    @JvmStatic
    fun check(types: Iterable<Class<*>>): List<KotlinCheckFinding> = types.flatMap(::check)

    private fun allMethods(type: Class<*>): List<Method> {
        val methods = mutableListOf<Method>()
        var current: Class<*>? = type
        while (current != null && current != Any::class.java) {
            methods += current.declaredMethods
            current = current.superclass
        }
        return methods
    }
}
