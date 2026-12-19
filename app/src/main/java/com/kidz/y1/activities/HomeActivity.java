package com.kidz.y1.activities;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Environment;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Toast;

import com.kidz.y1.utils.Constants;
import com.kidz.y1.utils.KidzSettings;
import com.kidz.y1.utils.Sfx;
import com.kidz.y1.utils.NavigationHelper;

import java.io.File;

/** Home screen: three big brick tiles (Musique, Histoires, Radio). */
public class HomeActivity extends Activity {
    private static final int[] LABEL_IDS = {com.kidz.y1.R.string.tile_music, com.kidz.y1.R.string.tile_stories,
            com.kidz.y1.R.string.tile_radio, com.kidz.y1.R.string.tile_settings, com.kidz.y1.R.string.tile_shutdown};
    private static final int TILE_COUNT = 5;
    /** True until the first Home screen of this process is created, i.e. after every power-on. */
    private static boolean firstLaunchInProcess = true;

    private String label(int i) { return getString(LABEL_IDS[i]); }
    private static final int[] COLORS = {0xFF1F6FD0, 0xFFFF8A1F, 0xFF0F7A36, 0xFFE8413F, 0xFF5A6270};
    private static final int[] DARKS = {0xFF123F7A, 0xFFA85708, 0xFF094D22, 0xFF8F1F1D, 0xFF343A44};
    private static final String PREFS = "kidz_home";

    private HomeView view;
    private long shutdownArmedUntil = 0;
    private int selected = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (com.kidz.y1.utils.BootTasks.run(this)) {
            return;
        }
        try { // keep the USB plug/unplug tracker in step with reality after a reboot
            Intent st = registerReceiver(null, new IntentFilter("android.hardware.usb.action.USB_STATE"));
            boolean c = st != null && st.getBooleanExtra("connected", false);
            getSharedPreferences("kidz_usb", Context.MODE_PRIVATE).edit().putBoolean("connected", c).commit();
        } catch (Throwable ignore) { }
        selected = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("selected", 0);
        if (selected < 0 || selected >= TILE_COUNT || firstLaunchInProcess) {
            selected = 0; // a fresh start (power on) always opens on "Musique"
        }
        firstLaunchInProcess = false;
        Sfx.init(this);
        KidzSettings.applyAll(this);
        view = new HomeView(this);
        setContentView(view);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                move(-1);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                move(1);
                return true;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                open(selected);
                return true;
            case KeyEvent.KEYCODE_BACK:
                return true; // home screen: nothing behind
            default:
                return super.onKeyUp(keyCode, event);
        }
    }

    /** The FM radio app refuses to start while airplane mode is on (the Y1 ships with it on). */
    private void disableAirplaneModeForRadio() {
        try {
            android.content.ContentResolver cr = getContentResolver();
            if (android.provider.Settings.Global.getInt(cr, "airplane_mode_on", 0) == 1) {
                android.provider.Settings.Global.putInt(cr, "airplane_mode_on", 0);
                Intent i = new Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED);
                i.putExtra("state", false);
                sendBroadcast(i);
            }
        } catch (Throwable t) {
            Toast.makeText(this, getString(com.kidz.y1.R.string.airplane_error, String.valueOf(t)), Toast.LENGTH_LONG).show();
        }
    }

    private void move(int dir) {
        selected = (selected + dir + TILE_COUNT) % TILE_COUNT;
        shutdownArmedUntil = 0;
        Sfx.play();
        getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("selected", selected).apply();
        view.invalidate();
    }

    private void open(int index) {
        if (index == 2) {
            startActivity(new Intent(this, RadioActivity.class));
            return;
        }
        if (index == 3) {
            startActivity(new Intent(this, SettingsActivity.class));
            return;
        }
        if (index == 4) {
            if (shutdownArmedUntil > System.currentTimeMillis()) {
                KidzSettings.shutdown(this);
            } else {
                shutdownArmedUntil = System.currentTimeMillis() + 3000;
                view.invalidate();
                view.postDelayed(new Runnable() { public void run() { view.invalidate(); } }, 3100);
            }
            return;
        }
        File kidz = new File(Environment.getExternalStorageDirectory(), Constants.KIDZ_DIRECTORY_NAME);
        // The folders on the card keep their names whatever the interface language:
        // Musique / Histoires, or their English or Spanish equivalents if those exist instead.
        String[] names = com.kidz.y1.utils.Lang.profileFolders(index);
        File profile = new File(kidz, names[0]);
        for (String n : names) {
            File f = new File(kidz, n);
            if (f.isDirectory()) { profile = f; break; }
        }
        startActivity(NavigationHelper.createAlbumsIntent(this, profile, index));
    }

    /** Home carousel drawn like the mock-up: big centred brick, smaller neighbours, giant label, dots. */
    private class HomeView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();

        HomeView(Context c) {
            super(c);
        }

        private void fillRR(Canvas c, float x, float y, float w, float h, float rad, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            r.set(x, y, x + w, y + h);
            c.drawRoundRect(r, rad, rad, p);
        }

        private float batteryFraction() {
            try {
                android.content.Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (i != null) {
                    int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                    int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                    if (level >= 0 && scale > 0) {
                        return level / (float) scale;
                    }
                }
            } catch (Exception ignored) {
            }
            return 1f;
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth();
            float h = getHeight();
            float s = w / 480f;
            c.drawColor(0xFF1E2227);

            // base plate studs, 40px grid
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF2B3037);
            for (float y = 20 * s; y < h + 20 * s; y += 40 * s) {
                for (float x = 20 * s; x < w + 20 * s; x += 40 * s) {
                    c.drawCircle(x, y, 6.5f * s, p);
                }
            }

            // header: title + battery
            p.setColor(Color.WHITE);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextAlign(Paint.Align.LEFT);
            p.setTextSize(22 * s);
            c.drawText(getString(com.kidz.y1.R.string.home_title), 16 * s, 27 * s, p);
            drawBattery(c, w - 16 * s - 34 * s, 11 * s, s);

            int n = TILE_COUNT;
            int prev = (selected + n - 1) % n;
            int next = (selected + 1) % n;

            // vertical layout of the centre column
            float bigW = 200 * s;
            float bigH = 158 * s;
            float areaTop = 40 * s;
            float areaBottom = h - 28 * s;
            float labelSize = 46 * s;
            float colH = 9 * s + bigH + 9 * s + 10 * s + labelSize * 1.1f;
            float top = areaTop + (areaBottom - areaTop - colH) / 2f;
            float tileTop = top + 9 * s;
            float cx = w / 2f;
            float smallW = 84 * s;
            float smallH = 68 * s;
            float gap = 22 * s;

            // neighbours (60% opacity), bottom aligned with the big tile
            float bottom = tileTop + bigH;
            drawBrick(c, cx - bigW / 2 - gap - smallW, bottom - smallH, smallW, smallH, prev, 2, 54 * s, 16 * s, 6 * s, 16 * s, 9 * s, 0.6f, s, false);
            drawBrick(c, cx + bigW / 2 + gap, bottom - smallH, smallW, smallH, next, 2, 54 * s, 16 * s, 6 * s, 16 * s, 9 * s, 0.6f, s, false);
            // selected brick
            drawBrick(c, cx - bigW / 2, tileTop, bigW, bigH, selected, 4, 122 * s, 30 * s, 12 * s, 30 * s, 9 * s, 1f, s, true);

            // label
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.WHITE);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextAlign(Paint.Align.CENTER);
            float ls = labelSize;
            p.setTextSize(ls);
            while (p.measureText(label(selected)) > w * 0.9f && ls > 12) {
                ls -= 1;
                p.setTextSize(ls);
            }
            String shown = label(selected);
            if (selected == 4 && shutdownArmedUntil > System.currentTimeMillis()) shown = getString(com.kidz.y1.R.string.shutdown_again);
            while (p.measureText(shown) > w * 0.9f && ls > 12) {
                ls -= 1;
                p.setTextSize(ls);
            }
            c.drawText(shown, cx, tileTop + bigH + 9 * s + 10 * s + ls * 0.9f, p);

            // pagination dots
            float dotsY = h - 16 * s - 6 * s;
            float total = 28 * s + (n - 1) * 12 * s + (n - 1) * 10 * s;
            float x = cx - total / 2f;
            for (int i = 0; i < n; i++) {
                boolean sel = i == selected;
                float dw = sel ? 28 * s : 12 * s;
                p.setColor(Color.WHITE);
                p.setAlpha(sel ? 255 : 90);
                r.set(x, dotsY - 6 * s, x + dw, dotsY + 6 * s);
                c.drawRoundRect(r, 6 * s, 6 * s, p);
                x += dw + 10 * s;
            }
            p.setAlpha(255);
        }

        private void drawBattery(Canvas c, float x, float y, float s) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2.5f * s);
            p.setColor(Color.WHITE);
            r.set(x + 1 * s, y + 2 * s, x + 29 * s, y + 16 * s);
            c.drawRoundRect(r, 4 * s, 4 * s, p);
            p.setStyle(Paint.Style.FILL);
            float frac = batteryFraction();
            r.set(x + 4 * s, y + 5 * s, x + 4 * s + 22 * s * frac, y + 13 * s);
            c.drawRoundRect(r, 2 * s, 2 * s, p);
            r.set(x + 30 * s, y + 6 * s, x + 33 * s, y + 12 * s);
            c.drawRoundRect(r, 1.5f * s, 1.5f * s, p);
        }

        private void drawBrick(Canvas c, float x, float y, float bw, float bh, int idx, int studs,
                               float iconSize, float studW, float studGap, float unusedW, float studH,
                               float alpha, float s, boolean big) {
            int a = (int) (alpha * 255);
            int main = COLORS[idx];
            int dark = DARKS[idx];
            // studs on top
            float rowW = studs * studW + (studs - 1) * studGap;
            float sx = x + (bw - rowW) / 2f;
            for (int i = 0; i < studs; i++) {
                float px = sx + i * (studW + studGap);
                p.setStyle(Paint.Style.FILL);
                p.setColor(dark);
                p.setAlpha(a);
                r.set(px, y - studH - 2 * s, px + studW, y + 2 * s);
                c.drawRoundRect(r, 5 * s, 5 * s, p);
                p.setColor(main);
                p.setAlpha(a);
                r.set(px, y - studH - 2 * s, px + studW, y - 1 * s);
                c.drawRoundRect(r, 5 * s, 5 * s, p);
            }
            // shadow (3D edge) then body
            p.setStyle(Paint.Style.FILL);
            p.setColor(dark);
            p.setAlpha(a);
            r.set(x, y + 8 * s, x + bw, y + bh + 8 * s);
            c.drawRoundRect(r, 16 * s, 16 * s, p);
            p.setColor(main);
            p.setAlpha(a);
            r.set(x, y, x + bw, y + bh);
            c.drawRoundRect(r, 16 * s, 16 * s, p);
            if (big) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(4 * s);
                p.setColor(Color.WHITE);
                p.setAlpha(255);
                float o = 7 * s;
                r.set(x - o, y - o, x + bw + o, y + bh + 8 * s + o);
                c.drawRoundRect(r, 21 * s, 21 * s, p);
                p.setStyle(Paint.Style.FILL);
            }
            // icon
            c.save();
            c.translate(x + (bw - iconSize) / 2f, y + (bh - iconSize) / 2f);
            c.scale(iconSize / 100f, iconSize / 100f);
            if (idx == 0) {
                iconHead(c, a);
            } else if (idx == 1) {
                iconBook(c, a);
            } else if (idx == 2) {
                iconRadio(c, a);
            } else if (idx == 3) {
                iconGear(c, a);
            } else {
                iconPower(c, a);
            }
            c.restore();
            p.setAlpha(255);
        }

        private void rr(Canvas c, float x, float y, float w, float h, float rad, int color, int a) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setAlpha(a);
            r.set(x, y, x + w, y + h);
            c.drawRoundRect(r, rad, rad, p);
        }

        private void dot(Canvas c, float x, float y, float rad, int color, int a) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setAlpha(a);
            c.drawCircle(x, y, rad, p);
        }

        private void fillPath(Canvas c, int color, int a) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(color);
            p.setAlpha(a);
            c.drawPath(path, p);
        }

        private void iconHead(Canvas c, int a) {
            rr(c, 38, 6, 24, 12, 2, 0xFFFACE4E, a);
            rr(c, 34, 82, 32, 10, 2, 0xFFFACE4E, a);
            rr(c, 22, 16, 56, 68, 16, 0xFFFADF3B, a);
            dot(c, 39, 45, 4.2f, 0xFF000000, a);
            dot(c, 61, 45, 4.2f, 0xFF000000, a);
            path.reset();
            path.moveTo(36, 58);
            path.quadTo(50, 54, 66, 53);
            path.quadTo(68, 54, 66, 60);
            path.quadTo(60, 74, 46, 73);
            path.quadTo(35, 71, 36, 58);
            path.close();
            fillPath(c, 0xFF000000, a);
            path.reset();
            path.moveTo(40, 59);
            path.quadTo(52, 58, 63, 56);
            path.lineTo(64, 59);
            path.quadTo(52, 63, 40, 62);
            path.close();
            fillPath(c, 0xFFFFFFFF, a);
            path.reset();
            path.moveTo(45, 69);
            path.quadTo(52, 66, 60, 68);
            path.quadTo(54, 72, 45, 69);
            path.close();
            fillPath(c, 0xFFF04C3B, a);
            // headphones band
            path.reset();
            path.moveTo(15, 56);
            path.lineTo(15, 44);
            path.arcTo(new RectF(15, 9, 85, 79), 180, 180);
            path.lineTo(85, 56);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(7);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFFE8413F);
            p.setAlpha(a);
            c.drawPath(path, p);
            p.setStrokeCap(Paint.Cap.BUTT);
            rr(c, 8, 44, 17, 30, 7, 0xFFE8413F, a);
            rr(c, 75, 44, 17, 30, 7, 0xFFE8413F, a);
            rr(c, 12, 50, 5, 18, 2.5f, 0xFF9C1F1F, a);
            rr(c, 83, 50, 5, 18, 2.5f, 0xFF9C1F1F, a);
        }

        private void iconBook(Canvas c, int a) {
            rr(c, 10, 30, 80, 56, 8, 0xFF1F6FD0, a);
            rr(c, 10, 80, 80, 6, 3, 0xFF123F7A, a);
            rr(c, 16, 26, 32, 54, 4, 0xFFFFF4E0, a);
            rr(c, 52, 26, 32, 54, 4, 0xFFFFF4E0, a);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF1E2227);
            p.setAlpha(a);
            float[][] ln = {{22, 38, 42}, {22, 47, 42}, {22, 56, 36}, {58, 38, 78}, {58, 47, 78}, {58, 56, 72}};
            for (float[] l : ln) {
                c.drawLine(l[0], l[1], l[2], l[1], p);
            }
            p.setStrokeCap(Paint.Cap.BUTT);
            rr(c, 26, 16, 14, 11, 3, 0xFFFFF4E0, a);
            rr(c, 60, 16, 14, 11, 3, 0xFFFFF4E0, a);
        }

        private void iconGear(Canvas c, int a) {
            for (int k = 0; k < 8; k++) {
                c.save();
                c.rotate(k * 45f, 50, 50);
                rr(c, 43, 8, 14, 20, 3, 0xFFFADF3B, a);
                c.restore();
            }
            dot(c, 50, 50, 31, 0xFFFADF3B, a);
            dot(c, 50, 50, 13, 0xFF8F1F1D, a);
        }

        private void iconPower(Canvas c, int a) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(10);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFFFADF3B);
            p.setAlpha(a);
            r.set(21, 24, 79, 82);
            c.drawArc(r, -50, 280, false, p);
            c.drawLine(50, 14, 50, 50, p);
            p.setStrokeCap(Paint.Cap.BUTT);
        }

        private void iconRadio(Canvas c, int a) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFF1E2227);
            p.setAlpha(a);
            c.drawLine(72, 38, 86, 12, p);
            p.setStrokeCap(Paint.Cap.BUTT);
            dot(c, 86, 11, 5, 0xFFE8413F, a);
            rr(c, 22, 29, 14, 10, 2, 0xFFFADF3B, a);
            rr(c, 42, 29, 14, 10, 2, 0xFFFADF3B, a);
            rr(c, 12, 38, 76, 46, 8, 0xFFFADF3B, a);
            rr(c, 12, 78, 76, 6, 3, 0xFFC9A412, a);
            dot(c, 36, 60, 15, 0xFF1E2227, a);
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    dot(c, 30 + 6 * i, 54 + 6 * j, 2, 0xFFFADF3B, a);
                }
            }
            dot(c, 68, 52, 7, 0xFF1E2227, a);
            dot(c, 68, 52, 2.5f, 0xFFFADF3B, a);
            rr(c, 58, 65, 22, 6, 3, 0xFF1E2227, a);
        }
    }
}
