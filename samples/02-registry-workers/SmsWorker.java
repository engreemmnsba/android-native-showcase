// Sample from an offline family & aid registry app (native Android, Java) by Reem Mansour.
// Bulk SMS from the device's own SIM, run as a foreground WorkManager job: it checks the SEND_SMS
// permission, sends messages one by one with a configurable delay, shows progress in a notification,
// can be cancelled, and saves the numbers that failed to a CSV file in Downloads (SmsWorkerUtils).
// Trimmed slightly. Notification text translated to English.
package com.example.registry;

import android.content.Context;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.telephony.SmsManager;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.work.ForegroundInfo;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.ArrayList;
import java.util.List;

public class SmsWorker extends Worker {

    public SmsWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();

        // 1) Inputs
        String[] numbersArr = getInputData().getStringArray("KEY_NUMBERS");
        String message = getInputData().getString("KEY_MESSAGE");
        long delayMs = getInputData().getLong("KEY_DELAY_MS", 2500L);

        if (numbersArr == null || numbersArr.length == 0 || message == null || message.trim().isEmpty()) {
            return Result.failure();
        }
        final List<String> numbers = new ArrayList<>();
        for (String n : numbersArr) {
            if (n != null && !n.trim().isEmpty()) numbers.add(n.trim());
        }
        if (numbers.isEmpty()) return Result.failure();

        // 2) Run in the foreground with a progress notification
        NotificationCompat.Builder nb = new NotificationCompat.Builder(ctx, MyApp.SMS_CH_ID)
                .setContentTitle("Sending bulk messages")
                .setContentText("Preparing...")
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setProgress(numbers.size(), 0, false);
        setForegroundAsync(new ForegroundInfo(1001, nb.build()));

        // 3) Stop if SEND_SMS is not granted
        if (ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.SEND_SMS)
                != PackageManager.PERMISSION_GRANTED) {
            return Result.failure();
        }

        final SmsManager sms = SmsManager.getDefault();
        final List<String> failed = new ArrayList<>();
        int sent = 0;
        final int total = numbers.size();

        // 4) Send one by one and update progress
        for (int i = 0; i < total; i++) {
            if (isStopped()) break; // the job was cancelled

            String num = numbers.get(i);
            try {
                ArrayList<String> parts = sms.divideMessage(message);   // long messages -> multipart
                sms.sendMultipartTextMessage(num, null, parts, null, null);
            } catch (Exception e) {
                failed.add(num);
            }
            sent++;

            nb.setContentText("Sending: " + sent + " / " + total).setProgress(total, sent, false);
            setForegroundAsync(new ForegroundInfo(1001, nb.build()));

            // Delay between messages to stay within carrier limits
            try { Thread.sleep(Math.max(0L, delayMs)); } catch (InterruptedException ignored) { }
        }

        // 5) Save failed numbers to a CSV in Downloads (MediaStore on API 29+, file path below)
        Uri failedUri = failed.isEmpty() ? null : SmsWorkerUtils.saveFailedNumbers(ctx, failed);

        // 6) Final notification
        String doneText = failed.isEmpty()
                ? "Sent to " + sent + " numbers."
                : "Sent to " + (sent - failed.size()) + ", failed " + failed.size()
                  + (failedUri != null ? " (failed numbers saved to a file)." : "");
        NotificationCompat.Builder done = new NotificationCompat.Builder(ctx, MyApp.SMS_CH_ID)
                .setContentTitle("Messages finished")
                .setContentText(doneText)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setAutoCancel(true);
        setForegroundAsync(new ForegroundInfo(1001, done.build()));

        return Result.success();
    }
}
