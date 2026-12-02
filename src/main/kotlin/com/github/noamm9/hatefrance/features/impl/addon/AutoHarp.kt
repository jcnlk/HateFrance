package com.github.noamm9.hatefrance.features.impl.addon

import com.github.noamm9.config.types.SliderSetting
import com.github.noamm9.event.impl.ContainerEvent
import com.github.noamm9.event.impl.MainThreadPacketReceivedEvent
import com.github.noamm9.event.impl.PacketEvent
import com.github.noamm9.event.impl.WorldChangeEvent
import com.github.noamm9.event.priority.EventPriority
import com.github.noamm9.features.Feature
import com.github.noamm9.hatefrance.utils.ContainerUtils.activeContainer
import com.github.noamm9.hatefrance.utils.ContainerUtils.itemId
import com.github.noamm9.hatefrance.utils.ContainerUtils.serverItem
import com.github.noamm9.hatefrance.utils.RollingMedian
import com.github.noamm9.utils.ChatUtils.unformattedText
import com.github.noamm9.utils.GuiUtils.ButtonType.MIDDLE
import com.github.noamm9.utils.GuiUtils.clickSlot
import com.github.noamm9.utils.ServerUtils.currentPing
import com.github.noamm9.utils.location.LocationUtils.inSkyblock
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket
import net.minecraft.util.Util
import net.minecraft.world.inventory.ChestMenu
import net.minecraft.world.item.Items

object AutoHarp : Feature(
    name = "Auto Harp",
    description = "Automatically plays the selected song on Melody's Harp or a Personal Harp."
) {
    private val timingOffset by SliderSetting("Timing Offset", 0, -250, 250, 5, "ms")
        .withDescription("Adjusts the ping compensation. Positive values click later.")

    private const val HIT_ROW = 4
    private const val KEY_COUNT = 7
    private const val CHEST_COLUMNS = 9
    private const val FIRST_KEY_SLOT = HIT_ROW * CHEST_COLUMNS + 1
    private const val NO_DEADLINE = Long.MAX_VALUE
    private const val FRAME_BATCH_MS = 8L
    private const val FRAME_SETTLE_MS = 125L
    private const val MAX_PING_MS = 2000L
    private const val SAMPLE_COUNT = 5
    private const val MIN_STEP_MS = 35L
    private const val MAX_STEP_MS = 800L
    private const val PHASE_CORRECTION_MS = 25L
    private const val CLICK_MARGIN_MS = 35L

    private val clientDispatcher by lazy { mc.asCoroutineDispatcher() }
    private val pings = RollingMedian(SAMPLE_COUNT)
    private var song: Song? = null
    private class Song(val menu: ChestMenu) {
        val timing = HarpTiming()
        val updates = Channel<Unit>(Channel.CONFLATED)
        var playback: Job? = null
        var receivedAt = 0L
        var sampleAt = NO_DEADLINE
    }

    override fun init() {
        register<MainThreadPacketReceivedEvent.Post> {
            val containerId = when (val packet = event.packet) {
                is ClientboundContainerSetSlotPacket -> packet.containerId.takeIf {
                    packet.slot / CHEST_COLUMNS <= HIT_ROW && packet.slot % CHEST_COLUMNS in 1..KEY_COUNT
                }
                is ClientboundContainerSetContentPacket -> packet.containerId()
                else -> null
            }
            if (containerId != null) observe(containerId)
        }
        register<PacketEvent.Received>(EventPriority.LOWEST) {
            if (event.packet !is ClientboundPongResponsePacket) return@register
            val ping = currentPing
            if (ping in 1..MAX_PING_MS) mc.execute {
                if (!enabled) return@execute
                pings.add(ping)
                song?.updates?.trySend(Unit)
            }
        }
        register<ContainerEvent.Close> {
            if (event.screen.menu === song?.menu) stop()
        }
        register<WorldChangeEvent> {
            pings.clear()
            stop()
        }
    }

    override fun onDisable() {
        super.onDisable()
        pings.clear()
        stop()
    }

    private fun observe(containerId: Int) {
        val menu = harpMenu()?.takeIf { it.containerId == containerId } ?: return
        val current = song?.takeIf { it.menu === menu } ?: Song(menu).also {
            stop()
            song = it
            it.playback = scope.launch(clientDispatcher) { play(it) }
        }
        val now = Util.getMillis()
        if (current.sampleAt == NO_DEADLINE) current.receivedAt = now
        current.sampleAt = minOf(current.sampleAt, now + FRAME_BATCH_MS)
        current.updates.trySend(Unit)
    }

    private suspend fun play(current: Song) {
        while (harpMenu() === current.menu) {
            val now = Util.getMillis()
            if (now >= current.sampleAt) {
                val deadline = current.receivedAt + FRAME_SETTLE_MS
                val accepted = current.timing.update(readBoard(current.menu), current.receivedAt, now >= deadline)
                current.sampleAt = if (accepted) NO_DEADLINE else deadline
            }

            val nextAt = minOf(current.sampleAt, clickDueNotes(current.timing))
            if (nextAt == NO_DEADLINE) current.updates.receive()
            else withTimeoutOrNull((nextAt - Util.getMillis()).coerceAtLeast(1)) { current.updates.receive() }
        }
    }

    private fun clickDueNotes(timing: HarpTiming): Long {
        val ping = pings.median(preferLower = true)
            ?: currentPing.takeIf { it in 1..MAX_PING_MS } ?: 0L
        val offset = timingOffset.value.toLong()
        while (true) {
            val now = Util.getMillis()
            val click = timing.nextClick(now, ping, offset) ?: return NO_DEADLINE
            if (click.atMs > now) return click.atMs
            timing.markSent(click)
            for (key in 0 until KEY_COUNT) {
                if (click.keys and (1 shl key) != 0) clickSlot(FIRST_KEY_SLOT + key, MIDDLE)
            }
        }
    }

    private fun readBoard(menu: ChestMenu) = IntArray(HIT_ROW + 1) { row ->
        var keys = 0
        for (key in 0 until KEY_COUNT) {
            val item = menu.slots[row * CHEST_COLUMNS + key + 1].serverItem()
            val note = if (row == HIT_ROW) item.`is`(Items.QUARTZ_BLOCK) else item.itemId().endsWith("_wool")
            if (note) keys = keys or (1 shl key)
        }
        keys
    }

    private fun harpMenu(): ChestMenu? {
        if (!enabled || !inSkyblock || mc.gameMode == null) return null
        val screen = activeContainer() as? ContainerScreen ?: return null
        val menu = screen.menu
        return menu.takeIf {
            it.rowCount == 6 && screen.title.unformattedText.startsWith("Harp - ")
        }
    }

    private fun stop() {
        song?.playback?.cancel()
        song = null
    }

    private class HarpTiming {
        data class Click(val row: Int, val keys: Int, val atMs: Long)

        private var board = IntArray(HIT_ROW + 1)
        private val played = IntArray(HIT_ROW + 1)
        private val intervals = RollingMedian(SAMPLE_COUNT)
        private var lastUpdate = 0L
        private var frameAt = 0L
        private var stepMs = 0L
        private var resynced = false

        fun update(next: IntArray, atMs: Long, allowResync: Boolean): Boolean {
            if (board.contentEquals(next)) return true
            val elapsed = atMs - lastUpdate
            val estimatedRows = if (stepMs == 0L) 1L else (elapsed + stepMs / 2) / stepMs
            val rows = when {
                matchesShift(next, 1) -> 1
                estimatedRows in 2L..HIT_ROW.toLong() && matchesShift(next, estimatedRows.toInt()) ->
                    estimatedRows.toInt()
                allowResync -> 0
                else -> return false
            }

            resynced = rows == 0
            if (resynced) {
                played.fill(0)
                played[HIT_ROW] = board[HIT_ROW]
                frameAt = atMs
            } else {
                advanceClock(atMs, elapsed / rows, rows)
                played.copyInto(played, destinationOffset = rows, endIndex = played.size - rows)
                played.fill(0, toIndex = rows)
            }
            board = next
            lastUpdate = atMs
            return true
        }

        private fun matchesShift(next: IntArray, rows: Int): Boolean =
            (rows..HIT_ROW).all { next[it] == board[it - rows] }

        private fun advanceClock(atMs: Long, interval: Long, rows: Int) {
            val hadNotes = (0 until HIT_ROW).any { board[it] != 0 }
            val hadTempo = hadNotes && stepMs > 0
            if (hadNotes && interval in MIN_STEP_MS..MAX_STEP_MS) {
                intervals.add(interval)
                stepMs = intervals.median() ?: stepMs
            }

            val expected = frameAt + stepMs * rows
            frameAt = if (hadTempo) {
                atMs.coerceIn(expected - PHASE_CORRECTION_MS, expected + PHASE_CORRECTION_MS)
            } else atMs
        }

        fun nextClick(now: Long, ping: Long, offset: Long): Click? {
            val start = frameAt - ping + offset
            val margin = if (ping > 0) {
                minOf(stepMs / 2, CLICK_MARGIN_MS + ping / 2)
            } else minOf(stepMs / 3, CLICK_MARGIN_MS)
            for (row in HIT_ROW downTo 0) {
                val keys = board[row] and played[row].inv()
                if (keys == 0) continue
                if (stepMs == 0L || (resynced && row == HIT_ROW)) {
                    return if (row == HIT_ROW) Click(row, keys, now) else null
                }
                val windowStart = start + (HIT_ROW - row) * stepMs
                if (now < windowStart + stepMs) return Click(row, keys, windowStart + margin)
            }
            return null
        }

        fun markSent(click: Click) {
            played[click.row] = played[click.row] or click.keys
        }
    }
}
