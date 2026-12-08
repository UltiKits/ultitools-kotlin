package com.ultikits.example.kotlin

import com.ultikits.ultitools.abstracts.AbstractConfigEntity
import com.ultikits.ultitools.abstracts.data.BaseDataEntity
import com.ultikits.ultitools.annotations.Autowired
import com.ultikits.ultitools.annotations.Column
import com.ultikits.ultitools.annotations.ConfigEntity
import com.ultikits.ultitools.annotations.ConfigEntry
import com.ultikits.ultitools.annotations.Service
import com.ultikits.ultitools.annotations.Table
import com.ultikits.ultitools.annotations.Transactional
import com.ultikits.ultitools.annotations.UltiToolsModule
import com.ultikits.ultitools.interfaces.DataOperator
import com.ultikits.ultitools.kotlin.KotlinModule
import com.ultikits.ultitools.kotlin.ext.config
import com.ultikits.ultitools.kotlin.ext.firstOrNull
import com.ultikits.ultitools.kotlin.ext.where

/**
 * A module main class written as a normal class.
 *
 * The checks reject an `object` main class: the framework constructs it outside the bean
 * container, so the planned Kotlin extension point cannot serve it. [KotlinModule] adds a
 * module-lifetime coroutine scope; the plain `UltiToolsPlugin` base works too.
 */
@UltiToolsModule
class KotlinExampleModule : KotlinModule() {

    /** The module's configuration, resolved by type instead of by `::class.java`. */
    val settings: KotlinExampleConfig
        get() = config()

    /** Registers the module with the server. */
    override fun registerSelf(): Boolean = true
}

/** A configuration class with mutable settings, the shape the config layer can bind. */
@ConfigEntity("config/kotlin-example.yml")
class KotlinExampleConfig : AbstractConfigEntity("config/kotlin-example.yml") {

    /** A greeting the example command would send. */
    @ConfigEntry
    var greeting: String = "Hello from Kotlin"

    /** A mutable number setting. */
    @ConfigEntry
    var maxGreetings: Int = 10
}

/** A Kotlin entity in the supported shape: mutable columns, defaults and a no-arg constructor. */
@Table("ulti_kotlin_example_greetings")
class KotlinGreeting : BaseDataEntity<String>() {

    /** The stored message. */
    @Column("message")
    var message: String = ""
}

/**
 * A service whose transactional method is `open`.
 *
 * Kotlin classes and methods are final by default, and the framework's AOP needs to override the
 * method. This module enables the Kotlin all-open compiler plugin for `@Service` (see `pom.xml`),
 * so the source does not need `open`; `AopDiagnostics` still reports a module that forgets both.
 */
@Service
class KotlinGreetingService {

    /** The module's configuration, injected after construction. */
    @Autowired
    lateinit var config: KotlinExampleConfig

    /** Stores one greeting inside a framework transaction. */
    @Transactional
    fun record(operator: DataOperator<KotlinGreeting>, message: String): KotlinGreeting {
        val greeting = KotlinGreeting().apply { this.message = message }
        operator.insert(greeting)
        return greeting
    }

    /** Finds one greeting by its message, using a typed column instead of a string. */
    fun find(operator: DataOperator<KotlinGreeting>, message: String): KotlinGreeting? =
        operator.query()
            .where(KotlinGreeting::message)
            .eq(message)
            .firstOrNull()
}
