package com.mobile.radiosmobile.Services;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import java.util.Map;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.preference.PreferenceManager;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.mobile.radiosmobile.Activities.MainActivity;
import com.mobile.radiosmobile.R;

import androidx.media3.common.util.UnstableApi;

@UnstableApi
public class PushNotificacionService extends FirebaseMessagingService {

    private static final String TAG = "PushNotificacionService";
    private static final String CHANNEL_ID = "NOTIFICACIO";

    @Override
    @SuppressWarnings("deprecation")
    public void onNewToken(@NonNull String token) {
        Log.d(TAG, "Refreshed token: " + token);
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);

        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(this);

        boolean notifi = preferences.getBoolean("notification", true);
        if (notifi) {
            Map<String, String> data = remoteMessage.getData();

            Intent intent = new Intent(this, MainActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

            // Identificar claus per a RSS o Reproducció d'àudio
            String rssUrl = getValue(data, "rss_url", "rss", "url_rss");
            String musicUrl = getValue(data, "music_url", "url", "url_audio");
            String name = getValue(data, "name", "nom", "title");
            String image = getValue(data, "image", "url_image", "img");
            String rawQueEs = getValue(data, "que_es", "type");
            String queEs = (rawQueEs != null) ? rawQueEs : "podcast";

            String epg = data.get("epg");
            String actionType = data.get("type");

            boolean isRss = rssUrl != null || "rss".equalsIgnoreCase(actionType) || "podcast_rss".equalsIgnoreCase(actionType);
            boolean isPlayback = musicUrl != null || "play".equalsIgnoreCase(actionType) || "reproduir".equalsIgnoreCase(actionType) || "true".equalsIgnoreCase(data.get("start_playback"));

            if (isRss && rssUrl != null) {
                // Opció 1: Obrir la pantalla del Pòdcast RSS
                intent.putExtra("rss_url", rssUrl);
                intent.putExtra("name", name != null ? name : getString(R.string.app_name));
            } else if (isPlayback && musicUrl != null) {
                // Opció 2: Iniciar la reproducció d'un àudio/pòdcast/ràdio
                intent.putExtra("music_url", musicUrl);
                intent.putExtra("nom", name != null ? name : getString(R.string.app_name));
                intent.putExtra("image", image != null ? image : "");
                intent.putExtra("que_es", queEs);
                if (epg != null) {
                    intent.putExtra("epg", epg);
                }
                intent.putExtra("data", "");
                intent.putExtra("espart2", 0);
                intent.putExtra("start_playback", true);
            } else {
                // Opció per defecte
                intent.putExtra("continuar", 0);
            }

            int requestCode = (int) System.currentTimeMillis();
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    this,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
            );

            String title = null;
            String text = null;

            if (remoteMessage.getNotification() != null) {
                title = remoteMessage.getNotification().getTitle();
                text = remoteMessage.getNotification().getBody();
            }

            if (title == null) {
                title = remoteMessage.getData().get("title");
            }
            if (text == null) {
                text = remoteMessage.getData().get("body");
            }

            if (title == null) {
                title = getString(R.string.app_name);
            }

            createNotificationChannel();

            NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.tune) // Icono pequeño de la notificación
                    .setContentTitle(title) // Título de la notificación
                    .setContentText(text) // Contenido de la notificación
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH); // Prioridad de la notificación

            // Muestra la notificación
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    Log.w(TAG, "Permís POST_NOTIFICATIONS no concedit.");
                    return;
                }
            }

            NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);
            notificationManager.notify((int) System.currentTimeMillis(), builder.build());
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            CharSequence name = "Notificacions Push";
            String description = "Canal per a notificacions push";
            int importance = NotificationManager.IMPORTANCE_HIGH;
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, name, importance);
            channel.setDescription(description);

            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }

    private String getValue(Map<String, String> data, String... keys) {
        if (data == null) return null;
        for (String key : keys) {
            String value = data.get(key);
            if (value != null && !value.isEmpty()) {
                return value;
            }
        }
        return null;
    }
}
