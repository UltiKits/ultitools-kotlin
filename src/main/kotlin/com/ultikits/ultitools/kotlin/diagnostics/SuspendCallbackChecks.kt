package com.ultikits.ultitools.kotlin.diagnostics

import com.ultikits.ultitools.annotations.Autowired
import com.ultikits.ultitools.annotations.PostConstruct
import com.ultikits.ultitools.annotations.PreDestroy
import com.ultikits.ultitools.annotations.Scheduled
import com.ultikits.ultitools.annotations.command.CmdMapping
import com.ultikits.ultitools.kotlin.KotlinMetadata
import com.ultikits.ultitools.kotlin.checks.KotlinCheckFinding
import java.lang.reflect.Method
import kotlin.reflect.KClass

/**
 * Diagnostics for `suspend` methods the framework invokes reflectively.
 *
 * The framework calls a `@CmdMapping` command body, a `@Scheduled` task, a `@PostConstruct` or
 * `@PreDestroy` callback and an `@Autowired` method with the parameters the declaration names. A
 * Kotlin `suspend` function compiles to a method with a trailing `Continuation`, so the framework
 * sees a parameter it did not expect and never supplies a continuation the function could resume
 * with. The failure is either a load-time signature refusal or a body that never completes; this
 * check turns it into a build- or test-time finding with the Kotlin remedy.
 *
 * `@Transactional` and `@ExceptionCatch` are not listed here: [AopDiagnostics] already refuses a
 * suspend method for those, and reporting it twice would only duplicate a remedy.
 */
object SuspendCallbackChecks {

    private val CALLBACK_ANNOTATIONS: List<Pair<Class<out Annotation>, String>> = listOf(
        CmdMapping::class.java to "@CmdMapping command body",
        Scheduled::class.java to "@Scheduled task",
        PostConstruct::class.java to "@PostConstruct callback",
        PreDestroy::class.java to "@PreDestroy callback",
        Autowired::class.java to "@Autowired method",
    )

    /**
     * Checks one class. A class that is not Kotlin has nothing to prove.
     */
    @JvmStatic
    fun check(type: Class<*>): List<KotlinCheckFinding> {
        if (!KotlinMetadata.isKotlin(type)) {
            return emptyList()
        }
        val findings = mutableListOf<KotlinCheckFinding>()
        for (method in allMethods(type)) {
            if (method.isSynthetic || method.isBridge) {
                continue
            }
            if (!KotlinMetadata.isSuspend(method)) {
                continue
            }
            val roles = CALLBACK_ANNOTATIONS
                .filter { (annotation, _) -> method.isAnnotationPresent(annotation) }
                .map { (_, role) -> role }
            if (roles.isEmpty()) {
                continue
            }
            findings += KotlinCheckFinding(
                KotlinCheckFinding.Kind.SUSPEND_CALLBACK,
                "${method.declaringClass.name}#${method.name}",
                "the method is a suspend function, so the framework cannot invoke it as " +
                    roles.joinToString(" or "),
                "declare it as a normal fun and launch a coroutine from it: the framework calls these " +
                    "methods reflectively and passes no Continuation, so a suspend method would never resume",
            )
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
