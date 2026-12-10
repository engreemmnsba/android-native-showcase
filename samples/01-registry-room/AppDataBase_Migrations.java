// Sample from an offline family & aid registry app (native Android, Java) by Reem Mansour.
// Two files shown together: AppDataBase.java and Migrations.java.
// The Room database: households, people, aid types and aid records, plus coded "special needs"
// types (health conditions, disabilities, injuries) linked to people through join tables.
// Two database views compute derived fields (age, health summary) in SQL instead of in Java.
package com.example.registry;

import androidx.room.Database;
import androidx.room.RoomDatabase;

@Database(
        entities = {
                Family.class,
                Person.class,
                AidDistribution.class,
                AidType.class,

                // Lookup types + join tables
                DiseaseType.class,
                DisabilityType.class,
                WarInjuryType.class,
                PersonDisease.class,
                PersonDisability.class,
                PersonWarInjury.class,
                AidTarget.class
        },
        views = { PersonWithAge.class, PersonWithHealth.class },
        version = 13,
        exportSchema = false
)
public abstract class AppDataBase extends RoomDatabase {

    public abstract PersonWithAgeDao personWithAgeDao();
    public abstract FamilyDao familyDao();
    public abstract PersonDao personDao();

    public abstract AidDistributionDao AidDistributionDao();
    public abstract AidTypeDao aidTypeDao();

    // Separate DAOs for the lookup types (used for seeding and reading)
    public abstract DiseaseTypeDao diseaseTypeDao();
    public abstract DisabilityTypeDao disabilityTypeDao();
    public abstract WarInjuryTypeDao warInjuryTypeDao();
    public abstract AidTargetDao aidTargetDao();
}

// ===================== Migrations.java =====================
// A hand-written Room migration (schema 11 -> 12). Written but not yet registered in the shipped builds. SQLite can't change constraints in place, so the
// migration normalises dates, removes rows with broken foreign keys, rebuilds the AidTarget table
// in a temporary table, copies the data across, swaps the tables, and recreates the exact indexes
// that the @Entity definitions expect. Comments translated to English.
// import androidx.annotation.NonNull;
// import androidx.room.migration.Migration;
// import androidx.sqlite.db.SupportSQLiteDatabase;

public final class Migrations {

    public static final Migration MIGRATION_11_12 = new Migration(11, 12) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {

            db.execSQL("PRAGMA foreign_keys=OFF");

            // 1) Normalise dates to yyyy-MM-dd
            db.execSQL("UPDATE aid_types SET created_at = substr(trim(created_at),1,10) WHERE created_at IS NOT NULL AND length(trim(created_at))>10");
            db.execSQL("UPDATE aid_types SET created_at = date('now') WHERE created_at IS NULL OR trim(created_at)=''");
            db.execSQL("UPDATE aid_distribution SET aid_date = (SELECT substr(t.created_at,1,10) FROM aid_types t WHERE t.id = aid_type_id) WHERE (aid_date IS NULL OR trim(aid_date)='')");
            db.execSQL("UPDATE aid_distribution SET aid_date = substr(trim(aid_date),1,10) WHERE aid_date IS NOT NULL AND length(trim(aid_date))>10");

            // 2) Remove rows whose foreign keys point nowhere
            db.execSQL("DELETE FROM aid_distribution WHERE aid_type_id NOT IN (SELECT id FROM aid_types) OR family_id NOT IN (SELECT id FROM Family)");

            // 3) New aid_types indexes
            db.execSQL("DROP INDEX IF EXISTS `index_aid_types_name`");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_aid_types_name_created_at` ON `aid_types` (`name`,`created_at`)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_aid_types_id_created_at`   ON `aid_types` (`id`,`created_at`)");
            db.execSQL("CREATE INDEX  IF NOT EXISTS `index_aid_types_created_at`            ON `aid_types` (`created_at`)");

            // 4) Rebuild AidTarget in a temporary table with cascading foreign keys
            db.execSQL("CREATE TABLE IF NOT EXISTS AidTarget_new (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                    "aidTypeId INTEGER NOT NULL," +
                    "date TEXT NOT NULL," +
                    "familyId INTEGER NOT NULL," +
                    "FOREIGN KEY(aidTypeId) REFERENCES aid_types(id) ON DELETE CASCADE," +
                    "FOREIGN KEY(familyId) REFERENCES Family(id) ON DELETE CASCADE" +
                    ")");

            // Copy from aid_distribution and from the old AidTarget (duplicates ignored)
            db.execSQL("INSERT OR IGNORE INTO AidTarget_new(aidTypeId, date, familyId) " +
                    "SELECT ad.aid_type_id, substr(ad.aid_date,1,10), ad.family_id " +
                    "FROM aid_distribution ad WHERE ad.aid_date IS NOT NULL AND trim(ad.aid_date)<>''");
            db.execSQL("INSERT OR IGNORE INTO AidTarget_new(aidTypeId, date, familyId) " +
                    "SELECT aidTypeId, substr(date,1,10), familyId FROM AidTarget");

            // Swap the tables
            db.execSQL("DROP TABLE IF EXISTS AidTarget");
            db.execSQL("ALTER TABLE AidTarget_new RENAME TO AidTarget");

            // 5) Create the exact indexes Room expects from the @Entity
            db.execSQL("CREATE INDEX  IF NOT EXISTS `index_AidTarget_familyId`              ON `AidTarget`(`familyId`)");
            db.execSQL("CREATE INDEX  IF NOT EXISTS `index_AidTarget_aidTypeId`             ON `AidTarget`(`aidTypeId`)");
            db.execSQL("CREATE INDEX  IF NOT EXISTS `index_AidTarget_aidTypeId_date`        ON `AidTarget`(`aidTypeId`,`date`)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_AidTarget_aidTypeId_date_familyId` ON `AidTarget`(`aidTypeId`,`date`,`familyId`)");

            db.execSQL("PRAGMA foreign_keys=ON");
        }
    };
}
