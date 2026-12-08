package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.abstracts.data.BaseDataEntity
import com.ultikits.ultitools.annotations.Column
import com.ultikits.ultitools.entities.WhereCondition
import com.ultikits.ultitools.interfaces.DataOperator
import com.ultikits.ultitools.interfaces.Query
import java.lang.reflect.Field
import kotlin.reflect.KProperty1
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Kotlin-first helpers for the framework's data API.
 *
 * The framework addresses a column by its `@Column` name, so a renamed Kotlin property silently
 * leaves a string behind. A property reference (`MyEntity::message`) keeps the two in step: the
 * helpers below resolve the reference to the field's `@Column` value once, at the call site, and
 * fail with a readable message when the property is not a mapped column.
 *
 * The resolution uses `KProperty.name` and `java.lang.reflect.Field` only; this library
 * deliberately does not depend on `kotlin-reflect`.
 */

/**
 * The `@Column` name of a Kotlin property reference.
 *
 * ```kotlin
 * val column = columnName(KotlinGreeting::message)   // "message" from @Column("message")
 * ```
 *
 * The property's backing field is looked up along the superclass chain, so a property declared on
 * a Kotlin superclass (including a project's own base entity) resolves too.
 *
 * @param property the reference, for example `MyEntity::message`
 * @throws IllegalArgumentException when the property has no backing field, or its field carries
 *         no `@Column`; a delegated property has no field under the property's name and lands here
 * @see columnName
 */
inline fun <reified T : BaseDataEntity<String>> columnName(property: KProperty1<out T, *>): String =
    columnName(T::class.java, property.name)

/**
 * The `@Column` name of [propertyName] declared by [type] or one of its superclasses.
 *
 * @throws IllegalArgumentException when no field with that name exists, or the field carries no
 *         `@Column`
 */
fun <T : BaseDataEntity<String>> columnName(type: Class<T>, propertyName: String): String {
    var current: Class<*>? = type
    while (current != null && current != Any::class.java) {
        val field: Field? = current.declaredFields.firstOrNull { it.name == propertyName }
        if (field != null) {
            val column = field.getAnnotation(Column::class.java)
            return column?.value ?: throw IllegalArgumentException(
                "${type.name}#$propertyName has no @Column annotation; a typed column addresses a mapped " +
                    "field, and delegated properties are not columns",
            )
        }
        current = current.superclass
    }
    throw IllegalArgumentException(
        "${type.name}#$propertyName has no backing field; a typed column addresses a Kotlin property " +
            "with a @Column field (a Java property or a delegated property cannot be used)",
    )
}

/**
 * A `column = value` condition.
 *
 * ```kotlin
 * operator.getAll(KotlinGreeting::message eq "hi")
 * ```
 */
inline infix fun <reified T : BaseDataEntity<String>> KProperty1<out T, *>.eq(value: Any?): WhereCondition =
    WhereCondition.eq(columnName<T>(this), value)

/**
 * A `column > value` condition. The value must be of the column's own type; pass a number, not
 * its text.
 */
inline infix fun <reified T : BaseDataEntity<String>> KProperty1<out T, *>.gt(value: Any?): WhereCondition =
    WhereCondition.gt(columnName<T>(this), value)

/**
 * A `column < value` condition. Follows the same typing rule as [gt].
 */
inline infix fun <reified T : BaseDataEntity<String>> KProperty1<out T, *>.lt(value: Any?): WhereCondition =
    WhereCondition.lt(columnName<T>(this), value)

/**
 * A literal "contains" condition on a text column.
 */
inline infix fun <reified T : BaseDataEntity<String>> KProperty1<out T, *>.contains(value: String): WhereCondition =
    WhereCondition.contains(columnName<T>(this), value)

/**
 * A literal "starts with" condition on a text column.
 */
inline infix fun <reified T : BaseDataEntity<String>> KProperty1<out T, *>.startsWith(value: String): WhereCondition =
    WhereCondition.startsWith(columnName<T>(this), value)

/**
 * A literal "ends with" condition on a text column.
 */
inline infix fun <reified T : BaseDataEntity<String>> KProperty1<out T, *>.endsWith(value: String): WhereCondition =
    WhereCondition.endsWith(columnName<T>(this), value)

/**
 * Starts a query with a configuration block, which reads like the rest of Kotlin:
 *
 * ```kotlin
 * val greeting = operator.query {
 *     where(KotlinGreeting::message).eq("hi")
 * }.firstOrNull()
 * ```
 *
 * The block configures the query; no terminal operation runs until the caller asks for one.
 */
inline fun <reified T : BaseDataEntity<String>> DataOperator<T>.query(block: Query<T>.() -> Unit): Query<T> =
    this.query().apply(block)

/**
 * A typed [Query.where]: the property's `@Column` name is resolved for you.
 */
inline fun <reified T : BaseDataEntity<String>> Query<T>.where(property: KProperty1<out T, *>): Query<T> =
    where(columnName<T>(property))

/**
 * A typed [Query.and]: the property's `@Column` name is resolved for you.
 */
inline fun <reified T : BaseDataEntity<String>> Query<T>.and(property: KProperty1<out T, *>): Query<T> =
    and(columnName<T>(property))

/**
 * A typed [Query.orderBy]: the property's `@Column` name is resolved for you.
 */
inline fun <reified T : BaseDataEntity<String>> Query<T>.orderBy(property: KProperty1<out T, *>): Query<T> =
    orderBy(columnName<T>(property))

/**
 * A typed [Query.orderByDesc]: the property's `@Column` name is resolved for you.
 */
inline fun <reified T : BaseDataEntity<String>> Query<T>.orderByDesc(property: KProperty1<out T, *>): Query<T> =
    orderByDesc(columnName<T>(property))

/**
 * The first result of this query, or `null` when nothing matches. Shorthand for [Query.first]
 * with Kotlin's nullable spelling.
 */
fun <T : BaseDataEntity<String>> Query<T>.firstOrNull(): T? = first()

/**
 * The record with [id], or `null` when none exists.
 */
operator fun <T : BaseDataEntity<String>> DataOperator<T>.get(id: Any): T? = getById(id)

/**
 * Runs blocking data work on [dispatcher] and suspends the caller.
 *
 * ```kotlin
 * val rows = operator.withIo { getAll() }
 * ```
 *
 * This is the read/write counterpart of the existing `transactionAsync`, not a transaction: use
 * `transactionAsync` when several writes must commit together, and keep using it for the same
 * reason (a framework transaction owns a thread-bound connection or table locks for its whole
 * block, so suspending inside it is unsafe).
 *
 * @param dispatcher where the blocking block runs; defaults to [Dispatchers.IO]
 * @param block the blocking data work
 */
suspend fun <T : BaseDataEntity<String>, R> DataOperator<T>.withIo(
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    block: DataOperator<T>.() -> R,
): R = withContext(dispatcher) { block() }
