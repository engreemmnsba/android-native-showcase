// Sample from the first version of Shabakti, a network-card distribution app (native Android, Java)
// by Reem Mansour. Wiring of the MVVM layers (trimmed):
//  - RepoProvider: one lazily created instance per repository (17 in the app), each built with the
//    current session so its writes are audit-logged; reset() on logout.
//  - BaseViewModel: shared LiveData for loading / error / success / warning, so every screen shows
//    state the same way. Two files shown together. Comments translated to English.

// ===================== repositories/RepoProvider.java =====================
package repositories;

import androidx.annotation.NonNull;
import model.AppSession;

public final class RepoProvider {

    private static UserRepository      userRepo;
    private static RoleRepository      roleRepo;
    private static StockRepository     stockRepo;
    private static CardBatchRepository cardBatchRepo;
    private static PaymentRepository   paymentRepo;
    // ... 12 more repositories

    private RepoProvider() { }

    @NonNull
    public static UserRepository users() {
        if (userRepo == null) userRepo = new UserRepositoryImpl(AppSession.get());
        return userRepo;
    }

    @NonNull
    public static StockRepository stocks() {
        if (stockRepo == null) stockRepo = new StockRepositoryImpl(AppSession.get());
        return stockRepo;
    }

    @NonNull
    public static CardBatchRepository cardBatches() {
        if (cardBatchRepo == null) cardBatchRepo = new CardBatchRepositoryImpl(AppSession.get());
        return cardBatchRepo;
    }

    // ... other getters follow the same pattern

    /** Called on logout so the next user gets repositories bound to their own session. */
    public static void reset() {
        userRepo = null;
        roleRepo = null;
        stockRepo = null;
        cardBatchRepo = null;
        paymentRepo = null;
        // ...
    }
}

// ===================== viewmodel/BaseViewModel.java =====================
// package viewmodel;
//
// import android.util.Log;
// import androidx.lifecycle.LiveData;
// import androidx.lifecycle.MutableLiveData;
// import androidx.lifecycle.ViewModel;

public class BaseViewModel extends ViewModel {

    private static final String TAG_PREFIX = "VM_";

    protected final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    protected final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    protected final MutableLiveData<String> successMessage = new MutableLiveData<>();
    protected final MutableLiveData<String> warningMessage = new MutableLiveData<>();

    public LiveData<Boolean> getLoading()        { return loading; }
    public LiveData<String> getErrorMessage()    { return errorMessage; }
    public LiveData<String> getSuccessMessage()  { return successMessage; }
    public LiveData<String> getWarningMessage()  { return warningMessage; }

    public void clearError()   { errorMessage.setValue(null); }
    public void clearSuccess() { successMessage.setValue(null); }
    public void clearWarning() { warningMessage.setValue(null); }

    protected void setLoading(boolean isLoading) { loading.postValue(isLoading); }

    protected void setError(String message) {
        if (message == null) message = "حدث خطأ غير معروف";   // "An unknown error occurred"
        errorMessage.postValue(message);
        log("ERROR", message);
    }

    protected void setSuccess(String message) {
        if (message == null) message = "تم بنجاح";             // "Done"
        successMessage.postValue(message);
        log("SUCCESS", message);
    }

    protected void log(String level, String message) {
        Log.d(TAG_PREFIX + getClass().getSimpleName() + "_" + level, message);
    }
}
