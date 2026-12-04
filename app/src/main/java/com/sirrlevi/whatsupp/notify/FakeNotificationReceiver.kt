package com.sirrlevi.whatsupp.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fires the delayed demo notification. Nothing is received or sent. */
class FakeNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == FakeNotifier.ACTION_SHOW) FakeNotifier.show(context, FakeNotificationStore.load(context))
    }
}
