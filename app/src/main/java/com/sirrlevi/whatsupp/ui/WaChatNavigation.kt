package com.sirrlevi.whatsupp.ui

/*
 * Jumping between the days ("phases") of a chat. A day starts at its date chip; the scroll arrows use these to hop
 * from where the person is reading to the first message of the previous or next day.
 */

/** Index of the date chip that opens the day the row at [index] belongs to (0 when there is no chip above it). */
private fun dayStartOf(items: List<WaChatItem>, index: Int): Int {
    var i = index.coerceIn(0, items.lastIndex)
    while (i > 0 && items[i] !is WaChatItem.Day) i--
    return i
}

/**
 * Where the up arrow goes: the start (date chip) of the day before the one the top visible row [firstVisible]
 * belongs to, or the very first row when the person is already on the first day.
 */
internal fun previousDayStart(items: List<WaChatItem>, firstVisible: Int): Int {
    if (items.isEmpty()) return 0
    val current = dayStartOf(items, firstVisible)
    return if (current == 0) 0 else dayStartOf(items, current - 1)
}

/**
 * Where the down arrow goes: the start (date chip) of the next day after the top visible row [firstVisible],
 * or the last row when there is no later day.
 */
internal fun nextDayStart(items: List<WaChatItem>, firstVisible: Int): Int {
    if (items.isEmpty()) return 0
    val from = firstVisible.coerceIn(0, items.lastIndex)
    for (i in from + 1..items.lastIndex) if (items[i] is WaChatItem.Day) return i
    return items.lastIndex
}
