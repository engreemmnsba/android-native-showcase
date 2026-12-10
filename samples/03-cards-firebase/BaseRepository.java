// Sample from the first version of Shabakti, a network-card distribution app (native Android, Java)
// by Reem Mansour. MVVM data layer: every repository extends BaseRepository, which gives it an audit
// logger, one callback style (RepoCallback onSuccess/onError) and readable error messages.
// AuditLogger (below the line) writes one activity_logs document per successful action, stamped with
// the user's id, role and area from the session. firestore.rules makes that collection append-only.
// Two files shown together. Comments translated to English.

// ===================== repositories/BaseRepository.java =====================
package repositories;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashMap;
import java.util.Map;

import model.AuditLogger;
import model.SessionManager;

public abstract class BaseRepository {

    @Nullable protected final AuditLogger audit;

    protected BaseRepository(@Nullable SessionManager session) {
        this.audit = (session != null) ? new AuditLogger(session) : null;
    }

    protected void logSuccess(@NonNull String actionType,
                              @NonNull String entityType,
                              @Nullable String entityId,
                              @Nullable Map<String, Object> extraData) {
        if (audit == null) return;
        audit.log(actionType, entityType, entityId, extraData);
    }

    protected <T> void ok(@NonNull RepoCallback<T> cb, @Nullable T data) {
        cb.onSuccess(data);
    }

    protected <T> void fail(@NonNull RepoCallback<T> cb, @Nullable Exception e, @NonNull String fallback) {
        cb.onError(errMsg(e, fallback));
    }

    protected String errMsg(@Nullable Exception e, @NonNull String fallback) {
        if (e == null) return fallback;
        String m = e.getMessage();
        return (m == null || m.trim().isEmpty()) ? fallback : m.trim();
    }

    protected Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        if (kv == null) return m;
        for (int i = 0; i + 1 < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
}

// ===================== model/AuditLogger.java =====================
// package model;
//
// import com.google.firebase.firestore.FirebaseFirestore;
// import java.util.HashMap;
// import java.util.Map;
// import java.util.UUID;

public class AuditLogger {

    private final FirebaseFirestore fs;
    private final SessionManager session;

    public AuditLogger(SessionManager session) {
        this.fs = FirebaseFirestore.getInstance();
        this.session = session;
    }

    public void log(String actionType, String entityType, String entityId, Map<String, Object> extraData) {
        String id = UUID.randomUUID().toString();
        long now = System.currentTimeMillis();

        Map<String, Object> map = new HashMap<>();
        map.put("id", id);
        map.put("createdAt", now);
        map.put("updatedAt", now);
        map.put("deleted", false);
        map.put("createdByUserId", session.getUid());
        map.put("areaId", session.getAreaId());
        map.put("distributorId", session.getDistributorId());
        map.put("roleId", session.getRoleId());

        map.put("actionType", safe(actionType));
        map.put("entityType", safe(entityType));
        map.put("entityId", safe(entityId));

        Map<String, Object> ex = (extraData != null) ? new HashMap<>(extraData) : new HashMap<>();
        ex.put("userName", session.getUserName());   // shown in the activity-log screen
        map.put("extraData", ex);

        fs.collection("activity_logs").document(id).set(map);
    }

    private String safe(String s) { return s == null ? "" : s.trim(); }
}
