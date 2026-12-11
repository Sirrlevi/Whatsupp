package com.sirrlevi.whatsupp

import com.sirrlevi.whatsupp.ui.WaChatItem
import com.sirrlevi.whatsupp.ui.nextDayStart
import com.sirrlevi.whatsupp.ui.previousDayStart
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatDayJumpTest {
    private fun day(label: String) = WaChatItem.Day(label)
    private fun row(id: String) = WaChatItem.Notice(id, "row $id", "", 0f)

    // 0 day A | 1-2 rows | 3 day B | 4-6 rows | 7 day C | 8 row | 9 day D | 10-11 rows
    private val items: List<WaChatItem> = listOf(
        day("A"), row("a1"), row("a2"),
        day("B"), row("b1"), row("b2"), row("b3"),
        day("C"), row("c1"),
        day("D"), row("d1"), row("d2")
    )

    @Test fun upFromInsideADayGoesToTheStartOfTheDayBeforeIt() {
        assertEquals(7, previousDayStart(items, 11)) // reading day D -> start of day C
        assertEquals(7, previousDayStart(items, 10))
        assertEquals(0, previousDayStart(items, 5)) // reading day B -> start of day A
        assertEquals(3, previousDayStart(items, 8)) // reading day C -> start of day B
    }

    @Test fun upFromTheDateChipItselfAlsoGoesToThePreviousDay() {
        assertEquals(7, previousDayStart(items, 9))
        assertEquals(3, previousDayStart(items, 7))
        assertEquals(0, previousDayStart(items, 3))
    }

    @Test fun upOnTheFirstDayGoesToTheVeryFirstRow() {
        assertEquals(0, previousDayStart(items, 2))
        assertEquals(0, previousDayStart(items, 1))
        assertEquals(0, previousDayStart(items, 0))
    }

    @Test fun downGoesToTheStartOfTheNextDay() {
        assertEquals(3, nextDayStart(items, 1))
        assertEquals(7, nextDayStart(items, 3))
        assertEquals(7, nextDayStart(items, 5))
        assertEquals(9, nextDayStart(items, 8))
    }

    @Test fun downOnTheLastDayGoesToTheLastRow() {
        assertEquals(11, nextDayStart(items, 9))
        assertEquals(11, nextDayStart(items, 10))
        assertEquals(11, nextDayStart(items, 11))
    }

    @Test fun anEmptyChatJumpsNowhere() {
        assertEquals(0, previousDayStart(emptyList(), 0))
        assertEquals(0, nextDayStart(emptyList(), 0))
    }

    @Test fun rowsBeforeTheFirstDateChipCountAsTheFirstDay() {
        val loose = listOf(row("x"), row("y"), day("B"), row("b1"))
        assertEquals(0, previousDayStart(loose, 1))
        assertEquals(0, previousDayStart(loose, 3))
        assertEquals(2, nextDayStart(loose, 0))
    }
}
