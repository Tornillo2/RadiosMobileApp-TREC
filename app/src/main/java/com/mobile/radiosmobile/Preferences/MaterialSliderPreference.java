package com.mobile.radiosmobile.Preferences;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;
import com.google.android.material.slider.Slider;
import com.mobile.radiosmobile.R;

public class MaterialSliderPreference extends Preference {
    private float value = 100f;
    private final float valueFrom = 0f;
    private final float valueTo = 100f;
    private boolean isBinding = false; // Evita bucles infinits en actualitzar el Slider

    public MaterialSliderPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.preference_material3_slider_full);
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        Slider slider = (Slider) holder.findViewById(R.id.material_slider);
        if (slider != null) {
            isBinding = true;
            slider.setValueFrom(valueFrom);
            slider.setValueTo(valueTo);

            // Ens assegurem que el valor està dins dels ràngers del slider per evitar crashes
            float safeValue = Math.max(valueFrom, Math.min(valueTo, value));
            slider.setValue(safeValue);
            isBinding = false;

            slider.addOnChangeListener((s, v, fromUser) -> {
                if (fromUser && !isBinding) {
                    if (callChangeListener(v)) {
                        setValue(v);
                    }
                }
            });
        }
    }

    public void setValue(float value) {
        if (value < valueFrom) value = valueFrom;
        if (value > valueTo) value = valueTo;

        if (this.value != value) {
            this.value = value;
            persistInt((int) value); // Guardem com a INT per coherència
            notifyChanged();
        }
    }

    @Override
    protected Object onGetDefaultValue(TypedArray a, int index) {
        return a.getInt(index, 100);
    }

    @Override
    protected void onSetInitialValue(Object defaultValue) {
        if (getSharedPreferences() != null) {
            // Llegim de forma segura directament del SharedPreferences per evitar el crash #0x0
            try {
                // Intentem llegir com a Int (ja que fas persistInt)
                value = getSharedPreferences().getInt(getKey(), defaultValue != null ? (Integer) defaultValue : 100);
            } catch (ClassCastException e) {
                try {
                    // Fallback si en versions antigues s'havia guardat com a Float
                    value = getSharedPreferences().getFloat(getKey(), defaultValue != null ? (Integer) defaultValue : 100f);
                } catch (ClassCastException e2) {
                    value = defaultValue != null ? (Integer) defaultValue : 100f;
                }
            }
        } else {
            value = defaultValue != null ? (Integer) defaultValue : 100f;
        }
    }

    public float getValue() {
        return value;
    }
}
