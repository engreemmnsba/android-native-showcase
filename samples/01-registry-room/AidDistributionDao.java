// Sample from an offline family & aid registry app (native Android, Java) by Reem Mansour.
// Part of the aid-distribution DAO (trimmed). One row per (aid type, date, family) tracks whether the
// family received the aid and whether it paid the fee. "Mark" actions run in a @Transaction that first
// makes sure the row exists (INSERT OR IGNORE), so staff can tick a family that had no row yet.
// NOT EXISTS queries also return families with no record at all for that distribution.
package com.example.registry;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Transaction;

import java.util.List;

@Dao
public interface AidDistributionDao {

    // ---- Totals ----
    // Unpaid fees for one aid type and date (0.0 instead of NULL)
    @Query("SELECT IFNULL(SUM(t.fee_amount), 0.0) " +
            "FROM aid_distribution ad " +
            "JOIN aid_types t ON t.id = ad.aid_type_id " +
            "WHERE ad.aid_type_id = :aidTypeId AND ad.aid_date = :aidDate " +
            "  AND ad.paid_fee = 0 AND t.has_fee = 1")
    Double getTotalUnpaidFees(int aidTypeId, String aidDate);

    // Live count of paid families for the UI
    @Query("SELECT COUNT(*) FROM aid_distribution " +
            "WHERE aid_type_id = :aidTypeId AND aid_date = :aidDate AND paid_fee = 1")
    LiveData<Integer> getPaidCountForAid(int aidTypeId, String aidDate);

    // ---- Who has not received this distribution yet (including families with no row) ----
    @Query("SELECT f.* FROM Family f " +
            "WHERE NOT EXISTS (" +
            "  SELECT 1 FROM aid_distribution ad " +
            "  WHERE ad.family_id = f.id " +
            "    AND ad.aid_type_id = :aidTypeId " +
            "    AND ad.aid_date = :aidDate " +
            "    AND ad.received = 1" +
            ") " +
            "ORDER BY f.headName COLLATE NOCASE ASC")
    List<Family> getFamiliesNotReceived(int aidTypeId, String aidDate);

    // ---- Mark / unmark ----
    @Query("INSERT OR IGNORE INTO aid_distribution (aid_type_id, aid_date, family_id, received, paid_fee) " +
            "VALUES (:aidTypeId, :aidDate, :familyId, 0, 0)")
    void ensureRowExists(int aidTypeId, String aidDate, int familyId);

    @Query("UPDATE aid_distribution SET received = 1 " +
            "WHERE family_id = :familyId AND aid_type_id = :aidTypeId AND aid_date = :aidDate")
    void markAidAsReceived(int familyId, int aidTypeId, String aidDate);

    @Query("UPDATE aid_distribution SET paid_fee = 1 " +
            "WHERE family_id = :familyId AND aid_type_id = :aidTypeId AND aid_date = :aidDate")
    void markFeeAsPaid(int familyId, int aidTypeId, String aidDate);

    @Transaction
    default void markReceivedEnsuringRow(int familyId, int aidTypeId, String aidDate) {
        ensureRowExists(aidTypeId, aidDate, familyId);
        markAidAsReceived(familyId, aidTypeId, aidDate);
    }

    @Transaction
    default void markPaidEnsuringRow(int familyId, int aidTypeId, String aidDate) {
        ensureRowExists(aidTypeId, aidDate, familyId);
        markFeeAsPaid(familyId, aidTypeId, aidDate);
    }

    // ... (unmark variants, per-family history and export joins omitted)
}
