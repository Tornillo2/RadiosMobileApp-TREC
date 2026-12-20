package com.mobile.radiosmobile.Services;

import android.content.Context;
import android.content.SharedPreferences;

public class ServicioHelper {

    private static final String PREF_NAME = "EstadoServicio";
    private static final String KEY_SERVICIO_ACTIVO = "servicioActivo";

    public static void guardarEstadoServicio(Context context, boolean servicioActivo) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putBoolean(KEY_SERVICIO_ACTIVO, servicioActivo);
        editor.apply();
    }

    public static boolean obtenerEstadoServicio(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return sharedPreferences.getBoolean(KEY_SERVICIO_ACTIVO, false);
    }
}