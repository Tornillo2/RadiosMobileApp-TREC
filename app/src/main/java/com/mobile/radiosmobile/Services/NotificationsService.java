package com.mobile.radiosmobile.Services;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.media3.common.util.UnstableApi;
import androidx.preference.PreferenceManager;

import com.mobile.radiosmobile.Activities.MainActivity;
import com.mobile.radiosmobile.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;

@UnstableApi
public class NotificationsService extends Service {
    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        Log.i("notificationService","service iniciat");
        // Obtiene las preferencias de la aplicación
        SharedPreferences preferences = getSharedPreferences("notificacions", Context.MODE_PRIVATE);

        // Obtiene el JSON
        String json = preferences.getString("json", "");

        Log.i("notificationService", String.valueOf(json));

        if (json != "") {
            // Comprueba la hora actual
            Calendar calendar = Calendar.getInstance();
            int horaActual = calendar.get(Calendar.HOUR_OF_DAY);

            int diaActual = calendar.get(Calendar.DAY_OF_WEEK);

            // Itera sobre los eventos
            try {
                JSONArray eventos = new JSONArray(json);

                for (int i = 0; i < eventos.length(); i++) {
                    // Obtiene el evento actual
                    JSONObject evento = eventos.getJSONObject(i);

                    JSONArray days = evento.getJSONArray("days");
                    Log.i("notificationService", "evento");
                    //comprobar dias
                    for (int a = 0; a < days.length(); a++) {
                        int dia = days.getInt(a);
                        Log.i("notificationService", dia + "");
                        if (dia == diaActual) {

                            // Obtiene la hora de inicio del evento
                            int horaInicio = evento.getInt("inici");
                            int horafin = evento.getInt("fi");
                            Log.i("notificationService", "mostrar  " + horaInicio + " = " + horaActual);
                            // Comprueba si la hora actual es igual a la hora de inicio del evento
                            SharedPreferences preferences1 = PreferenceManager.getDefaultSharedPreferences(this);

                            boolean notifi = preferences1.getBoolean("notification_podcast", false);
                            if (horaActual == horaInicio && horaActual < horafin && notifi) {
                                Log.i("notificationService", "notificacio enviada");

                                PendingIntent pendingIntent = null;

                                switch (evento.getString("radio")) {
                                    case "podcast":
                                        Intent intent1 = new Intent(getApplicationContext(), MainActivity.class);
                                        intent1.putExtra("music_url", evento.getString("url_audio"));
                                        intent1.putExtra("data", "");
                                        intent1.putExtra("image", evento.getString("url_image_station"));
                                        intent1.putExtra("nom", evento.getString("name_station"));
                                        intent1.putExtra("que_es", "podcast");
                                        intent1.putExtra("espart2", 0);
                                        intent1.putExtra("start_playback", true);

                                        pendingIntent = PendingIntent.getActivity(
                                                getApplicationContext(),
                                                0,
                                                intent1,
                                                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                                        );
                                        break;
                                    case "radio":
                                        Intent intent2 = new Intent(getApplicationContext(), MainActivity.class);
                                        intent2.putExtra("music_url", evento.getString("url_audio"));
                                        intent2.putExtra("nom", evento.getString("name_station"));
                                        intent2.putExtra("image", evento.getString("url_image_station"));
                                        intent2.putExtra("epg", evento.getString("url_audio"));
                                        intent2.putExtra("que_es", "epg_station");
                                        intent2.putExtra("start_playback", true);

                                        pendingIntent = PendingIntent.getActivity(
                                                getApplicationContext(),
                                                0,
                                                intent2,
                                                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                                        );
                                        break;
                                    case "":
                                        break;
                                    default:
                                        Toast.makeText(getApplicationContext(), "Format de reproducció no compatible", Toast.LENGTH_LONG).show();
                                        break;
                                }



                                // Envía una notificación
                                String channel1 = "Notificació";
                                NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channel1);
                                builder.setContentTitle(evento.getString("name"));
                                builder.setContentText("Ara en directe! ➡️ Escolta'l");
                                builder.setSmallIcon(R.drawable.tune_noti);
                                builder.setContentIntent(pendingIntent);


                                Notification notification = builder.build();
                                NotificationManager notificationManager = (NotificationManager) getApplicationContext().getSystemService(NOTIFICATION_SERVICE);
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    NotificationChannel channel = new NotificationChannel(channel1, "Notificacions podcasts", NotificationManager.IMPORTANCE_DEFAULT);
                                    notificationManager.createNotificationChannel(channel);
                                }
                                notificationManager.notify(i + 1, notification);

                            }
                        }
                    }

                }
            } catch (JSONException e) {
                throw new RuntimeException(e);
            }
        }


        // Devuelve START_STICKY para que el servicio se reinicie automáticamente
        return START_STICKY;
    }



}
