package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.abstracts.data.BaseDataEntity
import com.ultikits.ultitools.annotations.Column
import com.ultikits.ultitools.annotations.Table
import com.ultikits.ultitools.entities.Comparison
import com.ultikits.ultitools.interfaces.DataOperator
import com.ultikits.ultitools.interfaces.Query
import java.lang.reflect.Proxy
import java.util.concurrent.Executors
import kotlin.properties.Delegates
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/** Kotlin-first column, condition and query helpers. */
class DataExtensionsTest {

    /** A project base entity declares one mapped property. */
    open class BaseEntity : BaseDataEntity<String>() {
        /** A column declared on the base class. */
        @Column("base_label")
        var baseLabel: String = ""
    }

    /** A table entity with mapped and unmapped properties. */
    @Table("kt_ext_data")
    class DataEntity : BaseDataEntity<String>() {
        /** A mapped column. */
        @Column("msg")
        var message: String = ""

        /** A mapped numeric column. */
        @Column("other")
        var other: Int = 0

        /** Not a column: no `@Column` annotation. */
        var plain: String = ""
    }

    /** An entity that inherits a column and adds a delegated property. */
    @Table("kt_ext_child")
    class ChildEntity : BaseEntity() {
        /** A mapped column declared by the child. */
        @Column("child_msg")
        var childMessage: String = ""

        /** A delegated property is not a column. */
        var delegated: String by Delegates.observable("") { _, _, _ -> }
    }

    /** A property on the class itself, one on a Kotlin superclass and one annotated with its own name. */
    @Test
    fun resolvesDeclaredAndInheritedColumns() {
        assertThat(columnName(DataEntity::message)).isEqualTo("msg")
        assertThat(columnName(DataEntity::other)).isEqualTo("other")
        assertThat(columnName(ChildEntity::baseLabel)).isEqualTo("base_label")
        assertThat(columnName(ChildEntity::childMessage)).isEqualTo("child_msg")
    }

    /** A property without a backing field annotation fails with the property and the remedy. */
    @Test
    fun rejectsUnmappedProperty() {
        assertThatThrownBy { columnName(DataEntity::plain) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("plain")
            .hasMessageContaining("@Column")
    }

    /** A delegated property has no field under the property name. */
    @Test
    fun rejectsDelegatedProperty() {
        assertThatThrownBy { columnName(ChildEntity::delegated) }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessageContaining("backing field")
    }

    /** Each infix condition maps to the framework's comparison and resolved column. */
    @Test
    fun buildsTypedConditions() {
        val equal = DataEntity::message eq "hi"
        assertThat(equal.column).isEqualTo("msg")
        assertThat(equal.value).isEqualTo("hi")
        assertThat(equal.comparison).isEqualTo(Comparison.EQUAL)

        val greater = DataEntity::other gt 5
        assertThat(greater.column).isEqualTo("other")
        assertThat(greater.value).isEqualTo(5)
        assertThat(greater.comparison).isEqualTo(Comparison.GREATER)

        assertThat((DataEntity::other lt 5).comparison).isEqualTo(Comparison.LESS)
        assertThat((DataEntity::message contains "hi").comparison).isEqualTo(Comparison.INCLUDE)
        assertThat((DataEntity::message startsWith "hi").comparison).isEqualTo(Comparison.STARTSWITH)
        assertThat((DataEntity::message endsWith "hi").comparison).isEqualTo(Comparison.ENDSWITH)
    }

    /** Typed query methods pass the resolved column name to the underlying query. */
    @Test
    fun typedQueryResolvesColumnNames() {
        val calls = mutableListOf<String>()
        val query = query(calls = calls)

        query
            .where(DataEntity::message)
            .and(DataEntity::other)
            .orderBy(DataEntity::message)
            .orderByDesc(DataEntity::other)

        assertThat(calls).containsExactly("where:msg", "and:other", "orderBy:msg", "orderByDesc:other")
    }

    /** A configuration block starts the query without running it. */
    @Test
    fun queryBlockConfiguresWithoutTerminalOperation() {
        val calls = mutableListOf<String>()
        val query = query(calls = calls)
        val operator = operator(query)

        operator.query {
            where(DataEntity::message)
        }

        assertThat(calls).containsExactly("where:msg")
    }

    /** `firstOrNull` is the nullable spelling of the framework's `first`. */
    @Test
    fun firstOrNullReturnsTheRowOrNull() {
        assertThat(query(row = null).firstOrNull()).isNull()
        val row = DataEntity()
        assertThat(query(row = row).firstOrNull()).isSameAs(row)
    }

    /** `operator[id]` reads a row and `withIo` runs its block on the supplied dispatcher. */
    @Test
    fun getAndWithIo() {
        val row = DataEntity()
        val operator = operator(query(), row = row, calls = mutableListOf())

        assertThat(operator["id"]).isSameAs(row)

        val executor = Executors.newSingleThreadExecutor { Thread(it, "data-io") }
        try {
            val dispatcher = executor.asCoroutineDispatcher()
            val threadName = runBlocking {
                operator.withIo(dispatcher) { Thread.currentThread().name }
            }
            assertThat(threadName).startsWith("data-io")
        } finally {
            executor.shutdownNow()
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun query(
        calls: MutableList<String> = mutableListOf(),
        row: DataEntity? = null,
    ): Query<DataEntity> =
        Proxy.newProxyInstance(
            Query::class.java.classLoader,
            arrayOf(Query::class.java),
        ) { proxy, method, args ->
            when (method.name) {
                "where", "and", "orderBy", "orderByDesc" -> {
                    calls += "${method.name}:${args!![0]}"
                    proxy
                }
                "first" -> row
                "toString" -> "QueryProxy"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args!![0]
                else -> throw UnsupportedOperationException(method.name)
            }
        } as Query<DataEntity>

    @Suppress("UNCHECKED_CAST")
    private fun operator(
        query: Query<DataEntity>,
        row: DataEntity? = null,
        calls: MutableList<String> = mutableListOf(),
    ): DataOperator<DataEntity> =
        Proxy.newProxyInstance(
            DataOperator::class.java.classLoader,
            arrayOf(DataOperator::class.java),
        ) { proxy, method, args ->
            when (method.name) {
                "query" -> {
                    calls += "query"
                    query
                }
                "getById" -> row
                "toString" -> "OperatorProxy"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args!![0]
                else -> throw UnsupportedOperationException(method.name)
            }
        } as DataOperator<DataEntity>
}
