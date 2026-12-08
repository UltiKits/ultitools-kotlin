package com.ultikits.ultitools.kotlin

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import kotlin.properties.Delegates

/** Structural Kotlin facts used by the extension point and the checks. */
class KotlinMetadataTest {

    /** Every parameter has a default, so Kotlin emits a real no-arg constructor and a bridge. */
    class WithDefaults(val first: String = "first", val second: Int = 1)

    /** A Kotlin object declaration. */
    object SampleObject

    /** A suspend function carries a trailing Continuation parameter. */
    class WithSuspend {
        /** Suspends to prove the trailing Continuation parameter is detectable. */
        suspend fun work(): String = "done"
    }

    /** A delegated property compiles to a `label$delegate` field. */
    class WithDelegate {
        /** Delegated state, used only to detect the backing field. */
        var label: String by Delegates.observable("") { _, _, _ -> }
    }

    /** A `val` compiles to a final field. */
    class WithVal(val label: String)

    /** A `var` compiles to a mutable field. */
    class WithVar(var label: String)

    /** Detection answers the questions the container and checks ask. */
    @Test
    fun detectsKotlinDeclarations() {
        assertThat(KotlinMetadata.isKotlin(WithDefaults::class.java)).isTrue()
        assertThat(KotlinMetadata.isKotlin(SampleObject::class.java)).isTrue()
        assertThat(KotlinMetadata.isKotlin(String::class.java)).isFalse()
    }

    /** An object declaration exposes its single INSTANCE. */
    @Test
    fun returnsObjectInstance() {
        assertThat(KotlinMetadata.objectInstance(SampleObject::class.java)).isSameAs(SampleObject)
        assertThat(KotlinMetadata.objectInstance(WithDefaults::class.java)).isNull()
    }

    /** A Java class with an INSTANCE field is not a Kotlin object. */
    @Test
    fun ignoresJavaSingletonShape() {
        assertThat(KotlinMetadata.isKotlin(JavaSingleton::class.java)).isFalse()
        assertThat(KotlinMetadata.isObject(JavaSingleton::class.java)).isFalse()
        assertThat(KotlinMetadata.objectInstance(JavaSingleton::class.java)).isNull()
    }

    /** The default-argument bridge is recognised by its marker parameter or synthetic flag. */
    @Test
    fun recognisesDefaultArgumentBridge() {
        val constructors = WithDefaults::class.java.declaredConstructors
        assertThat(constructors.any { KotlinMetadata.isDefaultArgumentBridge(it) }).isTrue()

        val real = WithDefaults::class.java.getDeclaredConstructor(String::class.java, Int::class.javaPrimitiveType)
        assertThat(KotlinMetadata.isDefaultArgumentBridge(real)).isFalse()
    }

    /** Suspend functions are recognised by name and non-static dispatch. */
    @Test
    fun recognisesSuspendFunctions() {
        val work = WithSuspend::class.java.declaredMethods.first { it.name == "work" }
        assertThat(KotlinMetadata.isSuspend(work)).isTrue()
        assertThat(KotlinMetadata.isSuspend(String::class.java.getMethod("toString"))).isFalse()
    }

    /** Final fields and delegate backing fields are distinguished from mutable plain fields. */
    @Test
    fun distinguishesFields() {
        val valField = WithVal::class.java.getDeclaredField("label")
        val varField = WithVar::class.java.getDeclaredField("label")
        val delegate = WithDelegate::class.java.declaredFields.first { it.name.endsWith("\$delegate") }

        assertThat(KotlinMetadata.isFinalInstanceField(valField)).isTrue()
        assertThat(KotlinMetadata.isFinalInstanceField(varField)).isFalse()
        assertThat(KotlinMetadata.isDelegateField(delegate)).isTrue()
        assertThat(KotlinMetadata.delegatedPropertyName(delegate)).isEqualTo("label")
    }
}
