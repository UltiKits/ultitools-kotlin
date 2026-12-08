package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.item.ItemSpec
import com.ultikits.ultitools.text.Text
import net.kyori.adventure.key.Key
import org.bukkit.Material

/**
 * Kotlin builders for [ItemSpec].
 *
 * ```kotlin
 * val icon = item(Material.CHEST) {
 *     name("Backpack")
 *     lore("Right-click to open", "Shift-click to move")
 *     amount(1)
 * }
 * ```
 */

/**
 * An item spec for [material], configured by [block].
 */
fun item(material: Material, block: ItemSpec.Builder.() -> Unit = {}): ItemSpec =
    ItemSpec.builder(material).apply(block).build()

/**
 * An item spec for the item model [key], configured by [block].
 */
fun item(key: Key, block: ItemSpec.Builder.() -> Unit = {}): ItemSpec =
    ItemSpec.builder(key).apply(block).build()

/**
 * Sets a plain-text display name.
 */
fun ItemSpec.Builder.name(plain: String): ItemSpec.Builder = name(Text.plain(plain))

/**
 * Adds lore lines.
 */
fun ItemSpec.Builder.lore(vararg lines: Text): ItemSpec.Builder = lore(lines.toList())

/**
 * Adds plain-text lore lines.
 */
fun ItemSpec.Builder.lore(vararg lines: String): ItemSpec.Builder = lore(lines.map { Text.plain(it) })
