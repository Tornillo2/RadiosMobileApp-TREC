package com.mobile.radiosmobile.Components;

import android.content.Context;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.widget.TextView;

public class GradientTextView extends androidx.appcompat.widget.AppCompatTextView {

    private int mStartColor;
    private int mEndColor;

    public GradientTextView(Context context) {
        super(context);
        init();
    }

    public GradientTextView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public GradientTextView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        // Establecer valores predeterminados para los colores del gradiente
        mStartColor = 0xFF95DAFF;  // Color inicial (puedes cambiarlo)
        mEndColor = 0xFFD2EDFF;    // Color final (puedes cambiarlo)
    }

    // Método para establecer los colores del gradiente desde Java
    public void setGradientColors(int startColor, int endColor) {
        mStartColor = startColor;
        mEndColor = endColor;
        invalidate();  // Redibujar el TextView con los nuevos colores
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);

        // Solo aplicamos el gradiente si las dimensiones son válidas
        if (w > 0 && h > 0) {
            getPaint().setShader(new LinearGradient(0, 0, w, 0, mStartColor, mEndColor, Shader.TileMode.CLAMP));
        }
    }
}

