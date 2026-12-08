package com.ultikits.ultitools.kotlin.runtime

import com.ultikits.ultitools.context.BeanInstantiationExtension
import java.lang.reflect.Constructor
import java.util.ServiceLoader
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** The framework-facing adapter and its service descriptor. */
class UltiToolsKotlinExtensionTest {

    /** A Kotlin object declaration the framework should serve as-is. */
    object SampleObject

    /** Every parameter has a default, so the bridge constructor must be filtered out. */
    class WithDefaults(val first: String = "first", val second: Int = 1)

    /** The adapter delegates existing-instance decisions to KotlinInstantiation. */
    @Test
    fun delegatesExistingInstance() {
        val extension = UltiToolsKotlinExtension()

        assertThat(extension.existingInstance(SampleObject::class.java)).isSameAs(SampleObject)
        assertThat(extension.existingInstance(WithDefaults::class.java)).isNull()
    }

    /** The adapter delegates constructor filtering and preserves the input order. */
    @Test
    fun delegatesConstructorCandidates() {
        val candidates: List<Constructor<*>> = WithDefaults::class.java.declaredConstructors.toList()

        val filtered = UltiToolsKotlinExtension().constructorCandidates(
            WithDefaults::class.java,
            WithDefaults::class.java,
            candidates,
        )

        assertThat(filtered).hasSize(2)
        assertThat(filtered).noneMatch { constructor ->
            constructor.parameterTypes.any { it.name == "kotlin.jvm.internal.DefaultConstructorMarker" }
        }
    }

    /** ServiceLoader finds the provider from the library's own service descriptor. */
    @Test
    fun isDiscoverableThroughServiceLoader() {
        val providers = ServiceLoader.load(BeanInstantiationExtension::class.java).toList()

        assertThat(providers).anyMatch { it is UltiToolsKotlinExtension }
    }
}
