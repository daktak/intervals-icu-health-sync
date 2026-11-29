package icu.intervals.healthsync.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Fires at the configured morning slot (via AlarmManager exact alarm) and
 * enqueues the actual sync work through WorkManager (network constraint +
 * retry). Reschedules the next day's alarm so a reboot-less day still gets
 * a following alarm if the WorkManager path doesn't re-arm it.
 */
class SyncAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SyncScheduler.enqueueForegroundSync(context)
        SyncScheduler.scheduleNext(context, AppPreferences(context).morningSyncMinuteOfDay)
    }
}
