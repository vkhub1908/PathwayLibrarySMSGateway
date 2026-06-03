package com.library.smsconsumer;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Foreground service that:
 * 1. Calls GET /api/Dashboard
 * 2. Filters expiringStudents where remainingDays == 3
 * 3. Sends SMS to each student
 * 4. Broadcasts results to MainActivity for log display
 * 5. Stops itself when done
 */
public class ReminderService extends Service {
    private static final String TAG           = "ReminderService";
    public  static final String ACTION_LOG    = "com.library.smsconsumer.LOG";
    public  static final String EXTRA_LOG_MSG = "log_message";
    public  static final String EXTRA_LOG_TYPE= "log_type"; // "info" | "success" | "error"

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        new Thread(() -> {
            runJob();
            stopSelf();
        }).start();
        return START_NOT_STICKY;
    }

    private void runJob() {
        log("Job started — logging in...", "info");
        try {
            // Step 1 — get a fresh token
            String token = login();
            if (token == null) {
                log("Login failed. Check credentials in Config.java.", "error");
                return;
            }
            log("Login successful.", "info");

            // Step 2 — fetch Dashboard
            log("Fetching Dashboard data...", "info");
            String response = fetchDashboard(token);
            if (response == null) {
                log("Failed to reach backend. Check BASE_URL in Config.java.", "error");
                return;
            }

            JSONObject root     = new JSONObject(response);
            JSONObject students = root.getJSONObject("students");
            JSONArray  expiring = students.getJSONArray("expiringStudents");

            int total  = expiring.length();
            int target = 0;

            for (int i = 0; i < total; i++) {
                JSONObject student     = expiring.getJSONObject(i);
                int        remaining   = student.getInt("remainingDays");
                if (remaining != 3) continue;

                target++;
                String name    = student.getString("name");
                String mobile  = student.getString("mobile");
                String seat    = String.valueOf(student.getInt("seatNumber"));
                String shift   = student.getString("shiftType");
                String message = buildMessage(name, seat, shift);

                log("Sending to " + name + " (" + mobile + ")", "info");
                try {
                    SmsHelper.sendSms(this, "+91" + mobile, message);
                    log("✓ SMS sent to " + name, "success");
                } catch (Exception e) {
                    log("✗ Failed for " + name + ": " + e.getMessage(), "error");
                }
            }

            if (target == 0) {
                log("No students expiring in exactly 3 days today.", "info");
            } else {
                log("Done. Sent " + target + " reminder(s).", "success");
            }

        } catch (Exception e) {
            log("Error: " + e.getMessage(), "error");
            Log.e(TAG, "Job failed", e);
        }
    }

    private String login() {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(Config.LOGIN_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);

            String body = "{\"username\":\"" + Config.USERNAME + "\",\"password\":\"" + Config.PASSWORD + "\"}";
            conn.getOutputStream().write(body.getBytes());

            int code = conn.getResponseCode();
            if (code != 200) {
                log("Login returned HTTP " + code, "error");
                return null;
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();

            JSONObject json = new JSONObject(sb.toString());
            return json.getString("token");

        } catch (Exception e) {
            Log.e(TAG, "Login error", e);
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private String fetchDashboard(String token) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(Config.DASHBOARD_URL);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Authorization", "Bearer " + token);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(15000);

            int code = conn.getResponseCode();
            if (code != 200) {
                log("Dashboard API returned HTTP " + code, "error");
                return null;
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();
            return sb.toString();

        } catch (Exception e) {
            Log.e(TAG, "HTTP error", e);
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private String buildMessage(String name, String seat, String shift) {
        return "Greetings from Pathway Library!\n\n" +
                "Dear " + name + ", your library seat " + seat +
                " (" + shift + " shift) is expiring in 3 days. " +
                "Kindly renew your plan at the earliest to retain your seat. " +
                "Please note that once your plan expires, your seat may be reassigned.\n\n" +
                "Thank you!\n— Pathway Library";
    }

    private void log(String message, String type) {
        Log.d(TAG, "[" + type.toUpperCase() + "] " + message);
        Intent broadcast = new Intent(ACTION_LOG);
        broadcast.putExtra(EXTRA_LOG_MSG,  message);
        broadcast.putExtra(EXTRA_LOG_TYPE, type);
        sendBroadcast(broadcast);
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}