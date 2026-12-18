package com.kidz.y1.views;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** Dark base plate with a grid of studs, like the Kidz mock-up. */
public class StudBackground extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    @Override
    public void draw(Canvas c) {
        float w = getBounds().width(), h = getBounds().height();
        float s = w / 480f;
        c.drawColor(0xFF1E2227);
        paint.setColor(0xFF2B3037);
        for (float y = 20 * s; y < h + 20 * s; y += 40 * s) {
            for (float x = 20 * s; x < w + 20 * s; x += 40 * s) {
                c.drawCircle(x, y, 6.5f * s, paint);
            }
        }
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter cf) { }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
