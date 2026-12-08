package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.annotations.Column
import com.ultikits.ultitools.annotations.Table
import com.ultikits.ultitools.kotlin.KotlinMetadata
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import kotlin.reflect.KClass

/**
 * Validates the shape of Kotlin `@Table` entities before they reach a data operator.
 *
 * The framework stores an entity by allocating it and copying fields: a `val` column compiles to a
 * final field that the update path skips, and a primary constructor without defaults leaves no
 * no-arg constructor, so Gson bypasses the Kotlin constructor and its default values. Both shapes
 * registered successfully and then lost data silently; this check reports them instead.
 *
 * The check is read-only and never registers anything. Call it from a plugin's own startup, a test
 * or a build step; [requireValid] turns every finding into one exception.
 */
object EntityShapeChecks {

    /**
     * Checks one class. A class that is not Kotlin or does not carry `@Table` has nothing to prove.
     */
    @JvmStatic
    fun check(type: Class<*>): List<KotlinCheckFinding> {
        if (!KotlinMetadata.isKotlin(type) || !type.isAnnotationPresent(Table::class.java)) {
            return emptyList()
        }
        if (KotlinMetadata.isObject(type)) {
            return listOf(
                KotlinCheckFinding(
                    KotlinCheckFinding.Kind.OBJECT_ENTITY,
                    type.name,
                    "the entity is an object declaration",
                    "declare a class with a no-arg constructor instead; an object cannot be allocated per row",
                ),
            )
        }

        val findings = mutableListOf<KotlinCheckFinding>()
        for (field in allFields(type)) {
            if (field.isAnnotationPresent(Column::class.java) && KotlinMetadata.isFinalInstanceField(field)) {
                findings += KotlinCheckFinding(
                    KotlinCheckFinding.Kind.IMMUTABLE_COLUMN,
                    "${type.name}#${field.name}",
                    "the column compiles to a final field (a `val`)",
                    "declare it `var`: updates copy fields and would silently drop a final one",
                )
            }
        }
        if (!hasUsableNoArgConstructor(type)) {
            findings += KotlinCheckFinding(
                KotlinCheckFinding.Kind.MISSING_NO_ARG_CONSTRUCTOR,
                type.name,
                "the entity has no usable no-arg constructor",
                "give every property a default so Kotlin emits one, or add a secondary no-arg constructor; " +
                    "Gson otherwise bypasses the constructor and loses its defaults and non-null checks",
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
     * Checks every class in [entities], preserving input order.
     */
    @JvmStatic
    fun check(entities: Iterable<Class<*>>): List<KotlinCheckFinding> = entities.flatMap(::check)

    /**
     * Throws one [IllegalStateException] naming every finding when [entities] contains an
     * unsupported Kotlin shape.
     */
    @JvmStatic
    fun requireValid(entities: Iterable<Class<*>>) {
        requireNoFindings(check(entities), "Entity set")
    }

    /**
     * Kotlin-first overload of [requireValid].
     */
    fun requireValid(vararg types: KClass<*>) {
        requireNoFindings(check(*types), "Entity set")
    }

    private fun allFields(type: Class<*>): List<Field> {
        val fields = mutableListOf<Field>()
        var current: Class<*>? = type
        while (current != null && current != Any::class.java) {
            fields += current.declaredFields
            current = current.superclass
        }
        return fields
    }

    private fun hasUsableNoArgConstructor(type: Class<*>): Boolean {
        return try {
            !Modifier.isPrivate(type.getDeclaredConstructor().modifiers)
        } catch (_: NoSuchMethodException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
