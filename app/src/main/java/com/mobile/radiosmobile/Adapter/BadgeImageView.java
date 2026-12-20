package com.mobile.radiosmobile.Adapter;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.util.AttributeSet;
import android.widget.ImageView;

import com.makeramen.roundedimageview.RoundedImageView;

public class BadgeImageView extends RoundedImageView {
    private int badgeCount = 0;
    private Bitmap badgeBitmap;

    public BadgeImageView(Context context) {
        super(context);
    }

    public BadgeImageView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setBadgeCount(int count) {
        this.badgeCount = count;
        updateBadgeBitmap();
        invalidate(); // Redraw the ImageView with the updated badge
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        if (badgeBitmap != null) {
            int width = canvas.getWidth();
            int badgeSize = badgeBitmap.getWidth();
            canvas.drawBitmap(badgeBitmap, width - badgeSize, 0, null);
        }
    }

    private void updateBadgeBitmap() {
        Paint paint = new Paint();
        paint.setColor(Color.RED);
        paint.setTextSize(50);
        paint.setAntiAlias(true);

        int size = 100; // Set the badge size
        badgeBitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(badgeBitmap);
        canvas.drawCircle(size / 2, size / 2, size / 2, paint);
        paint.setColor(Color.WHITE);
        String text = String.valueOf(badgeCount);
        float textWidth = paint.measureText(text);
        float x = (size - textWidth) / 2;
        float y = (size / 2) - ((paint.descent() + paint.ascent()) / 2);
        canvas.drawText(text, x, y, paint);
    }
}