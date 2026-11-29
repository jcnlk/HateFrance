package com.github.noamm9.hatefrance.features.impl.addon

import com.github.noamm9.config.types.RangeSliderSetting
import com.github.noamm9.config.types.SliderSetting
import com.github.noamm9.config.types.ToggleSetting
import com.github.noamm9.event.impl.TickEvent
import com.github.noamm9.features.Feature
import com.github.noamm9.utils.ChatUtils
import com.github.noamm9.utils.ChatUtils.unformattedText
import com.github.noamm9.utils.GuiUtils
import com.github.noamm9.utils.dungeons.DungeonListener.DualTime
import com.github.noamm9.utils.dungeons.DungeonListener.DualTime.Companion.minus
import com.github.noamm9.utils.items.ItemUtils.customData
import com.github.noamm9.utils.location.LocationUtils
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

// based on https://github.com/jcnlk/quoi/blob/multiversion/src/main/kotlin/quoi/module/impl/general/AutoBookCombine.kt
object AutoBookCombine : Feature(
    name = "Auto Book Combine",
    description = "Automatically combines matching enchanted books in the SkyBlock Anvil."
) {
    private val clickDelay by RangeSliderSetting("Click Delay", 200 to 250, 50, 1000, 10, "ms")
        .withDescription("Random delay between moving books into the anvil.")
    private val resultDelay by SliderSetting("Result Delay", 500, 100, 2000, 50, "ms")
        .withDescription("Delay before clicking the combine and result slot.")
    private val disableAfterFinish by ToggleSetting("Disable After Finish", true)
        .withDescription("Disables the feature after all matching books have been combined.")
    private val closeAfterFinish by ToggleSetting("Close After Finish")
        .withDescription("Closes the anvil after books have been combined.")

    private class Click(val slot: Int, val shift: Boolean, val delay: () -> Long)

    private val clicks = ArrayDeque<Click>()
    private var serverTicks = 0L
    private var lastClick = DualTime(0L)
    private var waitMs = 0L
    private var combined = false
    private var finished = false

    override fun init() {
        register<TickEvent.Server> { serverTicks++ }

        register<TickEvent.End> {
            val screen = currentAnvil() ?: return@register reset()
            if (finished || !delayPassed()) return@register

            if (clicks.isEmpty()) {
                val (first, second) = findBookPair(screen) ?: return@register finish()
                val result = { resultDelay.value.toLong() }
                clicks += Click(first, true, ::randomClickDelay)
                clicks += Click(second, true, result)
                // the first click combines the books, the second one takes the result
                clicks += Click(RESULT_SLOT, false, result)
                clicks += Click(RESULT_SLOT, false, result)
                combined = true
            }

            val click = clicks.removeFirst()
            GuiUtils.clickSlot(click.slot, GuiUtils.ButtonType.LEFT, click.shift)
            waitFor(click.delay())
        }
    }

    override fun onDisable() {
        reset()
        super.onDisable()
    }

    private fun finish() {
        finished = true
        if (!combined) return
        ChatUtils.modMessage("&aFinished combining books.")
        if (closeAfterFinish.value) mc.player?.closeContainer()
        if (disableAfterFinish.value && enabled) toggle()
    }

    /**
     * Menu slot indices of two player inventory books with the same single enchantment and level
     */
    private fun findBookPair(screen: AbstractContainerScreen<*>): Pair<Int, Int>? {
        val inventory = mc.player?.inventory ?: return null
        val firstSlots = mutableMapOf<Pair<String, Int>, Int>()
        for (slot in screen.menu.slots) {
            if (slot.container !== inventory) continue
            val enchant = slot.item.singleEnchantment() ?: continue
            val first = firstSlots.putIfAbsent(enchant, slot.index)
            if (first != null) return first to slot.index
        }
        return null
    }

    /**
     * Enchantment id and level of a book with one enchantment that can still be combined
     */
    private fun ItemStack.singleEnchantment(): Pair<String, Int>? {
        if (item != Items.ENCHANTED_BOOK) return null
        val enchantments = customData.getCompound("enchantments").orElse(null) ?: return null
        val id = enchantments.keySet().singleOrNull() ?: return null
        val level = enchantments.getInt(id).orElse(null) ?: return null
        // hypixel doesn't combine books past these levels
        if (level == 5 || level == 10) return null
        return id to level
    }

    private fun currentAnvil(): AbstractContainerScreen<*>? {
        if (!LocationUtils.inSkyblock) return null
        val screen = mc.gui.screen() as? AbstractContainerScreen<*> ?: return null
        if (mc.player?.containerMenu !== screen.menu || screen.title.unformattedText != "Anvil") return null
        return screen
    }

    private fun reset() {
        clicks.clear()
        combined = false
        finished = false
        // wait before the first click after the anvil opens
        waitFor(randomClickDelay())
    }

    private fun waitFor(ms: Long) {
        lastClick = DualTime(serverTicks)
        waitMs = ms
    }

    /**
     * Both the real time and the server ticks have to pass, so server lag doesn't speed up clicks
     */
    private fun delayPassed(): Boolean {
        val elapsed = DualTime(serverTicks) - lastClick
        return elapsed.real >= waitMs && elapsed.ticks >= waitMs / MS_PER_TICK
    }

    private fun randomClickDelay() = (clickDelay.start..clickDelay.end).random().toLong()

    private const val RESULT_SLOT = 22
    private const val MS_PER_TICK = 50L
}
