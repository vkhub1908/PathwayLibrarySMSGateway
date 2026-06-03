package com.library.smsconsumer;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import java.util.Calendar;

/**
 * Schedules a daily alarm at the configured hour (default 8 AM IST).
 * On Android 12+ uses inexact alarm if exact alarm permission is not granted —
 * still fires within ~15 minutes of target time, which is fine for daily SMS reminders.
 */
public class AlarmScheduler {
    private static final String TAG      = "AlarmScheduler";
    private static final int    ALARM_ID = 1001;

    public static void schedule(Context context) {
        AlarmManager  am            = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pendingIntent = getPendingIntent(context);

        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, Config.ALARM_HOUR);
        calendar.set(Calendar.MINUTE,      Config.ALARM_MINUTE);
        calendar.set(Calendar.SECOND,      0);
        calendar.set(Calendar.MILLISECOND, 0);

        if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
            calendar.add(Calendar.DAY_OF_YEAR, 1);
        }

        long triggerAt = calendar.getTimeInMillis();

        // setAndAllowWhileIdle — no special permission needed, fires within ~15 min of target
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent);
        }

        Log.d(TAG, "Alarm scheduled for: " + calendar.getTime());
    }

    public static void cancel(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        am.cancel(getPendingIntent(context));
        Log.d(TAG, "Alarm cancelled");
    }

    private static PendingIntent getPendingIntent(Context context) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(context, ALARM_ID, intent, flags);
    }
}