package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.abstracts.AbstractConfigEntity
import com.ultikits.ultitools.annotations.ConfigEntity
import com.ultikits.ultitools.annotations.ConfigEntry
import com.ultikits.ultitools.kotlin.KotlinMetadata
import java.lang.reflect.Field
import kotlin.reflect.KClass

/**
 * Validates the shape of Kotlin configuration entities.
 *
 * The configuration layer binds a `@ConfigEntry` by writing its backing field. A `val` property
 * compiles to a final field, and a delegated property stores its value in a `$delegate` field that
 * carries no setting of its own, so neither is a property the layer can bind. The Kotlin compiler
 * already rejects a field-target annotation on a delegated property, so a delegate finding here
 * usually means a helper property that was expected to be a setting; the message says so.
 *
 * Only configuration classes are inspected: a class carrying `@ConfigEntity` or extending
 * [AbstractConfigEntity]. A service that happens to use `by lazy` or another delegate is not a
 * configuration class, and reading its delegates as failed settings would be a false finding.
 *
 * This is a diagnostic, not a registration hook: call it from a test or a build step.
 */
object ConfigShapeChecks {

    /**
     * Checks one class. A class that is not Kotlin, or is not a configuration class, has nothing
     * to prove.
     */
    @JvmStatic
    fun check(type: Class<*>): List<KotlinCheckFinding> {
        if (!KotlinMetadata.isKotlin(type) || !isConfigClass(type)) {
            return emptyList()
        }
        val findings = mutableListOf<KotlinCheckFinding>()
        for (field in allFields(type)) {
            if (field.isAnnotationPresent(ConfigEntry::class.java) && KotlinMetadata.isFinalInstanceField(field)) {
                findings += KotlinCheckFinding(
                    KotlinCheckFinding.Kind.IMMUTABLE_COLUMN,
                    "${type.name}#${field.name}",
                    "the setting compiles to a final field (a `val`)",
                    "declare it `var`: the configuration layer writes the backing field, and a final one is not a " +
                        "meaningful setting",
                )
            }
            val delegatedProperty = KotlinMetadata.delegatedPropertyName(field)
            if (delegatedProperty != null) {
                findings += KotlinCheckFinding(
                    KotlinCheckFinding.Kind.DELEGATED_PROPERTY,
                    "${type.name}#$delegatedProperty",
                    "the property stores its value in a delegated backing field",
                    "the configuration layer binds a plain field, not a delegate; declare the setting as a plain " +
                        "`var` and keep delegated properties out of the configuration class",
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

    /**
     * Throws one [IllegalStateException] naming every finding when [types] contains an unsupported
     * Kotlin shape.
     */
    @JvmStatic
    fun requireValid(types: Iterable<Class<*>>) {
        requireNoFindings(check(types), "Configuration set")
    }

    /**
     * Kotlin-first overload of [requireValid].
     */
    fun requireValid(vararg types: KClass<*>) {
        requireNoFindings(check(*types), "Configuration set")
    }

    /**
     * Whether [type] is a configuration class the configuration layer binds.
     *
     * The layer resolves a `@ConfigEntry` on an [AbstractConfigEntity] subclass, so the annotation
     * alone is enough to ask the shape questions, and a subclass without it is still one.
     */
    private fun isConfigClass(type: Class<*>): Boolean =
        type.isAnnotationPresent(ConfigEntity::class.java) ||
            AbstractConfigEntity::class.java.isAssignableFrom(type)

    private fun allFields(type: Class<*>): List<Field> {
        val fields = mutableListOf<Field>()
        var current: Class<*>? = type
        while (current != null && current != Any::class.java) {
            fields += current.declaredFields
            current = current.superclass
        }
        return fields
    }
}
