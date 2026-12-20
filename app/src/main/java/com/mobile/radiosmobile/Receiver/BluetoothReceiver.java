package com.mobile.radiosmobile.Receiver;


import static android.content.Context.AUDIO_SERVICE;

import android.Manifest;
import android.app.ActivityManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.IBinder;
import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;
import android.util.Log;

import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;

import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Services.ExoplayerService;

import java.util.List;

import com.mobile.radiosmobile.Services.PlaybackHelper;
import androidx.media3.common.util.UnstableApi;

@UnstableApi
public class BluetoothReceiver extends BroadcastReceiver {
    private static final int NOTIFICATION_ID = 1;
    private static final String CHANNEL_ID = "Reproducció bluetooth";
    private Handler handler;
    Context context1;
    SharedPreferences myPreferences;
    NotificationCompat.Builder builder;
    NotificationManager notificationManager;
    Boolean comp = true;


    @Override
    public void onReceive(Context context, Intent intent) {

        Log.i("bluetooth", "connectat");


        String action = intent.getAction();
        context1 = context;
        handler = new Handler();
        if (BluetoothDevice.ACTION_ACL_CONNECTED.equals(action)) {
            Log.i("bluetooth", "connectat2");
            AudioManager audioManager = (AudioManager) context.getSystemService(AUDIO_SERVICE);

            BluetoothDevice device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);

            // Obtener la clase Bluetooth del dispositivo para determinar su tipo
            BluetoothClass bluetoothClass = device.getBluetoothClass();

            // Obtener el tipo de clase del dispositivo
            int deviceClass = bluetoothClass.getDeviceClass();
            Log.i("bluetooth", deviceClass+"");
                if (deviceClass == BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO || deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES || deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE || deviceClass == BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET || deviceClass == BluetoothClass.Device.AUDIO_VIDEO_UNCATEGORIZED) {
                    Log.i("bluetooth", "connectat3");

                    builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                            .setSmallIcon(R.drawable.tune_noti)
                            .setOngoing(true)
                            .setContentTitle("Dispositiu d'àudio bluetooth connectat")
                            .setContentText("");


                    builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                            .setVibrate(new long[]{0, 1000, 500, 1000});

                    notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Reproducció bluetooth", NotificationManager.IMPORTANCE_DEFAULT);
                        notificationManager.createNotificationChannel(channel);
                    }

                    notificationManager.notify(NOTIFICATION_ID, builder.build());

                    myPreferences = PreferenceManager.getDefaultSharedPreferences(context);

                    ActivityManager activityManager = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
                    Boolean engegat = false;
                    // Nombre completo de la clase del servicio que deseas verificar
                    String serviceName = "com.mobile.radiosmobile.Services.ExoplayerService";

                    // Itera a través de los servicios en ejecución para verificar si el servicio está encendido
                    List<ActivityManager.RunningServiceInfo> runningServices = activityManager.getRunningServices(Integer.MAX_VALUE);
                    for (ActivityManager.RunningServiceInfo service : runningServices) {
                        if (service.service.getClassName().equals(serviceName)) {
                            // El servicio está encendido
                            Log.d("Service", "El servicio está encendido");
                            engegat = true;
                            break;
                        }
                    }

                    if (!engegat) {
                        if (!audioManager.isBluetoothA2dpOn()) {
                            builder.setContentText("Esperant que la sortida d'àudio canviï a Bluetooth");
                            notificationManager.notify(NOTIFICATION_ID, builder.build());
                            handler.post(checkBluetoothRunnable);
                        } else {
                            // Audio is already routed to Bluetooth, start playback immediately
                            startPlayback();
                        }
                    } else {
                        builder.setContentText("JA S'ESTA REPRODUINT");
                        notificationManager.notify(NOTIFICATION_ID, builder.build());

                        PlaybackHelper.play(context, null, null, null, null, null, 0, true);

                    }
                    //} else {
                        /*if (Build.VERSION.SDK_INT<=30) {
                            builder.setContentText("ERROR: Actualment l'audio no esta configurat per bluetooth");
                            notificationManager.notify(NOTIFICATION_ID, builder.build());
                            check();
                        } else {
                            if (!engegat) {
                                SharedPreferences preferences = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context);

                                boolean automatic = preferences.getBoolean("automatic_bluetooth", false);

                                String que = preferences.getString("llista_automatic_bluetooth", null);
                                if (myPreferences.getString("name", null) != null && automatic && que.equals("1")) {
                                    Intent serviceIntent2 = new Intent(context, ExoplayerService.class);
                                    context.stopService(serviceIntent2);
                                    Intent serviceIntent = new Intent(context, ExoplayerService.class);
                                    serviceIntent.putExtra("url_music", myPreferences.getString("url", null));
                                    serviceIntent.putExtra("name", myPreferences.getString("name", null));
                                    serviceIntent.putExtra("que_es", "podcast");
                                    serviceIntent.putExtra("image", myPreferences.getString("imatge", null));
                                    serviceIntent.putExtra("lloc", myPreferences.getLong("position", 0));
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        context.startForegroundService(serviceIntent);
                                    } else {
                                        ContextCompat.startForegroundService(context, serviceIntent);
                                    }
                                    builder.setContentText("REPRODUINT");
                                    notificationManager.notify(NOTIFICATION_ID, builder.build());


                                } else {
                                    if (!automatic) {
                                        builder.setContentText("ERROR: opcio desactivada d'automatic");
                                        notificationManager.notify(NOTIFICATION_ID, builder.build());
                                    } else {
                                        builder.setContentText("ERROR: encara no has escoltat cap podcast");
                                        notificationManager.notify(NOTIFICATION_ID, builder.build());
                                    }
                                }


                                if (myPreferences.getString("name_radio", null) != null && automatic && que.equals("2")) {
                                    Intent serviceIntent2 = new Intent(context, ExoplayerService.class);
                                    context.stopService(serviceIntent2);

                                    Intent serviceIntent = new Intent(context, ExoplayerService.class);
                                    serviceIntent.putExtra("url_music", myPreferences.getString("url_radio", null));
                                    serviceIntent.putExtra("name", myPreferences.getString("name_radio", null));
                                    serviceIntent.putExtra("image", myPreferences.getString("imatge_radio", null));
                                    serviceIntent.putExtra("que_es", "radio");

                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        context.startForegroundService(serviceIntent);
                                    } else {
                                        ContextCompat.startForegroundService(context, serviceIntent);
                                    }
                                    builder.setContentText("REPRODUINT");
                                    notificationManager.notify(NOTIFICATION_ID, builder.build());


                                } else {
                                    if (!automatic) {
                                        builder.setContentText("ERROR: opcio desactivada d'automatic");
                                        notificationManager.notify(NOTIFICATION_ID, builder.build());
                                    } else {
                                        builder.setContentText("ERROR: encara no has escoltat cap radio");
                                        notificationManager.notify(NOTIFICATION_ID, builder.build());
                                    }

                                }
                            } else {
                                builder.setContentText("JA S'ESTA REPRODUINT");
                                notificationManager.notify(NOTIFICATION_ID, builder.build());

                            }
                        }
                    }*/


                }

            } else if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
                // Dispositivo Bluetooth desconectado


                NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                notificationManager.cancel(NOTIFICATION_ID);
            }



    }

    private Runnable checkBluetoothRunnable = new Runnable() {
        @Override
        public void run() {
            AudioManager audioManager = (AudioManager) context1.getSystemService(AUDIO_SERVICE);
            Log.i("bluetooth_check", audioManager.isBluetoothA2dpOn()+"");
            if (audioManager.isBluetoothA2dpOn()) {
                // Audio is routed to Bluetooth, start playback
                startPlayback();
                // Remove the runnable to stop further checks
                handler.removeCallbacks(checkBluetoothRunnable);
            } else {
                // Audio is not routed to Bluetooth, schedule another check
                handler.postDelayed(checkBluetoothRunnable, 1000); // Check every 1 second
            }
        }
    };

    private void startPlayback() {
        SharedPreferences preferences = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context1);

        boolean automatic = preferences.getBoolean("automatic_bluetooth", false);

        String que = preferences.getString("llista_automatic_bluetooth", null);
        if (myPreferences.getString("name", null) != null && automatic && que.equals("1")) {
            PlaybackHelper.play(context1,
                myPreferences.getString("url", null),
                myPreferences.getString("name", null),
                myPreferences.getString("imatge", null),
                "podcast",
                null,
                myPreferences.getLong("position", 0),
                true);

            builder.setContentText("REPRODUINT");
            notificationManager.notify(NOTIFICATION_ID, builder.build());


        } else {
            if (!automatic) {
                builder.setContentText("Opció desactivada d'automatic");
                notificationManager.notify(NOTIFICATION_ID, builder.build());
            } else {
                builder.setContentText("Encara no has escoltat cap pòdcast");
                notificationManager.notify(NOTIFICATION_ID, builder.build());
            }
        }


        if (myPreferences.getString("name_radio", null) != null && automatic && que.equals("2")) {
            PlaybackHelper.play(context1,
                myPreferences.getString("url_radio", null),
                myPreferences.getString("name_radio", null),
                myPreferences.getString("imatge_radio", null),
                "radio",
                myPreferences.getString("epg_radio", null),
                0,
                true);

            builder.setContentText("REPRODUINT");
            notificationManager.notify(NOTIFICATION_ID, builder.build());


        } else {
            if (!automatic) {
                builder.setContentText("Opció desactivada d'automatic");
                notificationManager.notify(NOTIFICATION_ID, builder.build());
            } else {
                builder.setContentText("Encara no has escoltat cap ràdio");
                notificationManager.notify(NOTIFICATION_ID, builder.build());
            }

        }

    }

    private void check() {
        boolean isBluetoothConnected = isBluetoothConnected();
        boolean isBluetoothA2dpPlaying;
        if (Build.VERSION.SDK_INT >= 31) {
            isBluetoothA2dpPlaying = isBluetoothA2dpPlaying();
        } else {
            isBluetoothA2dpPlaying = isBluetoothA2dpOn();
        }
        SharedPreferences myPreferences2 = PreferenceManager.getDefaultSharedPreferences(context1);
        ActivityManager activityManager = (ActivityManager) context1.getSystemService(Context.ACTIVITY_SERVICE);
        Boolean engegat = false;
        // Nombre completo de la clase del servicio que deseas verificar
        String serviceName = "com.mobile.radiosmobile.Services.ExoplayerService";

        // Itera a través de los servicios en ejecución para verificar si el servicio está encendido
        List<ActivityManager.RunningServiceInfo> runningServices = activityManager.getRunningServices(Integer.MAX_VALUE);
        for (ActivityManager.RunningServiceInfo service : runningServices) {
            if (service.service.getClassName().equals(serviceName)) {
                // El servicio está encendido
                Log.d("Service", "El servicio está encendido");
                engegat = true;
                break;
            }
        }
        if (isBluetoothConnected && isBluetoothA2dpPlaying) {
            if (!engegat) {
                SharedPreferences preferences = androidx.preference.PreferenceManager.getDefaultSharedPreferences(context1);

                boolean automatic = preferences.getBoolean("automatic_bluetooth", false);

                String que = preferences.getString("llista_automatic_bluetooth", "");
                Log.i("que", String.valueOf(que));


                if (myPreferences.getString("name", null) != null && automatic && "1".equals(que)) {
                    PlaybackHelper.play(context1,
                        myPreferences.getString("url", null),
                        myPreferences.getString("name", null),
                        myPreferences.getString("imatge", null),
                        "podcast",
                        null,
                        myPreferences.getLong("position", 0),
                        true);

                    builder.setContentText("REPRODUINT");
                    notificationManager.notify(NOTIFICATION_ID, builder.build());
                    comp = false;

                } else if (myPreferences.getString("name_radio", null) != null && automatic && que.equals("2")) {
                    PlaybackHelper.play(context1,
                        myPreferences.getString("url_radio", null),
                        myPreferences.getString("name_radio", null),
                        myPreferences.getString("imatge_radio", null),
                        "radio",
                        myPreferences.getString("epg_radio", null),
                        0,
                        true);

                    builder.setContentText("REPRODUINT");
                    notificationManager.notify(NOTIFICATION_ID, builder.build());
                    comp = false;

                } else {
                    if (!automatic) {
                        builder.setContentText("ERROR: opcio desactivada d'automatic");
                        notificationManager.notify(NOTIFICATION_ID, builder.build());
                        comp = false;
                    } else {
                        builder.setContentText("ERROR: encara no has escoltat cap");
                        notificationManager.notify(NOTIFICATION_ID, builder.build());
                        comp = false;
                    }

                }


            } else {
                builder.setContentText("JA S'ESTA REPRODUINT");
                notificationManager.notify(NOTIFICATION_ID, builder.build());
                comp = false;

                PlaybackHelper.play(context1, null, null, null, null, null, 0, true);

            }
        } else {
            // El dispositivo Bluetooth no está conectado o no está reproduciendo audio
            // Realiza las acciones necesarias
        }
        Log.i("comprovant", "comprovar");
        if (comp) {
            new CountDownTimer(1000, 1000) {
                @Override
                public void onTick(long millisUntilFinished) {

                }

                @Override
                public void onFinish() {
                    check();
                }
            }.start();


        }
    }

    private boolean isBluetoothA2dpOn() {
        AudioManager audioManager = (AudioManager) context1.getSystemService(Context.AUDIO_SERVICE);
        return audioManager.isBluetoothA2dpOn();
    }



    private boolean isBluetoothConnected() {
        BluetoothAdapter bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
        if (ActivityCompat.checkSelfPermission(context1, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            // TODO: Consider calling
            //    ActivityCompat#requestPermissions
            // here to request the missing permissions, and then overriding
            //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
            //                                          int[] grantResults)
            // to handle the case where the user grants the permission. See the documentation
            // for ActivityCompat#requestPermissions for more details.
            return bluetoothAdapter.isEnabled() && bluetoothAdapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothAdapter.STATE_CONNECTED;
        } else {
            return false;
        }

    }

    private boolean isBluetoothA2dpPlaying() {
        AudioManager audioManager = (AudioManager) context1.getSystemService(Context.AUDIO_SERVICE);
        int activeStream = AudioManager.STREAM_MUSIC;
        int routing = audioManager.getRouting(activeStream);
        return routing == AudioManager.ROUTE_BLUETOOTH || routing == AudioManager.ROUTE_BLUETOOTH_A2DP;
    }


}

