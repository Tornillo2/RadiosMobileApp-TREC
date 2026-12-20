package com.mobile.radiosmobile.Preferences;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;
import com.mobile.radiosmobile.R;
import com.mobile.radiosmobile.Services.ExoplayerService;

import android.content.ComponentName;

public class ConfiguracioFragment extends PreferenceFragmentCompat {
    private SharedPreferences.OnSharedPreferenceChangeListener listener;
    private SharedPreferences prefs;
    private ListenableFuture<MediaController> controllerFuture;
    private MediaController mediaController;

    @UnstableApi
    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.preferences, rootKey);

        prefs = PreferenceManager.getDefaultSharedPreferences(requireContext());
        
        updateAutoDependencies();
        initializeMediaController();

        listener = (prefs, key) -> {
            if ("automatic_podcasts".equals(key) || "automatic_bluetooth".equals(key)) {
                updateAutoDependencies();
            } else if ("volume".equals(key)) {
                updateVolume();
            }
        };

        prefs.registerOnSharedPreferenceChangeListener(listener);
    }

    private void updateAutoDependencies() {
        boolean autoPodcasts = prefs.getBoolean("automatic_podcasts", false);
        Preference listAuto = findPreference("llista_automatic");
        if (listAuto != null) {
            listAuto.setEnabled(autoPodcasts);
        }

        boolean autoBluetooth = prefs.getBoolean("automatic_bluetooth", false);
        Preference listAutoBT = findPreference("llista_automatic_bluetooth");
        if (listAutoBT != null) {
            listAutoBT.setEnabled(autoBluetooth);
        }
    }

    @UnstableApi
    private void initializeMediaController() {
        SessionToken sessionToken = new SessionToken(requireContext(), new ComponentName(requireContext(), ExoplayerService.class));
        controllerFuture = new MediaController.Builder(requireContext(), sessionToken).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();
                syncVolumeSlider();
            } catch (Exception e) {
                Log.e("ConfiguracioFragment", "Error connectant MediaController", e);
            }
        }, MoreExecutors.directExecutor());
    }

    private void syncVolumeSlider() {
        if (mediaController != null) {
            MaterialSliderPreference volumePref = findPreference("volume");
            if (volumePref != null) {
                float currentVolume = mediaController.getVolume();
                volumePref.setValue(currentVolume * 100f);
            }
        }
    }

    private void updateVolume() {
        if (mediaController != null) {
            int volumeValue;
            try {
                volumeValue = prefs.getInt("volume", 100);
            } catch (ClassCastException e) {
                // Fallback for transition if it was stored as float in the last run
                volumeValue = (int) prefs.getFloat("volume", 100f);
            }
            mediaController.setVolume(volumeValue / 100f);
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (prefs != null && listener != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(listener);
        }
    }
}
