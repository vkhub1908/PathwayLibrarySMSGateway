package com.library.smsconsumer;

import android.Manifest;
import android.os.Build;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.style.ForegroundColorSpan;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int    PERM_CODE     = 100;
    private TextView            tvNextAlarm;
    private TextView            tvLogs;
    private ScrollView          scrollLogs;

    private final BroadcastReceiver logReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String msg  = intent.getStringExtra(ReminderService.EXTRA_LOG_MSG);
            String type = intent.getStringExtra(ReminderService.EXTRA_LOG_TYPE);
            appendLog(msg, type);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvNextAlarm = findViewById(R.id.tv_next_alarm);
        tvLogs      = findViewById(R.id.tv_logs);
        scrollLogs  = findViewById(R.id.scroll_logs);

        Button btnTestNow = findViewById(R.id.btn_test_now);

        // Request permissions
        requestPermissions();

        // Schedule the daily 8 AM alarm
        AlarmScheduler.schedule(this);
        updateNextAlarmLabel();

        // Test button — fires the job immediately without waiting for 8 AM
        btnTestNow.setOnClickListener(v -> {
            appendLog("Manual trigger — running now...", "info");
            Intent serviceIntent = new Intent(this, ReminderService.class);
            startService(serviceIntent);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(ReminderService.ACTION_LOG);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(logReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(logReceiver, filter);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterReceiver(logReceiver);
    }

    private void updateNextAlarmLabel() {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.set(java.util.Calendar.HOUR_OF_DAY, Config.ALARM_HOUR);
        cal.set(java.util.Calendar.MINUTE, Config.ALARM_MINUTE);
        cal.set(java.util.Calendar.SECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
            cal.add(java.util.Calendar.DAY_OF_YEAR, 1);
        }
        String date = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                .format(new Date(cal.getTimeInMillis()));
        tvNextAlarm.setText("Next run: " + date);
    }

    private void appendLog(String message, String type) {
        runOnUiThread(() -> {
            String time = new SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    .format(new Date());
            String line = "[" + time + "] " + message + "\n";

            int color;
            switch (type) {
                case "success": color = Color.parseColor("#10b981"); break;
                case "error":   color = Color.parseColor("#f43f5e"); break;
                default:        color = Color.parseColor("#8896b0"); break;
            }

            SpannableString span = new SpannableString(line);
            span.setSpan(new ForegroundColorSpan(color), 0, line.length(), 0);
            tvLogs.append(span);

            // Auto-scroll to bottom
            scrollLogs.post(() -> scrollLogs.fullScroll(ScrollView.FOCUS_DOWN));
        });
    }

    private void requestPermissions() {
        String[] perms = {
                Manifest.permission.SEND_SMS,
                Manifest.permission.READ_PHONE_STATE
        };
        boolean needRequest = false;
        for (String p : perms) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                needRequest = true;
                break;
            }
        }
        if (needRequest) {
            ActivityCompat.requestPermissions(this, perms, PERM_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERM_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "SMS permission granted", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "SMS permission denied — reminders won't work", Toast.LENGTH_LONG).show();
            }
        }
    }
}