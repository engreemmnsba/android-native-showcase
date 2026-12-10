// Sample from an offline family & aid registry app (native Android, Java) by Reem Mansour.
// A WorkManager worker that exports the whole local database to a dated Excel file (Apache POI),
// keeps only the last 7 backups, and shows a notification with the result. Trimmed: the long
// column-by-column export is shortened. Comments and notification text translated to English.
package com.example.registry;

import static com.example.registry.MyApp.BACKUP_CHANNEL_ID;

import android.content.Context;
import android.os.Environment;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class BackupWorker extends Worker {

    public BackupWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        try {
            // 1) Target file: Downloads/FamilyAppBackups/backup_yyyy_MM_dd.xlsx
            String today = new SimpleDateFormat("yyyy_MM_dd", Locale.getDefault())
                    .format(System.currentTimeMillis());
            File dir = new File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    "FamilyAppBackups");
            if (!dir.exists()) dir.mkdirs();
            File outFile = new File(dir, "backup_" + today + ".xlsx");

            // 2) Write the workbook
            int familiesCount = exportAll(outFile);

            // 3) Keep only the last 7 backups
            cleanupOldBackups(dir, 7);

            // 4) Success notification
            notifyUser("Backup created", "Families: " + familiesCount + "\n" + outFile.getAbsolutePath());
            return Result.success();

        } catch (Exception e) {
            notifyUser("Backup failed", e.getMessage());
            return Result.failure();
        }
    }

    private int exportAll(File outFile) throws Exception {
        AppDataBase db = DataBaseClient.getINSTANCE(getApplicationContext()).appDataBase();

        // Synchronous DAO call: we are already on a background thread inside the Worker
        List<Family> families = db.familyDao().getAllFamiliesSync();

        try (Workbook wb = new XSSFWorkbook()) {
            Sheet sheet = wb.createSheet("ExportedFamilies");

            // Column headers are built in one place (SettingFragmentHeaders)
            List<String> headers = SettingFragmentHeaders.build();
            Row header = sheet.createRow(0);
            for (int c = 0; c < headers.size(); c++) header.createCell(c).setCellValue(headers.get(c));

            int r = 1;
            for (Family f : families) {
                Row row = sheet.createRow(r++);
                List<Person> members = db.personDao().getPersonsForFamilySync(f.id);
                // ... household columns, then up to 10 members x 6 columns each
                writeFamilyRow(row, f, members);
            }

            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                wb.write(fos);
            }
        }
        return families.size();
    }

    private void cleanupOldBackups(File dir, int keepLastN) {
        File[] files = dir.listFiles((d, name) -> name.startsWith("backup_") && name.endsWith(".xlsx"));
        if (files == null || files.length <= keepLastN) return;
        // Oldest first
        Arrays.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        int toDelete = files.length - keepLastN;
        for (int i = 0; i < toDelete; i++) {
            try { files[i].delete(); } catch (Exception ignore) {}
        }
    }

    private void notifyUser(String title, String text) {
        NotificationCompat.Builder nb = new NotificationCompat.Builder(
                getApplicationContext(), BACKUP_CHANNEL_ID)
                .setSmallIcon(R.drawable.baseline_manage_accounts_24)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_LOW);

        NotificationManagerCompat.from(getApplicationContext())
                .notify((int) System.currentTimeMillis(), nb.build());
    }

    // writeFamilyRow(...), date normalisation helpers omitted
}
