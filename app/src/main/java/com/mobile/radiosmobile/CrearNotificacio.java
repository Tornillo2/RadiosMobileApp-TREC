package com.mobile.radiosmobile;

import static android.content.ContentValues.TAG;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;

public class CrearNotificacio {
    public static final String CHANNEL_ID = "Notificacions";
    private NotificationCompat.Builder notificationBuilder;
    public CrearNotificacio(String titol, String cos, Bitmap imatge, Intent notificationIntent, Context context) {
        try {

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_ID,
                        "Notificacions d'alerta",
                        NotificationManager.IMPORTANCE_HIGH
                );
                NotificationManager manager = context.getSystemService(NotificationManager.class);
                manager.createNotificationChannel(channel);
            }

            PendingIntent pendingIntent = PendingIntent.getActivity(context, 0,notificationIntent, PendingIntent.FLAG_UPDATE_CURRENT);

            NotificationManager notificationManager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);


            notificationBuilder = new NotificationCompat.Builder(context, CHANNEL_ID);
            notificationBuilder
                    .setContentTitle(titol)
                    .setContentText(cos)
                    .setSmallIcon(R.drawable.tune)
                    .setLargeIcon(imatge)
                    .setContentIntent(pendingIntent)
                    .setWhen(0)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setOngoing(false)
                    .setOnlyAlertOnce(false)
                    .setShowWhen(true)
                    .setStyle(new NotificationCompat.BigPictureStyle()
                            .bigPicture(imatge)
                    );

            notificationManager.notify(0, notificationBuilder.build());

        } catch (Exception e) {
            Log.e(TAG, "crearNotificaciones:" + e.getMessage());
        }
    }
}