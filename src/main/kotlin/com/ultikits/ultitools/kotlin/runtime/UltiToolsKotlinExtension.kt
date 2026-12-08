package com.ultikits.ultitools.kotlin.runtime

import com.ultikits.ultitools.context.BeanInstantiationExtension
import java.lang.reflect.Constructor

/**
 * The `BeanInstantiationExtension` the framework discovers from this library's JAR.
 *
 * The extension is deliberately a thin adapter: [KotlinInstantiation] owns both decisions and is
 * tested separately, so this class only names the framework interface and delegates.
 *
 * The framework loads implementations with a scoped `ServiceLoader` whose class loader is the
 * module's own loader. A module therefore gets this behaviour only when it bundles
 * `ultitools-kotlin`; the provider's descriptor is
 * `META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension`.
 */
class UltiToolsKotlinExtension : BeanInstantiationExtension {

    override fun existingInstance(declaredType: Class<*>): Any? =
        KotlinInstantiation.existingInstance(declaredType)

    override fun constructorCandidates(
        declaredType: Class<*>,
        instantiatedType: Class<*>,
        candidates: List<Constructor<*>>,
    ): List<Constructor<*>> =
        KotlinInstantiation.constructorCandidates(declaredType, instantiatedType, candidates)
}
