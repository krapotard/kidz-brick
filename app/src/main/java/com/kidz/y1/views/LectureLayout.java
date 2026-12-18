package com.kidz.y1.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

/** "Lecture" screen laid out like the mock-up: cover on a brick, title, big play circle, progress, volume. */
public class LectureLayout extends ViewGroup {
    private final BrickFrameLayout brick;
    private final ImageView cover;
    private final TextView title;
    private final TextView sub;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();

    private boolean playing = true;
    private float progress = 0f;
    private String cur = "0:00";
    private String tot = "0:00";
    private float volFrac = 0.5f;

    public LectureLayout(Context c) { this(c, null); }

    public LectureLayout(Context c, AttributeSet a) {
        super(c, a);
        setWillNotDraw(false);
        cover = new ImageView(c);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        brick = new BrickFrameLayout(c);
        brick.addView(cover, new android.widget.FrameLayout.LayoutParams(10, 10));
        addView(brick);
        title = new TextView(c);
        title.setTextColor(0xFFFFFFFF);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setMaxLines(3);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setGravity(Gravity.TOP | Gravity.START);
        addView(title);
        sub = new TextView(c);
        sub.setTextColor(0xFFC9CED6);
        sub.setMaxLines(2);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        addView(sub);
    }

    public ImageView getCoverView() { return cover; }

    /** Cover size (px) used for the given content area, so the activity can ask Glide for the right size. */
    public static int coverSizeFor(int w, int h) {
        float s = w / 480f;
        return (int) Math.max(60 * s, Math.min(160 * s, h - 138 * s));
    }

    public void setTexts(String t, String s) {
        if (!safeEq(title.getText().toString(), t)) title.setText(t);
        if (!safeEq(sub.getText().toString(), s)) sub.setText(s);
    }

    private static boolean safeEq(String a, String b) { return a == null ? b == null : a.equals(b); }

    public void setState(boolean playing, float progress, String cur, String tot, float volFrac) {
        this.playing = playing;
        this.progress = Math.max(0f, Math.min(1f, progress));
        this.cur = cur;
        this.tot = tot;
        this.volFrac = Math.max(0f, Math.min(1f, volFrac));
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec), h = MeasureSpec.getSize(hSpec);
        setMeasuredDimension(w, h);
        float s = w / 480f;
        int c = coverSizeFor(w, h);
        android.view.ViewGroup.LayoutParams lp = cover.getLayoutParams();
        if (lp.width != c || lp.height != c) {
            lp.width = c;
            lp.height = c;
        }
        brick.measure(MeasureSpec.makeMeasureSpec(c, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec((int) (c + 22 * s), MeasureSpec.EXACTLY));
        int x0 = (int) (20 * s + c + 28 * s);
        int tw = (int) (w - x0 - 20 * s);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, 30 * s);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_PX, 19 * s);
        float barTop = h - 84 * s;
        int avail = (int) (barTop - 26 * s - 14 * s - 14 * s - 50 * s);
        title.measure(MeasureSpec.makeMeasureSpec(tw, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max(avail, 40), MeasureSpec.AT_MOST));
        sub.measure(MeasureSpec.makeMeasureSpec(tw, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(Math.max((int) (50 * s), 20), MeasureSpec.AT_MOST));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int rr, int b) {
        int w = rr - l, h = b - t;
        float s = w / 480f;
        int c = coverSizeFor(w, h);
        int bx = (int) (20 * s), by = (int) (8 * s);
        brick.layout(bx, by, bx + brick.getMeasuredWidth(), by + brick.getMeasuredHeight());
        int x0 = (int) (20 * s + c + 28 * s);
        int ty = (int) (14 * s);
        title.layout(x0, ty, x0 + title.getMeasuredWidth(), ty + title.getMeasuredHeight());
        int sy = ty + title.getMeasuredHeight() + (int) (4 * s);
        sub.layout(x0, sy, x0 + sub.getMeasuredWidth(), sy + sub.getMeasuredHeight());
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float s = w / 480f;
        float pad = 20 * s;
        int cover = coverSizeFor((int) w, (int) h);
        float x0 = pad + cover + 28 * s;

        float rad = 26 * s;
        float barH = 16 * s;
        float barTop = h - 84 * s;
        float cy = barTop + barH / 2f;
        float cx = pad + rad;
        float barL = pad + 2 * rad + 14 * s;

        // play / pause circle at the start of the progress bar
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFADF3B);
        c.drawCircle(cx, cy, rad, p);
        p.setColor(0xFF1E2227);
        if (playing) {
            r.set(cx - 10 * s, cy - 12 * s, cx - 3 * s, cy + 12 * s);
            c.drawRoundRect(r, 2 * s, 2 * s, p);
            r.set(cx + 3 * s, cy - 12 * s, cx + 10 * s, cy + 12 * s);
            c.drawRoundRect(r, 2 * s, 2 * s, p);
        } else {
            path.reset();
            path.moveTo(cx - 7 * s, cy - 14 * s);
            path.lineTo(cx + 13 * s, cy);
            path.lineTo(cx - 7 * s, cy + 14 * s);
            path.close();
            c.drawPath(path, p);
        }
        p.setColor(0xFFFFFFFF);
        p.setTypeface(Typeface.DEFAULT_BOLD);

        // progress bar
        r.set(barL, barTop, w - pad, barTop + barH);
        p.setColor(0xFF3A3F47);
        c.drawRoundRect(r, 6 * s, 6 * s, p);
        float fillW = (w - pad - barL) * progress;
        if (fillW > 0) {
            r.set(barL, barTop, barL + Math.max(fillW, 8 * s), barTop + barH);
            p.setColor(0xFFFADF3B);
            c.drawRoundRect(r, 6 * s, 6 * s, p);
        }
        float tx = Math.min(w - pad - 12 * s, Math.max(barL + 12 * s, barL + fillW));
        r.set(tx - 12 * s, cy - 14 * s, tx + 12 * s, cy + 14 * s);
        p.setColor(0xFFFFFFFF);
        c.drawRoundRect(r, 5 * s, 5 * s, p);

        // times (compact, so "0:00:40" and "8:04:59" never touch the volume)
        float rowY = h - 30 * s;
        p.setTextSize(18 * s);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.LEFT);
        c.drawText(cur, barL, rowY + 6 * s, p);
        p.setTextAlign(Paint.Align.RIGHT);
        c.drawText(tot, w - pad, rowY + 6 * s, p);

        // speaker + 8 volume segments, centred under the bar
        float seg = 14 * s, gap = 4 * s;
        float group = 18 * s + 8 * s + 8 * (seg + gap) - gap;
        float gx = barL + ((w - pad - barL) - group) / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        path.reset();
        path.moveTo(gx, rowY - 3 * s);
        path.lineTo(gx + 5 * s, rowY - 3 * s);
        path.lineTo(gx + 11 * s, rowY - 9 * s);
        path.lineTo(gx + 11 * s, rowY + 9 * s);
        path.lineTo(gx + 5 * s, rowY + 3 * s);
        path.lineTo(gx, rowY + 3 * s);
        path.close();
        c.drawPath(path, p);
        float sx = gx + 26 * s;
        int on = Math.round(volFrac * 8);
        for (int i = 0; i < 8; i++) {
            p.setColor(i < on ? 0xFFFFFFFF : 0xFF3A3F47);
            r.set(sx + i * (seg + gap), rowY - 6 * s, sx + i * (seg + gap) + seg, rowY + 6 * s);
            c.drawRoundRect(r, 3 * s, 3 * s, p);
        }
    }
}
