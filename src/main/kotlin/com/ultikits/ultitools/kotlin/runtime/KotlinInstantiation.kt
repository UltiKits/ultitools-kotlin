package com.ultikits.ultitools.kotlin.runtime

import com.ultikits.ultitools.kotlin.KotlinMetadata
import java.lang.reflect.Constructor

/**
 * The two decisions the framework's `BeanInstantiationExtension` delegates to.
 *
 * Keeping them here as plain functions keeps them testable without a framework container, and the
 * adapter that implements the interface stays a two-line delegation with no logic of its own to
 * review twice.
 *
 * These functions are written for the extension point's contract:
 *
 * - `existingInstance` returns a Kotlin `object`'s published `INSTANCE`, or `null` when the type is
 *   not a Kotlin object.
 * - `constructorCandidates` filters the default-argument bridge out of the candidate list and
 *   otherwise preserves the input order. It never adds a constructor and never changes the
 *   framework's selection rules; filtering an empty list is an empty list.
 *
 * [UltiToolsKotlinExtension] is the public provider the framework discovers through
 * `META-INF/services`; these functions remain the place to test the decisions.
 */
object KotlinInstantiation {

    /**
     * The instance a Kotlin `object` declaration should be served as, or `null` when the declared
     * type is not a Kotlin object.
     *
     * @param declaredType the bean type the framework is about to instantiate
     */
    @JvmStatic
    fun existingInstance(declaredType: Class<*>): Any? = KotlinMetadata.objectInstance(declaredType)

    /**
     * Removes Kotlin's default-argument bridge constructor from [candidates].
     *
     * The bridge's trailing `DefaultConstructorMarker` parameter is checked by type name, so the
     * filter also works on an AOP-generated subclass whose copied constructor may not carry the
     * synthetic flag. The signature mirrors the interface's second method so the adapter can
     * delegate without mapping arguments.
     *
     * @param declaredType    the bean type declared by the author (unused for filtering)
     * @param instantiatedType the class the container may actually construct (unused for filtering)
     * @param candidates      the constructors the container is considering
     * @return the candidates without the default-argument bridge, in input order
     */
    @JvmStatic
    fun constructorCandidates(
        declaredType: Class<*>,
        instantiatedType: Class<*>,
        candidates: List<Constructor<*>>,
    ): List<Constructor<*>> = candidates.filterNot(KotlinMetadata::isDefaultArgumentBridge)
}
