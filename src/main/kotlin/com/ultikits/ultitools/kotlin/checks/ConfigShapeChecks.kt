package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.annotations.ConfigEntry
import com.ultikits.ultitools.kotlin.KotlinMetadata
import java.lang.reflect.Field

/**
 * Validates the shape of Kotlin configuration entities.
 *
 * The configuration layer binds a `@ConfigEntry` by writing its backing field. A `val` property
 * compiles to a final field, and a delegated property stores its value in a `$delegate` field that
 * carries no setting of its own, so neither is a property the layer can bind. The Kotlin compiler
 * already rejects a field-target annotation on a delegated property, so a delegate finding here
 * usually means a helper property that was expected to be a setting; the message says so.
 *
 * This is a diagnostic, not a registration hook: call it from a test or a build step.
 */
object ConfigShapeChecks {

    /**
     * Checks one class. A class that is not Kotlin has nothing to prove.
     */
    @JvmStatic
    fun check(type: Class<*>): List<KotlinCheckFinding> {
        if (!KotlinMetadata.isKotlin(type)) {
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
