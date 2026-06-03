package com.library.smsconsumer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class ReminderReceiver extends BroadcastReceiver {
    private static final String TAG = "ReminderReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        Log.d(TAG, "Alarm received — starting ReminderService");
        Intent serviceIntent = new Intent(context, ReminderService.class);
        context.startService(serviceIntent);
    }
}