package com.mobile.radiosmobile.Preferences;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragment;
import androidx.preference.PreferenceManager;

import com.mobile.radiosmobile.BuildConfig;
import com.mobile.radiosmobile.R;

public class SobreFragment extends PreferenceFragment {
    private SharedPreferences.OnSharedPreferenceChangeListener listener;
    SharedPreferences prefs;
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // below line is used to add preference
        // fragment from our xml folder.
            addPreferencesFromResource(R.xml.quant);

        prefs = PreferenceManager.getDefaultSharedPreferences(getActivity());
        Preference version = findPreference("version");
        if (version != null) {
            version.setSummary(BuildConfig.VERSION_NAME);
        }
        Preference estat = findPreference("comprovar_estat");
        if (estat != null) {
            estat.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(@NonNull Preference preference) {
                    String url = "https://status.lacambra.synology.me/";
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setData(Uri.parse(url));
                    startActivity(i);
                    return false;
                }
            });
        }

        Preference web = findPreference("web");
        if (web != null) {
            web.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(@NonNull Preference preference) {
                    String url = "https://radios-mobile.lacambra.synology.me/";
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setData(Uri.parse(url));
                    startActivity(i);
                    return false;
                }
            });
        }

    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, String rootKey) {

    }
}