package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.abstracts.AbstractConfigEntity
import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.abstracts.data.BaseDataEntity
import com.ultikits.ultitools.annotations.ConfigEntity
import com.ultikits.ultitools.annotations.ConfigEntry
import com.ultikits.ultitools.annotations.Table
import com.ultikits.ultitools.context.SimpleContainer
import com.ultikits.ultitools.interfaces.DataOperator
import com.ultikits.ultitools.scheduling.Scheduler
import com.ultikits.ultitools.text.Messages
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock

/** Reified accessors for a module's configuration and services. */
class PluginExtensionsTest {

    /** A configuration class for the delegation test. */
    @ConfigEntity("kt_ext_plugin.yml")
    class TestConfig : AbstractConfigEntity("kt_ext_plugin.yml") {
        /** A setting, so the class has the shape a real configuration has. */
        @ConfigEntry
        var greeting: String = "hi"
    }

    /** An entity type for the data-operator test. */
    @Table("kt_ext_plugin_entity")
    class TestEntity : BaseDataEntity<String>()

    /** `config<T>()` reads the registered configuration by type. */
    @Test
    fun readsTypedConfiguration() {
        val plugin = mock(UltiToolsPlugin::class.java)
        val config = mock(TestConfig::class.java)
        `when`(plugin.getConfig(TestConfig::class.java)).thenReturn(config)

        assertThat(plugin.config<TestConfig>()).isSameAs(config)
    }

    /** A missing configuration fails with the type and the registration hint. */
    @Test
    fun reportsMissingConfiguration() {
        val plugin = mock(UltiToolsPlugin::class.java)
        `when`(plugin.getConfig(TestConfig::class.java)).thenReturn(null)

        assertThatThrownBy { plugin.config<TestConfig>() }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining(TestConfig::class.java.name)
            .hasMessageContaining("@ConfigEntity")
    }

    /** `dataOperator<T>()` reads the operator by entity type. */
    @Test
    @Suppress("UNCHECKED_CAST")
    fun readsTypedDataOperator() {
        val plugin = mock(UltiToolsPlugin::class.java)
        val operator = mock(DataOperator::class.java) as DataOperator<TestEntity>
        `when`(plugin.getDataOperator(TestEntity::class.java)).thenReturn(operator)

        assertThat(plugin.dataOperator<TestEntity>()).isSameAs(operator)
    }

    /** The scheduler is resolved from the module's own container. */
    @Test
    fun resolvesSchedulerFromContext() {
        val plugin = mock(UltiToolsPlugin::class.java)
        val context = mock(SimpleContainer::class.java)
        val scheduler = mock(Scheduler::class.java)
        `when`(plugin.context).thenReturn(context)
        `when`(context.getBean(Scheduler::class.java)).thenReturn(scheduler)

        assertThat(plugin.scheduler).isSameAs(scheduler)
    }

    /** A container without a scheduler fails with the module's name. */
    @Test
    fun reportsMissingScheduler() {
        val plugin = mock(UltiToolsPlugin::class.java)
        `when`(plugin.pluginName).thenReturn("Example")
        `when`(plugin.context).thenReturn(mock(SimpleContainer::class.java))

        assertThatThrownBy { plugin.scheduler }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining("Example")
            .hasMessageContaining("Scheduler")
    }

    /** The messages view is resolved from the module's own container. */
    @Test
    fun resolvesMessagesFromContext() {
        val plugin = mock(UltiToolsPlugin::class.java)
        val context = mock(SimpleContainer::class.java)
        val messages = mock(Messages::class.java)
        `when`(plugin.context).thenReturn(context)
        `when`(context.getBean(Messages::class.java)).thenReturn(messages)

        assertThat(plugin.messages).isSameAs(messages)
    }
}
