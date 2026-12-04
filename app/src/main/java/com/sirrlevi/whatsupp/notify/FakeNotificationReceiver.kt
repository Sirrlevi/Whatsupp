package com.sirrlevi.whatsupp.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fires the delayed demo notification and handles its two buttons. Reply text is dropped: nothing is sent anywhere. */
class FakeNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            FakeNotifier.ACTION_SHOW -> FakeNotifier.show(context, FakeNotificationStore.load(context))
            FakeNotifier.ACTION_READ, FakeNotifier.ACTION_REPLY -> {
                val id = intent.getIntExtra(FakeNotifier.EXTRA_ID, -1)
                if (id >= 0) FakeNotifier.dismiss(context, id)
            }
        }
    }
}
