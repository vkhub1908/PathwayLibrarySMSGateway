package com.library.smsconsumer;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.telephony.SmsManager;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.util.Log;

import androidx.core.app.ActivityCompat;

import java.util.ArrayList;
import java.util.List;

public class SmsHelper {
    private static final String TAG          = "SmsHelper";
    private static final String ACTION_SENT  = "com.library.smsconsumer.SMS_SENT";
    private static final String ACTION_DELIV = "com.library.smsconsumer.SMS_DELIVERED";
    // Unregister receivers after 30s if callbacks haven't fired
    private static final long   RECEIVER_TIMEOUT_MS = 30_000;

    public static void sendSms(Context context, String phoneNumber, String message) {
        try {
            SmsManager smsManager = getSmsManager(context);
            if (smsManager == null) {
                Log.e(TAG, "SmsManager is null — no SIM found");
                throw new RuntimeException("No SIM card available");
            }

            ArrayList<String> parts     = smsManager.divideMessage(message);
            int               partCount = parts.size();
            Log.d(TAG, "Sending " + partCount + " part(s) to " + phoneNumber);

            ArrayList<PendingIntent> sentPIs      = new ArrayList<>();
            ArrayList<PendingIntent> deliveredPIs = new ArrayList<>();

            int piFlags = PendingIntent.FLAG_ONE_SHOT |
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);

            Handler handler = new Handler(Looper.getMainLooper());

            for (int i = 0; i < partCount; i++) {
                final int idx = i;

                String sentAction  = ACTION_SENT  + "_" + i + "_" + System.currentTimeMillis();
                String delivAction = ACTION_DELIV + "_" + i + "_" + System.currentTimeMillis();

                // ── Sent receiver ──
                BroadcastReceiver sentReceiver = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context ctx, Intent intent) {
                        switch (getResultCode()) {
                            case Activity.RESULT_OK:
                                Log.d(TAG, "✓ Part " + idx + " SENT to " + phoneNumber);
                                break;
                            case SmsManager.RESULT_ERROR_GENERIC_FAILURE:
                                Log.e(TAG, "✗ Part " + idx + " GENERIC FAILURE to " + phoneNumber);
                                break;
                            case SmsManager.RESULT_ERROR_NO_SERVICE:
                                Log.e(TAG, "✗ Part " + idx + " NO SERVICE");
                                break;
                            case SmsManager.RESULT_ERROR_NULL_PDU:
                                Log.e(TAG, "✗ Part " + idx + " NULL PDU");
                                break;
                            case SmsManager.RESULT_ERROR_RADIO_OFF:
                                Log.e(TAG, "✗ Part " + idx + " RADIO OFF");
                                break;
                            default:
                                Log.e(TAG, "✗ Part " + idx + " FAILED code=" + getResultCode());
                        }
                        try { ctx.unregisterReceiver(this); } catch (Exception ignored) {}
                    }
                };

                // ── Delivered receiver ──
                BroadcastReceiver delivReceiver = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context ctx, Intent intent) {
                        Log.d(TAG, "✓ Part " + idx + " DELIVERED to " + phoneNumber);
                        try { ctx.unregisterReceiver(this); } catch (Exception ignored) {}
                    }
                };

                // Register with correct flag for Android 13+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(sentReceiver,  new IntentFilter(sentAction),  Context.RECEIVER_NOT_EXPORTED);
                    context.registerReceiver(delivReceiver, new IntentFilter(delivAction), Context.RECEIVER_NOT_EXPORTED);
                } else {
                    context.registerReceiver(sentReceiver,  new IntentFilter(sentAction));
                    context.registerReceiver(delivReceiver, new IntentFilter(delivAction));
                }

                // Auto-unregister after timeout to prevent leak if broadcast never fires
                handler.postDelayed(() -> {
                    try { context.unregisterReceiver(sentReceiver);  } catch (Exception ignored) {}
                    try { context.unregisterReceiver(delivReceiver); } catch (Exception ignored) {}
                }, RECEIVER_TIMEOUT_MS);

                sentPIs.add(PendingIntent.getBroadcast(context, i,
                        new Intent(sentAction), piFlags));
                deliveredPIs.add(PendingIntent.getBroadcast(context, i + 100,
                        new Intent(delivAction), piFlags));
            }

            if (partCount == 1) {
                smsManager.sendTextMessage(phoneNumber, null, parts.get(0),
                        sentPIs.get(0), deliveredPIs.get(0));
            } else {
                smsManager.sendMultipartTextMessage(phoneNumber, null, parts,
                        sentPIs, deliveredPIs);
            }

            Log.d(TAG, "SMS dispatch complete for " + phoneNumber);

        } catch (Exception e) {
            Log.e(TAG, "sendSms exception: " + e.getMessage(), e);
            throw new RuntimeException(e.getMessage());
        }
    }

    private static SmsManager getSmsManager(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SmsManager sm = context.getSystemService(SmsManager.class);
            if (sm != null) return sm;
        }

        try {
            SubscriptionManager subManager =
                    (SubscriptionManager) context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE);

            if (subManager != null) {
                int defaultSubId = SubscriptionManager.INVALID_SUBSCRIPTION_ID;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    defaultSubId = SubscriptionManager.getDefaultSmsSubscriptionId();
                }
                if (defaultSubId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                    return SmsManager.getSmsManagerForSubscriptionId(defaultSubId);
                }

                if (ActivityCompat.checkSelfPermission(context,
                        android.Manifest.permission.READ_PHONE_STATE)
                        == PackageManager.PERMISSION_GRANTED) {
                    List<SubscriptionInfo> sims = subManager.getActiveSubscriptionInfoList();
                    if (sims != null && !sims.isEmpty()) {
                        return SmsManager.getSmsManagerForSubscriptionId(
                                sims.get(0).getSubscriptionId());
                    }
                }
            }
        } catch (Exception e) {
            Log.w(TAG, "SubscriptionManager fallback: " + e.getMessage());
        }

        return SmsManager.getDefault();
    }
}