package com.ultikits.ultitools.ksp

import com.tschuchort.compiletesting.JvmCompilationResult
import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import com.tschuchort.compiletesting.configureKsp
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** Each compile-time rule mirrors the runtime check it replaces. */
class UltiToolsShapeProcessorTest {

    /** A supported entity and configuration compile without diagnostics. */
    @Test
    fun acceptsSupportedShapes() {
        val result = compile(
            """
            package fixture

            import com.ultikits.ultitools.abstracts.AbstractConfigEntity
            import com.ultikits.ultitools.abstracts.data.BaseDataEntity
            import com.ultikits.ultitools.annotations.Column
            import com.ultikits.ultitools.annotations.ConfigEntity
            import com.ultikits.ultitools.annotations.ConfigEntry
            import com.ultikits.ultitools.annotations.Table

            @Table("t")
            class ValidEntity : BaseDataEntity<String>() {
                @Column("msg") var message: String = ""
            }

            @ConfigEntity("c.yml")
            class ValidConfig : AbstractConfigEntity("c.yml") {
                @ConfigEntry var greeting: String = "hi"
            }
            """.trimIndent(),
        )

        assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    }

    /** A `val` column is a compile error. */
    @Test
    fun rejectsFinalColumn() {
        val result = compile(
            """
            package fixture

            import com.ultikits.ultitools.abstracts.data.BaseDataEntity
            import com.ultikits.ultitools.annotations.Column
            import com.ultikits.ultitools.annotations.Table

            @Table("t")
            class BadEntity : BaseDataEntity<String>() {
                @Column("msg") val message: String = ""
            }
            """.trimIndent(),
        )

        assertCompilationFailed(result)
        assertThat(result.messages).contains("BadEntity#message").contains("final field")
    }

    /** A primary constructor without defaults leaves no usable no-arg constructor. */
    @Test
    fun rejectsMissingNoArgConstructor() {
        val result = compile(
            """
            package fixture

            import com.ultikits.ultitools.abstracts.data.BaseDataEntity
            import com.ultikits.ultitools.annotations.Column
            import com.ultikits.ultitools.annotations.Table

            @Table("t")
            class BadEntity(@Column("msg") var message: String) : BaseDataEntity<String>()
            """.trimIndent(),
        )

        assertCompilationFailed(result)
        assertThat(result.messages).contains("BadEntity").contains("no-arg constructor")
    }

    /** A final setting is a compile error. */
    @Test
    fun rejectsFinalSetting() {
        val result = compile(
            """
            package fixture

            import com.ultikits.ultitools.abstracts.AbstractConfigEntity
            import com.ultikits.ultitools.annotations.ConfigEntity
            import com.ultikits.ultitools.annotations.ConfigEntry

            @ConfigEntity("c.yml")
            class BadConfig : AbstractConfigEntity("c.yml") {
                @ConfigEntry val greeting: String = "hi"
            }
            """.trimIndent(),
        )

        assertCompilationFailed(result)
        assertThat(result.messages).contains("BadConfig#greeting").contains("final field")
    }

    /** An object module main class is a compile error. */
    @Test
    fun rejectsObjectModuleMainClass() {
        val result = compile(
            """
            package fixture

            import com.ultikits.ultitools.abstracts.UltiToolsPlugin

            object BadModule : UltiToolsPlugin()
            """.trimIndent(),
        )

        assertCompilationFailed(result)
        assertThat(result.messages).contains("BadModule").contains("module main class")
    }

    /** An object `@ContextEntry` target is a compile error. */
    @Test
    fun rejectsObjectContextEntryTarget() {
        val result = compile(
            """
            package fixture

            import com.ultikits.ultitools.abstracts.UltiToolsPlugin
            import com.ultikits.ultitools.annotations.ContextEntry

            object Target

            @ContextEntry(Target::class)
            class BadModule : UltiToolsPlugin()
            """.trimIndent(),
        )

        assertCompilationFailed(result)
        assertThat(result.messages).contains("@ContextEntry").contains("object declaration")
    }

    /** A suspend callback cannot be invoked reflectively. */
    @Test
    fun rejectsSuspendCallback() {
        val result = compile(
            """
            package fixture

            import com.ultikits.ultitools.annotations.Scheduled

            class Service {
                @Scheduled(period = 20)
                suspend fun tick() = Unit
            }
            """.trimIndent(),
        )

        assertCompilationFailed(result)
        assertThat(result.messages).contains("Service#tick").contains("@Scheduled").contains("suspend")
    }

    /** A final advised class is reported until allOpen is enabled. */
    @Test
    fun rejectsFinalAdvisedClass() {
        val result = compile(
            """
            package fixture

            import com.ultikits.ultitools.annotations.Transactional

            @Transactional
            class Service {
                fun work() = Unit
            }
            """.trimIndent(),
        )

        assertCompilationFailed(result)
        assertThat(result.messages).contains("Service").contains("final by default")
    }

    /** allOpen suppresses the finality checks; suspend is still refused. */
    @Test
    fun allOpenSuppressesFinalityChecks() {
        val result = compile(
            """
            package fixture

            import com.ultikits.ultitools.annotations.Transactional

            @Transactional
            class Service {
                fun work() = Unit
            }

            open class SuspendService {
                @Transactional
                suspend fun work() = Unit
            }
            """.trimIndent(),
            "ultitools.allOpen" to "true",
        )

        assertCompilationFailed(result)
        assertThat(result.messages).doesNotContain("final by default")
        assertThat(result.messages).contains("SuspendService#work").contains("suspend")
    }

    /** A check can be turned off through its option. */
    @Test
    fun optionDisablesCheck() {
        val result = compile(
            """
            package fixture

            import com.ultikits.ultitools.abstracts.data.BaseDataEntity
            import com.ultikits.ultitools.annotations.Column
            import com.ultikits.ultitools.annotations.Table

            @Table("t")
            class BadEntity : BaseDataEntity<String>() {
                @Column("msg") val message: String = ""
            }
            """.trimIndent(),
            "ultitools.checkEntities" to "false",
        )

        assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.OK)
    }

    private fun assertCompilationFailed(result: JvmCompilationResult) {
        assertThat(result.exitCode).isEqualTo(KotlinCompilation.ExitCode.COMPILATION_ERROR)
    }

    private fun compile(source: String, vararg options: Pair<String, String>): JvmCompilationResult {
        val compilation = KotlinCompilation().apply {
            sources = listOf(SourceFile.kotlin("Fixture.kt", source))
            inheritClassPath = true
            configureKsp {
                symbolProcessorProviders.add(UltiToolsShapeProcessorProvider())
                withCompilation = true
                options.forEach { (name, value) -> processorOptions[name] = value }
            }
            messageOutputStream = System.out
        }
        return compilation.compile()
    }
}
