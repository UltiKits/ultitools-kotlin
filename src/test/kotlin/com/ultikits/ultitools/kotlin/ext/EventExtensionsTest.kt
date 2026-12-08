package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.entities.Subscription
import com.ultikits.ultitools.events.EventBus
import com.ultikits.ultitools.events.EventPriority
import com.ultikits.ultitools.events.ModuleEvent
import java.util.function.Consumer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.ArgumentMatchers.isNull
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify

/** Reified event subscriptions. */
class EventExtensionsTest {

    /** A module event for the subscription test. */
    class FakeEvent : ModuleEvent()

    /** The reified overload forwards every option and the consumer. */
    @Test
    @Suppress("UNCHECKED_CAST")
    fun forwardsOptionsAndConsumer() {
        val bus = mock(EventBus::class.java)
        val subscription = mock(Subscription::class.java)
        val plugin = mock(UltiToolsPlugin::class.java)
        `when`(
            bus.subscribe(
                eq(FakeEvent::class.java),
                eq(EventPriority.HIGH),
                eq(true),
                eq("module"),
                eq(plugin),
                any(),
            ),
        ).thenReturn(subscription)

        val received = mutableListOf<FakeEvent>()
        val result = bus.subscribe<FakeEvent>(EventPriority.HIGH, true, "module", plugin) { received += it }

        assertThat(result).isSameAs(subscription)
        val consumerCaptor = ArgumentCaptor.forClass(Consumer::class.java) as ArgumentCaptor<Consumer<FakeEvent>>
        verify(bus).subscribe(
            eq(FakeEvent::class.java),
            eq(EventPriority.HIGH),
            eq(true),
            eq("module"),
            eq(plugin),
            consumerCaptor.capture(),
        )
        consumerCaptor.value.accept(FakeEvent())
        assertThat(received).hasSize(1)
    }

    /** The defaults are the framework's normal priority and no owner filter. */
    @Test
    fun usesFrameworkDefaults() {
        val bus = mock(EventBus::class.java)
        val subscription = mock(Subscription::class.java)
        `when`(
            bus.subscribe(
                eq(FakeEvent::class.java),
                eq(EventPriority.NORMAL),
                eq(false),
                isNull(),
                isNull(),
                any(),
            ),
        ).thenReturn(subscription)

        val result = bus.subscribe<FakeEvent> { }

        assertThat(result).isSameAs(subscription)
        verify(bus).subscribe(
            eq(FakeEvent::class.java),
            eq(EventPriority.NORMAL),
            eq(false),
            isNull(),
            isNull(),
            any(),
        )
    }
}
