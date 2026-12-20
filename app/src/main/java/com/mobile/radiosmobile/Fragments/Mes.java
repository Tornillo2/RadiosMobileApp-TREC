package com.mobile.radiosmobile.Fragments;


import android.content.Intent;
import android.content.SharedPreferences;

import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import com.mobile.radiosmobile.Activities.MainActivity;
import com.mobile.radiosmobile.Preferences.Configuracio;
import com.mobile.radiosmobile.Preferences.Quant;
import com.mobile.radiosmobile.R;


public class Mes extends PreferenceFragmentCompat {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.root_preferences, rootKey);
        Preference config = findPreference("config");

        Preference about = findPreference("about");

        Preference login = findPreference("log");

        login.setIcon(R.drawable.baseline_logout_24);
        login.setTitle("Tancar sessió");

        // Asigna el listener al evento de clic de la preferencia
        if (config != null) {
            config.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(@NonNull Preference preference) {
                    Intent intent = new Intent(getActivity(), Configuracio.class);
                    startActivity(intent);
                    return false;
                }
            });
        }

        if (about != null) {
            about.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(@NonNull Preference preference) {
                    Intent intent = new Intent(getActivity(), Quant.class);
                    startActivity(intent);
                    return false;
                }
            });
        }

        if (login != null) {
            login.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(@NonNull Preference preference) {
                    SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(getActivity());

                    SharedPreferences.Editor editor = sharedPreferences.edit();
                    editor.clear();
                    editor.apply();

                    Intent intent = new Intent(getActivity(), MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    startActivity(intent);
                    getActivity().finish();

                    return false;
                }
            });
        }
    }


    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = super.onCreateView(inflater, container, savedInstanceState);

        // Realiza las modificaciones necesarias



        return view;
    }






}