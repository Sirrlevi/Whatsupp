package com.sirrlevi.whatsupp

import com.sirrlevi.whatsupp.notify.FakeNotificationConfig
import com.sirrlevi.whatsupp.notify.FakeNotificationStore
import org.junit.Assert.assertEquals
import org.junit.Test

class FakeNotificationConfigTest {
    @Test fun summaryWordingMatchesGroupedNotification() {
        assertEquals("4 messages from 4 chats", FakeNotificationConfig.summaryText(4, 4))
        assertEquals("150 messages from 1 chat", FakeNotificationConfig.summaryText(150, 1))
        assertEquals("1 message from 1 chat", FakeNotificationConfig.summaryText(1, 1))
        assertEquals("1 message from 3 chats", FakeNotificationConfig.summaryText(1, 3))
    }

    @Test fun defaultIsFourMessagesFromFourChats() {
        assertEquals("4 messages from 4 chats", FakeNotificationConfig().summaryText())
    }

    @Test fun configRoundTripsThroughJson() {
        val c = FakeNotificationConfig(messageCount = 150, chatCount = 1, delaySeconds = 30, minutesAgo = 5, sound = false, vibrate = true, style = FakeNotificationConfig.STYLE_MESSAGE)
        assertEquals(c, FakeNotificationStore.fromJson(FakeNotificationStore.toJson(c)))
    }

    @Test fun oldStoredConfigGetsDefaultStyle() {
        val c = FakeNotificationStore.fromJson("{\"messages\":5,\"chats\":2}")
        assertEquals(FakeNotificationConfig.STYLE_GROUPED, c.style)
    }

    @Test fun storedCountsAreClamped() {
        val c = FakeNotificationStore.fromJson("{\"messages\":0,\"chats\":-3}")
        assertEquals(1, c.messageCount)
        assertEquals(1, c.chatCount)
    }
}
