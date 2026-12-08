package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.abstracts.gui.declarative.core.Widget
import com.ultikits.ultitools.abstracts.gui.declarative.widgets.Container
import com.ultikits.ultitools.abstracts.gui.declarative.widgets.GridView
import com.ultikits.ultitools.abstracts.gui.declarative.widgets.ItemDisplay
import com.ultikits.ultitools.abstracts.gui.declarative.widgets.ItemSlotArea
import com.ultikits.ultitools.abstracts.gui.declarative.widgets.TextButton
import com.ultikits.ultitools.item.ItemSpec
import com.ultikits.ultitools.text.Text
import com.ultikits.ultitools.ui.SlotContainer

/**
 * Kotlin builders for the framework's declarative GUI widgets.
 *
 * Each function takes the widget's own builder as its lambda receiver, so every existing option
 * stays available and the result is a normal widget the framework renders:
 *
 * ```kotlin
 * val ui = container {
 *     child(textButton("Close") { slot(8); action { } })
 *     child(grid(columns = 7) { child(textButton("A") { slot(0) }) })
 * }
 * ```
 */

/**
 * A layout container built from [block].
 */
fun container(block: Container.Builder.() -> Unit = {}): Container =
    Container.builder().apply(block).build()

/**
 * A grid of [columns] columns starting at [startSlot], configured by [block].
 *
 * The cell type is [Unit] because the children are widgets; use the overload that takes
 * `items` when every cell is built from a model value.
 */
fun grid(
    columns: Int = 9,
    startSlot: Int = 0,
    block: GridView.Builder<Unit>.() -> Unit = {},
): GridView<Unit> = GridView.builder<Unit>()
    .columns(columns)
    .startSlot(startSlot)
    .apply(block)
    .build()

/**
 * A grid whose cells are built from [items] by [itemBuilder].
 */
fun <T> grid(
    items: List<T>,
    columns: Int = 9,
    startSlot: Int = 0,
    itemBuilder: (T) -> Widget,
): GridView<T> = GridView.builder<T>()
    .columns(columns)
    .startSlot(startSlot)
    .items(items) { itemBuilder(it) }
    .build()

/**
 * A text button showing [text], configured by [block].
 */
fun textButton(text: Text, block: TextButton.Builder.() -> Unit = {}): TextButton =
    TextButton.builder().text(text).apply(block).build()

/**
 * A text button showing plain [text].
 */
fun textButton(text: String, block: TextButton.Builder.() -> Unit = {}): TextButton =
    textButton(Text.plain(text), block)

/**
 * Runs [block] when the button is clicked.
 *
 * The framework's own `onClick` is overloaded with `Runnable` and `GridAction`, so a bare
 * `onClick { }` is ambiguous in Kotlin; `action { }` states the click-only case explicitly.
 */
fun TextButton.Builder.action(block: () -> Unit): TextButton.Builder = onClick(Runnable(block))

/**
 * An item display for [item], configured by [block].
 */
fun itemDisplay(item: ItemSpec, block: ItemDisplay.Builder.() -> Unit = {}): ItemDisplay =
    ItemDisplay.builder(item).apply(block).build()

/**
 * Runs [block] when the display is clicked.
 */
fun ItemDisplay.Builder.action(block: () -> Unit): ItemDisplay.Builder = onClick(Runnable(block))

/**
 * A read-only view of [container]'s contents, configured by [block].
 */
fun itemSlotArea(container: SlotContainer, block: ItemSlotArea.Builder.() -> Unit = {}): ItemSlotArea =
    ItemSlotArea.builder(container).apply(block).build()
