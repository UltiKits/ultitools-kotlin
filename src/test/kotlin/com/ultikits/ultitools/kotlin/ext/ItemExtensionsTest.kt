package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.text.Text
import net.kyori.adventure.key.Key
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** The ItemSpec DSL maps to the framework's builder. */
class ItemExtensionsTest {

    /** An item keeps its name, lore and amount. */
    @Test
    fun buildsItem() {
        val spec = item(Key.key("minecraft", "chest")) {
            name("Backpack")
            lore("Right-click to open", "Shift-click to move")
            amount(3)
        }

        assertThat(spec.itemType()).isEqualTo(Key.key("minecraft", "chest"))
        assertThat(spec.name()).isEqualTo(Text.plain("Backpack"))
        assertThat(spec.lore()).containsExactly(
            Text.plain("Right-click to open"),
            Text.plain("Shift-click to move"),
        )
        assertThat(spec.amount()).isEqualTo(3)
    }

    /** The Text overload keeps the framework's own name type. */
    @Test
    fun acceptsTextLore() {
        val spec = item(Key.key("minecraft", "stone")) {
            name(Text.plain("Stone"))
            lore(Text.plain("line"))
        }

        assertThat(spec.name()).isEqualTo(Text.plain("Stone"))
        assertThat(spec.lore()).containsExactly(Text.plain("line"))
    }
}
