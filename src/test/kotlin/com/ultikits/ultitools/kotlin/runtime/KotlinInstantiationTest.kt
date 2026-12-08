package com.ultikits.ultitools.kotlin.runtime

import java.lang.reflect.Constructor
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** The decisions the framework extension point will delegate to. */
class KotlinInstantiationTest {

    /** Every parameter has a default, so Kotlin emits a no-arg constructor and a bridge. */
    class WithDefaults(val first: String = "first", val second: Int = 1)

    /** A class without default arguments has no bridge. */
    class Plain(val value: String)

    /** A Kotlin object declaration. */
    object SampleObject

    /** The object declaration's INSTANCE is returned. */
    @Test
    fun returnsObjectInstance() {
        assertThat(KotlinInstantiation.existingInstance(SampleObject::class.java)).isSameAs(SampleObject)
    }

    /** A non-object type has no existing instance. */
    @Test
    fun returnsNullForClasses() {
        assertThat(KotlinInstantiation.existingInstance(WithDefaults::class.java)).isNull()
    }

    /** The default-argument bridge is removed and the real constructors keep their order. */
    @Test
    fun filtersDefaultArgumentBridge() {
        val candidates = WithDefaults::class.java.declaredConstructors.toList()

        val filtered = KotlinInstantiation.constructorCandidates(
            WithDefaults::class.java,
            WithDefaults::class.java,
            candidates,
        )

        assertThat(filtered).hasSize(2)
        assertThat(filtered).noneMatch { constructor ->
            constructor.parameterTypes.any { it.name == "kotlin.jvm.internal.DefaultConstructorMarker" }
        }
        assertThat(filtered).containsExactlyElementsOf(
            candidates.filterNot { constructor ->
                constructor.parameterTypes.any { it.name == "kotlin.jvm.internal.DefaultConstructorMarker" }
            },
        )
    }

    /** A class with no bridge is returned unchanged. */
    @Test
    fun leavesPlainClassUnchanged() {
        val candidates: List<Constructor<*>> = Plain::class.java.declaredConstructors.toList()

        val filtered = KotlinInstantiation.constructorCandidates(Plain::class.java, Plain::class.java, candidates)

        assertThat(filtered).containsExactlyElementsOf(candidates)
    }

    /** Filtering an empty list is empty, as the interface contract requires. */
    @Test
    fun keepsEmptyList() {
        assertThat(
            KotlinInstantiation.constructorCandidates(Plain::class.java, Plain::class.java, emptyList()),
        ).isEmpty()
    }
}
