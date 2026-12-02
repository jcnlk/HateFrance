package com.github.noamm9.hatefrance.utils

internal class RollingMedian(private val capacity: Int) {
    init {
        require(capacity > 0)
    }

    private val samples = ArrayDeque<Long>(capacity)

    fun add(value: Long) {
        if (samples.size == capacity) samples.removeFirst()
        samples.addLast(value)
    }

    fun median(preferLower: Boolean = false): Long? {
        if (samples.isEmpty()) return null
        val index = if (preferLower) (samples.size - 1) / 2 else samples.size / 2
        return samples.sorted()[index]
    }

    fun clear() = samples.clear()
}
