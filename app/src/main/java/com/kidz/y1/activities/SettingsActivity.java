package com.kidz.y1.activities;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;

import com.kidz.y1.utils.KidzSettings;
import com.kidz.y1.utils.Lang;
import com.kidz.y1.utils.Sfx;

/** Réglages for the child: wheel changes the value, previous/next change the line. */
public class SettingsActivity extends Activity {
    private static final int[] TITLE_IDS = {com.kidz.y1.R.string.set_brightness, com.kidz.y1.R.string.set_volume,
            com.kidz.y1.R.string.set_sleep, com.kidz.y1.R.string.set_timer, com.kidz.y1.R.string.set_language};
    private static final int ROWS = 5;
    private int row = 0;
    private SettingsView view;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Sfx.init(this);
        view = new SettingsView(this);
        setContentView(view);
    }

    private int idx(int r) {
        switch (r) {
            case 0: return KidzSettings.brightnessIndex(this);
            case 1: return KidzSettings.volumeIndex(this);
            case 2: return KidzSettings.sleepIndex(this);
            case 3: return KidzSettings.timerIndex(this);
            default: return Lang.index(this);
        }
    }

    private int count(int r) {
        switch (r) {
            case 0: return KidzSettings.BRIGHT.length;
            case 1: return KidzSettings.VOL_PCT.length;
            case 2: return KidzSettings.SLEEP_MS.length;
            case 3: return KidzSettings.TIMER_MIN.length;
            default: return Lang.CODES.length;
        }
    }

    private String label(int r) {
        int i = idx(r);
        switch (r) {
            case 0: return null; // drawn as segments
            case 1: return KidzSettings.VOL_PCT[i] + " %";
            case 2: return KidzSettings.SLEEP_LABEL[i];
            case 3: return i == 0 ? getString(com.kidz.y1.R.string.timer_never) : KidzSettings.TIMER_LABEL[i];
            default: return Lang.NAMES[i];
        }
    }

    private void change(int d) {
        int n = count(row);
        int v = Math.max(0, Math.min(n - 1, idx(row) + d));
        if (v == idx(row)) return;
        String[] keys = {"bright", "volmax", "sleep", "timer", "lang"};
        KidzSettings.set(this, keys[row], v);
        if (row == 4) {
            Lang.apply(this); // texts are drawn from resources each time: the new language shows at once
        } else if (row == 3) {
            KidzSettings.scheduleShutdown(this, KidzSettings.TIMER_MIN[v]);
        } else {
            KidzSettings.applyAll(this);
        }
        if (row == 0) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = KidzSettings.BRIGHT[v] / 255f;
            getWindow().setAttributes(lp);
        }
        Sfx.play();
        view.invalidate();
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent e) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                row = (row + ROWS - 1) % ROWS; Sfx.play(); view.invalidate(); return true;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                row = (row + 1) % ROWS; Sfx.play(); view.invalidate(); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_UP:
                change(-1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                change(1); return true;
            case KeyEvent.KEYCODE_BACK:
                finish(); return true;
            default:
                return super.onKeyUp(keyCode, e);
        }
    }

    private class SettingsView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        SettingsView(Context c) { super(c); }

        private void rr(Canvas c, float x, float y, float w, float h, float rad, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            r.set(x, y, x + w, y + h);
            c.drawRoundRect(r, rad, rad, p);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), s = w / 480f;
            c.drawColor(0xFF1E2227);
            p.setColor(0xFF2B3037);
            for (float x = 20 * s; x < w; x += 40 * s) for (float y = 20 * s; y < h; y += 40 * s) c.drawCircle(x, y, 3 * s, p);

            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextAlign(Paint.Align.LEFT);
            p.setColor(0xFFFFFFFF);
            p.setTextSize(26 * s);
            c.drawText(getString(com.kidz.y1.R.string.settings_title), 20 * s, 38 * s, p);

            float rowH = 46 * s, top = 52 * s, gap = 8 * s;
            for (int i = 0; i < ROWS; i++) {
                float y = top + i * (rowH + gap);
                boolean sel = i == row;
                rr(c, 20 * s, y + 5 * s, w - 40 * s, rowH, 14 * s, sel ? 0xFF8F1F1D : 0xFF2B3037);
                rr(c, 20 * s, y, w - 40 * s, rowH, 14 * s, sel ? 0xFFE8413F : 0xFF3A414A);
                p.setTextAlign(Paint.Align.LEFT);
                p.setColor(0xFFFFFFFF);
                p.setTextSize(22 * s);
                c.drawText(getString(TITLE_IDS[i]), 36 * s, y + 31 * s, p);
                float vx = w - 40 * s;
                String lab = label(i);
                if (lab != null) {
                    p.setTextAlign(Paint.Align.RIGHT);
                    p.setTextSize(24 * s);
                    c.drawText((sel && idx(i) > 0 ? "‹ " : "  ") + lab + (sel && idx(i) < count(i) - 1 ? " ›" : "  "), vx, y + 32 * s, p);
                } else {
                    int n = count(i), cur = idx(i);
                    for (int k = 0; k < n; k++) {
                        float sw = 18 * s, sx = vx - (n - k) * (sw + 6 * s) + 6 * s;
                        rr(c, sx, y + 8 * s, sw, 28 * s, 5 * s, k <= cur ? 0xFFFADF3B : 0x55FFFFFF);
                    }
                }
            }
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(15 * s);
            p.setColor(0xAAFFFFFF);
            String help = getString(com.kidz.y1.R.string.settings_help);
            p.setTextSize(15 * s);
            while (p.measureText(help) > w - 16 * s && p.getTextSize() > 9 * s) p.setTextSize(p.getTextSize() - 0.5f * s);
            c.drawText(help, w / 2, h - 10 * s, p);
        }
    }
}
