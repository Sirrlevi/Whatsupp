package com.sirrlevi.whatsupp

import com.sirrlevi.whatsupp.notify.FakeChat
import com.sirrlevi.whatsupp.notify.FakeNotificationConfig
import com.sirrlevi.whatsupp.notify.FakeNotificationStore
import org.junit.Assert.assertEquals
import org.junit.Test

class FakeNotificationConfigTest {
    @Test fun summaryWordingMatchesGroupedNotification() {
        assertEquals("4 messages from 4 chats", FakeNotificationConfig.summaryText(4, 4))
        assertEquals("5 messages from 2 chats", FakeNotificationConfig.summaryText(5, 2))
        assertEquals("3 new messages", FakeNotificationConfig.summaryText(3, 1))
        assertEquals("1 new message", FakeNotificationConfig.summaryText(1, 1))
        assertEquals("", FakeNotificationConfig.summaryText(0, 0))
    }

    @Test fun defaultsGiveFourMessagesFromFourChats() {
        assertEquals("4 messages from 4 chats", FakeNotificationConfig().summaryText())
    }

    @Test fun blankChatsAndLinesAreIgnored() {
        val c = FakeNotificationConfig(chats = listOf(FakeChat("Rahul", listOf("Hi", "", "Kya h")), FakeChat("", listOf("x")), FakeChat("Priya", listOf(" "))))
        assertEquals(1, c.activeChats.size)
        assertEquals(2, c.totalMessages)
        assertEquals("2 new messages", c.summaryText())
    }

    @Test fun configRoundTripsThroughJson() {
        val c = FakeNotificationConfig(
            chats = listOf(FakeChat("A", listOf("one", "two")), FakeChat("B", listOf("three"))),
            delaySeconds = 30, minutesAgo = 5, sound = false, vibrate = true, showActions = false
        )
        assertEquals(c, FakeNotificationStore.fromJson(FakeNotificationStore.toJson(c)))
    }
}
