package com.example.mealconnect.ui.login.volunteer;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mealconnect.data.model.CheckInEvent;
import com.example.mealconnect.data.local.ClientEntity;
import com.example.mealconnect.data.local.ClientDao;
import com.example.mealconnect.service.FirebaseManager;
import com.example.mealconnect.domain.ScheduleManager;

import java.util.Calendar;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class VolunteerViewModel extends ViewModel {

    private static final String TAG = "VolunteerViewModel";

    private final FirebaseManager firebaseManager;
    private final ClientDao clientDao;
    private final ExecutorService executor;

    private final MutableLiveData<String> statusMessage = new MutableLiveData<>();
    private final MutableLiveData<String> currentClientId = new MutableLiveData<>();
    private final MutableLiveData<ClientEntity> _scannedClientDetails = new MutableLiveData<>();

    public LiveData<ClientEntity> getScannedClientDetails() {
        return _scannedClientDetails;
    }

    public LiveData<String> getStatusMessage() { return statusMessage; }

    public LiveData<String> getCurrentClientId() { return currentClientId; }

    public VolunteerViewModel(ClientDao clientDao) {
        this.firebaseManager = FirebaseManager.getInstance();
        this.clientDao = clientDao;
        this.executor = Executors.newSingleThreadExecutor();
    }

    /**
     * Called when QR Code is successfully scanned or manually entered.
     */
    public void onQrCodeScanned(String clientId) {

        if (clientId == null || clientId.trim().isEmpty()) {
            statusMessage.setValue("Error: Invalid ID scanned.");
            _scannedClientDetails.setValue(null);
            return;
        }

        // Validate pickup schedule
        if (!ScheduleManager.isPickupDay()) {
            statusMessage.setValue("Pickup FAILED: Today is NOT a scheduled pickup day.");
            _scannedClientDetails.setValue(null);
            return;
        }

        currentClientId.setValue(clientId);
        statusMessage.setValue("Scanning client: " + clientId + "...");

        executor.execute(() -> {
            try {
                ClientEntity client = clientDao.getClientByBarcodeId(clientId);

                if (client == null) {
                    _scannedClientDetails.postValue(null);
                    statusMessage.postValue("Client NOT found: " + clientId);
                    return;
                }

                // Check if already checked in today
                if (isAlreadyCheckedInToday(clientId)) {
                    _scannedClientDetails.postValue(null);
                    statusMessage.postValue(
                            "WARNING: " + client.name + " has ALREADY checked in today!"
                    );
                    return;
                }

                // Valid client
                _scannedClientDetails.postValue(client);
                statusMessage.postValue("Client found: " + client.name + ". Confirm check-in.");

            } catch (Exception e) {
                Log.e(TAG, "Database lookup failed", e);
                statusMessage.postValue("Error: Database access failed.");
                _scannedClientDetails.postValue(null);
            }
        });
    }

    /**
     * Check if client already has a check-in event for today.
     */
    private boolean isAlreadyCheckedInToday(String clientId) {

        Calendar calendar = Calendar.getInstance();

        // Start of day
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        long startOfDay = calendar.getTimeInMillis();

        // End of day
        calendar.set(Calendar.HOUR_OF_DAY, 23);
        calendar.set(Calendar.MINUTE, 59);
        calendar.set(Calendar.SECOND, 59);
        long endOfDay = calendar.getTimeInMillis();

        int count = clientDao.countCheckInsForClientToday(clientId, startOfDay, endOfDay);
        return count > 0;
    }

    /**
     * Confirms and records the check-in, both Firestore & local Room DB.
     */
    public void recordCheckIn() {

        ClientEntity client = _scannedClientDetails.getValue();

        if (client == null) {
            statusMessage.setValue("Error: No client selected.");
            return;
        }

        String volunteerId = firebaseManager.getCurrentUserId();
        long timestamp = System.currentTimeMillis();

        CheckInEvent event = new CheckInEvent(client.clientId, volunteerId, timestamp);

        statusMessage.setValue("Recording check-in...");

        firebaseManager.saveCheckInEvent(event, new FirebaseManager.StatusCallback() {
            @Override
            public void onSuccess() {

                // Save to local DB to prevent duplicate scan
                executor.execute(() -> {
                    try {
                        clientDao.insertCheckInEvent(event);
                        Log.i(TAG, "Local check-in saved.");
                    } catch (Exception e) {
                        Log.e(TAG, "Local save failed", e);
                    }
                });

                statusMessage.postValue("SUCCESS: " + client.name + " checked in.");
                Log.i(TAG, "Check-in complete for " + client.clientId);

                // Reset UI
                currentClientId.postValue(null);
                _scannedClientDetails.postValue(null);
            }

            @Override
            public void onFailure(Exception e) {
                Log.e(TAG, "Firestore check-in FAILED", e);
                statusMessage.postValue("ERROR: Could not record check-in.");
            }
        });
    }

    @Override
    protected void onCleared() {
        super.onCleared();
        try {
            executor.shutdownNow();
        } catch (Exception ignored) {}
    }
}
