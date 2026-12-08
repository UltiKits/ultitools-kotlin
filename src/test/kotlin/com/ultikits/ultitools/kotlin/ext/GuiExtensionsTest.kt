package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.abstracts.gui.declarative.core.Widget
import com.ultikits.ultitools.abstracts.gui.declarative.widgets.Container
import com.ultikits.ultitools.abstracts.gui.declarative.widgets.TextButton
import com.ultikits.ultitools.text.Text
import com.ultikits.ultitools.ui.SlotContainer
import net.kyori.adventure.key.Key
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock

/** The declarative GUI builders keep the framework's builder options and structure. */
class GuiExtensionsTest {

    /** A container holds the built child and the button options are applied. */
    @Test
    fun buildsContainerWithTextButton() {
        val button = textButton("Close") {
            slot(8)
            action { }
        }
        val ui = container { child(button) }

        assertThat(ui.children).containsExactly(button)
        assertThat(button.text).isEqualTo(Text.plain("Close"))
        assertThat(button.slot).isEqualTo(8)
        assertThat(button.clickHandler).isNotNull()
    }

    /** A grid keeps its columns, start slot and children. */
    @Test
    fun buildsGrid() {
        val cell = textButton("A") { slot(0) }
        val grid = grid(columns = 7, startSlot = 1) { child(cell) }

        assertThat(grid.columns).isEqualTo(7)
        assertThat(grid.startSlot).isEqualTo(1)
        assertThat(grid.children).containsExactly(cell)
    }

    /** The items overload builds one widget per model value. */
    @Test
    fun buildsGridFromItems() {
        val grid = grid(items = listOf("a", "b"), columns = 9) { value ->
            textButton(value) { slot(0) }
        }

        assertThat(grid.children).hasSize(2)
        assertThat(grid.children.map { (it as TextButton).text })
            .containsExactly(Text.plain("a"), Text.plain("b"))
    }

    /** An item display keeps its icon and slot. */
    @Test
    fun buildsItemDisplay() {
        val icon = item(Key.key("minecraft", "chest")) { name("Backpack") }
        val display = itemDisplay(icon) { slot(4) }

        assertThat(display.icon).isSameAs(icon)
        assertThat(display.slot).isEqualTo(4)
    }

    /** A slot area keeps the requested range. */
    @Test
    fun buildsItemSlotArea() {
        val container = mock(SlotContainer::class.java)
        `when`(container.size()).thenReturn(9)

        val area = itemSlotArea(container) {
            firstIndex(0)
            count(9)
            startSlot(0)
        }

        assertThat(area.container).isSameAs(container)
        assertThat(area.count).isEqualTo(9)
        assertThat(area.startSlot).isEqualTo(0)
    }

    /** The plain-text overload and the implicit builder API stay usable. */
    @Test
    fun plainTextOverloadWorks() {
        val button: TextButton = textButton("OK") { slot(0) }
        val ui: Container = container { child(button) }
        val cell: Widget = button

        assertThat(ui.children.single()).isSameAs(cell)
        assertThat(button.text).isEqualTo(Text.plain("OK"))
    }
}
