package com.kidz.y1.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.widget.FrameLayout;

/** Gives its child the look of a building brick: studs on top, darker 3D edge underneath. */
public class BrickFrameLayout extends FrameLayout {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float s;

    public BrickFrameLayout(Context context) { this(context, null); }

    public BrickFrameLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        s = Math.max(0.7f, context.getResources().getDisplayMetrics().widthPixels / 480f);
        setWillNotDraw(false);
        setPadding(0, (int) (12 * s), 0, (int) (10 * s));
    }

    @Override
    protected void dispatchDraw(Canvas c) {
        float w = getWidth();
        float top = 12 * s;
        float bottom = getHeight() - 10 * s;
        float radius = 16 * s;

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF14171B);
        rect.set(0, top + 8 * s, w, bottom + 8 * s);
        c.drawRoundRect(rect, radius, radius, paint);

        int n = w > 150 * s ? 3 : 2;
        float sw = w * 0.17f, gap = w * 0.06f;
        float row = n * sw + (n - 1) * gap;
        float x0 = (w - row) / 2f;
        for (int i = 0; i < n; i++) {
            float x = x0 + i * (sw + gap);
            paint.setColor(0xFF14171B);
            rect.set(x, top - 11 * s, x + sw, top + 2 * s);
            c.drawRoundRect(rect, 5 * s, 5 * s, paint);
            paint.setColor(0xFF454B54);
            rect.set(x, top - 11 * s, x + sw, top - 1 * s);
            c.drawRoundRect(rect, 5 * s, 5 * s, paint);
        }
        paint.setColor(0xFF454B54);
        rect.set(0, top, w, bottom);
        c.drawRoundRect(rect, radius, radius, paint);
        super.dispatchDraw(c);
    }
}
