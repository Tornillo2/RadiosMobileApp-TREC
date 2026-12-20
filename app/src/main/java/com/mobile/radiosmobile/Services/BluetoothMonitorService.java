package com.mobile.radiosmobile.Services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Receiver.BluetoothReceiver;

public class BluetoothMonitorService extends Service {

    private static final String TAG = "BluetoothMonitorService";
    private static final int NOTIFICATION_ID = 50;
    private static final String CHANNEL_ID = "bt_channel_id";
    private BluetoothReceiver bluetoothReceiver;
    private Handler mainHandler;
    private boolean isForegroundStarted = false;

    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "Service onCreate called");
        mainHandler = new Handler(Looper.getMainLooper());
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "onStartCommand called");

        // CRÍTICO: Iniciar foreground INMEDIATAMENTE
        startForegroundImmediately();

        // Inicializar el resto después
        mainHandler.post(this::initializeService);

        return START_STICKY;
    }

    private void startForegroundImmediately() {
        try {
            Notification notification = createBasicNotification();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }

            isForegroundStarted = true;
            Log.d(TAG, "Foreground service started successfully");

        } catch (Exception e) {
            Log.e(TAG, "CRITICAL ERROR: Failed to start foreground service", e);
            // Si no podemos iniciar foreground, el servicio debe terminar
            stopSelf();
        }
    }

    private void initializeService() {
        if (!isForegroundStarted) {
            Log.e(TAG, "Cannot initialize service - foreground not started");
            stopSelf();
            return;
        }

        // Verificar permisos
        if (!hasRequiredPermissions()) {
            Log.e(TAG, "Missing required permissions");
            updateNotification("Error: Faltan permisos");
            // No detenemos el servicio aquí, solo mostramos el error
            return;
        }

        // Inicializar receptor Bluetooth
        if (initializeBluetoothReceiver()) {
            updateNotification("Monitoritzant connexions Bluetooth...");
        } else {
            updateNotification("Error: No se pudo inicializar Bluetooth");
        }
    }

    private boolean initializeBluetoothReceiver() {
        try {
            bluetoothReceiver = new BluetoothReceiver();
            IntentFilter filter = new IntentFilter();
            filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
            filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);

            registerReceiver(bluetoothReceiver, filter);
            Log.d(TAG, "Bluetooth receiver registered successfully");
            return true;

        } catch (SecurityException e) {
            Log.e(TAG, "Security exception registering receiver", e);
            return false;
        } catch (Exception e) {
            Log.e(TAG, "Error registering bluetooth receiver", e);
            return false;
        }
    }

    private Notification createBasicNotification() {
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Bluetooth Monitor")
                .setContentText("Inicializando...")
                .setSmallIcon(R.drawable.tune_noti)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setOngoing(true)
                .setShowWhen(false)
                .build();
    }

    private void updateNotification(String text) {
        if (!isForegroundStarted) return;

        try {
            Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                    .setContentTitle("Bluetooth Monitor")
                    .setContentText(text)
                    .setSmallIcon(R.drawable.tune_noti)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setCategory(NotificationCompat.CATEGORY_SERVICE)
                    .setOngoing(true)
                    .setShowWhen(false)
                    .build();

            NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (manager != null) {
                manager.notify(NOTIFICATION_ID, notification);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error updating notification", e);
        }
    }

    private boolean hasRequiredPermissions() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                boolean hasBluetoothConnect = ContextCompat.checkSelfPermission(this,
                        android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;

                Log.d(TAG, "BLUETOOTH_CONNECT permission: " + hasBluetoothConnect);
                return hasBluetoothConnect;
            } else {
                boolean hasBluetooth = ContextCompat.checkSelfPermission(this,
                        android.Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED;

                Log.d(TAG, "BLUETOOTH permission: " + hasBluetooth);
                return hasBluetooth;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error checking permissions", e);
            return false;
        }
    }

    @Override
    public void onDestroy() {
        Log.d(TAG, "Service onDestroy called");

        if (bluetoothReceiver != null) {
            try {
                unregisterReceiver(bluetoothReceiver);
                Log.d(TAG, "Bluetooth receiver unregistered");
            } catch (Exception e) {
                Log.w(TAG, "Error unregistering receiver", e);
            }
        }

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_ID,
                        "Bluetooth Monitor Channel",
                        NotificationManager.IMPORTANCE_LOW
                );
                channel.setDescription("Canal per monitoritzar connexions Bluetooth");
                channel.setShowBadge(false);
                channel.setSound(null, null);
                channel.enableVibration(false);

                NotificationManager manager = getSystemService(NotificationManager.class);
                if (manager != null) {
                    manager.createNotificationChannel(channel);
                    Log.d(TAG, "Notification channel created");
                }
            } catch (Exception e) {
                Log.e(TAG, "Error creating notification channel", e);
            }
        }
    }
}