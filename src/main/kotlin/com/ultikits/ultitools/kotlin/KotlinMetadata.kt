package com.ultikits.ultitools.kotlin

import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/**
 * Structural Kotlin facts the UltiTools runtime and the checks in this library need.
 *
 * These are read from `java.lang.reflect` and from the Kotlin metadata annotation that the compiler
 * adds to every declaration, so no agent or compiler plugin is involved. The library is written in
 * Kotlin and always has `kotlin-stdlib` on its own class path, unlike the framework core.
 */
object KotlinMetadata {

    private const val DEFAULT_ARGUMENT_MARKER = "kotlin.jvm.internal.DefaultConstructorMarker"
    private const val CONTINUATION = "kotlin.coroutines.Continuation"
    private const val DELEGATE_SUFFIX = "\$delegate"

    /**
     * Whether [type] was compiled by the Kotlin compiler.
     */
    @JvmStatic
    fun isKotlin(type: Class<*>): Boolean = type.isAnnotationPresent(Metadata::class.java)

    /**
     * Whether [type] is an `object` declaration.
     *
     * Requires Kotlin metadata and checks the published `INSTANCE` field structurally without
     * reading it, so asking the question never initializes the class. A Java class that happens to
     * expose a static `INSTANCE` field is not a Kotlin object. Use [objectInstance] when the
     * instance itself is needed.
     */
    @JvmStatic
    fun isObject(type: Class<*>): Boolean {
        if (!isKotlin(type)) {
            return false
        }
        return try {
            val field = type.getDeclaredField("INSTANCE")
            Modifier.isStatic(field.modifiers) && Modifier.isFinal(field.modifiers) &&
                type.isAssignableFrom(field.type)
        } catch (_: NoSuchFieldException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * The singleton instance of an `object` declaration, or `null` when [type] is not one.
     *
     * `INSTANCE` is public on every Kotlin object, so this reads it without changing visibility.
     */
    @JvmStatic
    fun objectInstance(type: Class<*>): Any? {
        if (!isObject(type)) {
            return null
        }
        return try {
            val field = type.getDeclaredField("INSTANCE")
            if (!Modifier.isStatic(field.modifiers) || !Modifier.isFinal(field.modifiers)
                || !type.isAssignableFrom(field.type)
            ) {
                return null
            }
            field.get(null)
        } catch (_: NoSuchFieldException) {
            null
        } catch (_: IllegalAccessException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    /**
     * Whether [constructor] is the synthetic bridge Kotlin emits for default arguments.
     *
     * The bridge carries a trailing `DefaultConstructorMarker` parameter. Checking the parameter
     * type, rather than only `isSynthetic()`, also recognises the bridge on an AOP-generated
     * subclass, whose constructor may not carry the synthetic flag.
     */
    @JvmStatic
    fun isDefaultArgumentBridge(constructor: Constructor<*>): Boolean {
        if (constructor.isSynthetic) {
            return true
        }
        return constructor.parameterTypes.any { it.name == DEFAULT_ARGUMENT_MARKER }
    }

    /**
     * Whether [method] is a `suspend` function (its last parameter is a `Continuation`).
     */
    @JvmStatic
    fun isSuspend(method: Method): Boolean {
        if (Modifier.isStatic(method.modifiers)) {
            return false
        }
        val parameters = method.parameterTypes
        return parameters.isNotEmpty() && parameters.last().name == CONTINUATION
    }

    /**
     * Whether [field] is a non-static final field, which is what a Kotlin `val` property compiles to.
     */
    @JvmStatic
    fun isFinalInstanceField(field: Field): Boolean =
        Modifier.isFinal(field.modifiers) && !Modifier.isStatic(field.modifiers)

    /**
     * Whether [field] is the backing field of a delegated Kotlin property (`name$delegate`).
     */
    @JvmStatic
    fun isDelegateField(field: Field): Boolean = field.name.endsWith(DELEGATE_SUFFIX)

    /**
     * The property name a delegated backing field belongs to, or `null` for any other field.
     */
    @JvmStatic
    fun delegatedPropertyName(field: Field): String? =
        if (isDelegateField(field)) field.name.removeSuffix(DELEGATE_SUFFIX) else null
}
