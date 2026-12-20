package com.mobile.radiosmobile.Preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.preference.PreferenceManager;
import android.util.AttributeSet;
import android.widget.TextView;

import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.mobile.radiosmobile.R;

public class PreferenceLayout extends Preference {

    private TextView ivSourceSelector;

    public PreferenceLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public PreferenceLayout(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
        super(context, attrs, defStyleAttr, defStyleRes);
    }

    public PreferenceLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public PreferenceLayout(Context context) {
        super(context);
    }





    @Override
    public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.itemView.setBackgroundColor(Color.parseColor("#f2faff"));
        SharedPreferences myPreferences = PreferenceManager.getDefaultSharedPreferences(getContext());

        ivSourceSelector = holder.itemView.findViewById(R.id.login_text);
        ivSourceSelector.setText(myPreferences.getString("nom_persona", null));
    }
}
