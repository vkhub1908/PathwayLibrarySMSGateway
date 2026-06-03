package com.library.smsconsumer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Reschedules the 8 AM alarm after phone reboot.
 * AlarmManager alarms are cleared on reboot — this restores them.
 */
public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "BootReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            Log.d(TAG, "Boot completed — rescheduling alarm");
            AlarmScheduler.schedule(context);
        }
    }
}