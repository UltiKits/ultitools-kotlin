package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.abstracts.data.BaseDataEntity
import com.ultikits.ultitools.annotations.Column
import com.ultikits.ultitools.annotations.Table
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/** Entity-shape checks for Kotlin `@Table` classes. */
class EntityShapeChecksTest {

    /** The supported shape: mutable columns, defaults and an implicit no-arg constructor. */
    @Table("kt_check_valid")
    class ValidEntity : BaseDataEntity<String>() {
        @Column("label")
        var label: String = ""
    }

    /** A `val` column compiles to a final field the update path would skip. */
    @Table("kt_check_value")
    class ValEntity : BaseDataEntity<String>() {
        @Column("label")
        val label: String = ""
    }

    /** A primary constructor without defaults leaves no no-arg constructor. */
    @Table("kt_check_primary")
    class PrimaryConstructorEntity(
        @Column("label") var label: String,
    ) : BaseDataEntity<String>()

    /** An object declaration cannot be allocated per row. */
    @Table("kt_check_object")
    object ObjectEntity : BaseDataEntity<String>()

    /** A mutable entity with a no-arg constructor has no findings. */
    @Test
    fun acceptsSupportedShape() {
        assertThat(EntityShapeChecks.check(ValidEntity::class.java)).isEmpty()
    }

    /** A `val` column is reported with the property and the remedy. */
    @Test
    fun reportsFinalColumn() {
        val findings = EntityShapeChecks.check(ValEntity::class.java)

        assertThat(findings).hasSize(1)
        assertThat(findings.single().kind).isEqualTo(KotlinCheckFinding.Kind.IMMUTABLE_COLUMN)
        assertThat(findings.single().render()).contains("label", "var")
    }

    /** A missing no-arg constructor is reported. */
    @Test
    fun reportsMissingNoArgConstructor() {
        val findings = EntityShapeChecks.check(PrimaryConstructorEntity::class.java)

        assertThat(findings).hasSize(1)
        assertThat(findings.single().kind).isEqualTo(KotlinCheckFinding.Kind.MISSING_NO_ARG_CONSTRUCTOR)
        assertThat(findings.single().render()).contains("no-arg", "default")
    }

    /** An object declaration is reported instead of the constructor rule. */
    @Test
    fun reportsObjectEntity() {
        val findings = EntityShapeChecks.check(ObjectEntity::class.java)

        assertThat(findings).hasSize(1)
        assertThat(findings.single().kind).isEqualTo(KotlinCheckFinding.Kind.OBJECT_ENTITY)
    }

    /** `requireValid` aggregates every entity's findings into one exception. */
    @Test
    fun requireValidAggregatesFindings() {
        assertThatThrownBy {
            EntityShapeChecks.requireValid(listOf(ValEntity::class.java, PrimaryConstructorEntity::class.java))
        }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining(ValEntity::class.java.name)
            .hasMessageContaining(PrimaryConstructorEntity::class.java.name)
    }

    /** A Java class is not inspected. */
    @Test
    fun ignoresJavaClasses() {
        assertThat(EntityShapeChecks.check(String::class.java)).isEmpty()
    }
}
