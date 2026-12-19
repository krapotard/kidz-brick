package com.kidz.y1.activities;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import com.kidz.y1.utils.KidzSettings;
import com.kidz.y1.utils.Sfx;

import dalvik.system.PathClassLoader;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Kid radio: drives the MediaTek FM chip directly (FMRadioNative from the stock FMRadio apk),
 * scans the band, reads each station's RDS name and keeps only the whitelisted ones.
 * Whitelist file (optional): Kidz/Radio.txt, one "RDSNAME=Display name" per line.
 * Every station found is logged to Kidz/radio_log.txt.
 */
public class RadioActivity extends Activity {
    private static final String[][] DEFAULT_LIST = {
            {"LENGADOC", "Lenga d'Oc"}, {"97.8", "France Culture"},
            {"MUSIQUE", "France Musique"}, {"NOSTALGI", "Nostalgie"}};

    private static class Station { float freq; String ps; String name; }

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Station> stations = new ArrayList<Station>();
    private final List<Station> found = new ArrayList<Station>();
    private int selected = 0;
    private volatile boolean scanning = true;
    private volatile boolean closed = false;
    private String status = "";
    private float scanFreq = 87.5f;
    private RadioView view;

    private Object nat;       // instance, or null if the native methods are static
    private static Class<?> sCls;
    private Class<?> cls;
    private MediaPlayer player;
    private boolean muted = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        status = getString(com.kidz.y1.R.string.radio_searching);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view = new RadioView(this);
        setContentView(view);
        Sfx.init(this);
        resolveFmStream();
        setVolumeControlStream(volStream);
        new Thread(new Runnable() { public void run() { work(); } }, "radio").start();
    }

    // ---------- reflection helpers ----------
    private Object call(String name, Class<?>[] types, Object... args) throws Exception {
        Method m = cls.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(Modifier.isStatic(m.getModifiers()) ? null : nat, args);
    }
    private static final Class<?>[] NONE = new Class<?>[0];
    private static final Class<?>[] F = {float.class};
    private static final Class<?>[] FZ = {float.class, boolean.class};
    private static final Class<?>[] Z = {boolean.class};
    private static final Class<?>[] I = {int.class};

    private void logLine(String s) {
        try {
            File d = new File(Environment.getExternalStorageDirectory(), "Kidz");
            FileWriter w = new FileWriter(new File(d, "radio_log.txt"), true);
            w.write(s + "\n");
            w.close();
        } catch (Throwable ignore) { }
    }

    private String readPs() {
        try {
            byte[] raw = (byte[]) call("getPS", NONE);
            if (raw == null) return "";
            StringBuilder sb = new StringBuilder();
            for (byte x : raw) { int c = x & 0xFF; if (c >= 32 && c < 127) sb.append((char) c); }
            return sb.toString().trim();
        } catch (Throwable t) { return ""; }
    }

    private List<String[]> whitelist() {
        List<String[]> l = new ArrayList<String[]>();
        File f = new File(new File(Environment.getExternalStorageDirectory(), "Kidz"), "Radio.txt");
        if (f.exists()) {
            try {
                BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
                String line;
                while ((line = r.readLine()) != null) {
                    line = line.trim();
                    if (line.length() == 0 || line.startsWith("#")) continue;
                    int eq = line.indexOf('=');
                    String key = (eq > 0 ? line.substring(0, eq) : line).trim().toUpperCase(Locale.ROOT);
                    String disp = eq > 0 ? line.substring(eq + 1).trim() : line.trim();
                    l.add(new String[]{key, disp});
                }
                r.close();
                if (!l.isEmpty()) return l;
            } catch (Throwable ignore) { }
        }
        for (String[] e : DEFAULT_LIST) l.add(e);
        return l;
    }

    // ---------- main worker ----------
    private void work() {
        try {
            try {
                android.provider.Settings.Global.putInt(getContentResolver(), "airplane_mode_on", 0);
                Intent i = new Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED);
                i.putExtra("state", false);
                sendBroadcast(i);
            } catch (Throwable ignore) { }
            try { // make sure the stock radio app does not hold the chip
                AudioManager unused = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
                am.getClass().getMethod("forceStopPackage", String.class).invoke(am, "com.mediatek.FMRadio");
            } catch (Throwable ignore) { }

            // The native library can only be loaded by ONE class loader per process: keep the class
            // for the whole life of the process, otherwise a 2nd visit fails with UnsatisfiedLinkError.
            synchronized (RadioActivity.class) {
                if (sCls == null) {
                    PathClassLoader cl = new PathClassLoader("/system/app/FMRadio.apk", "/system/lib", getClassLoader());
                    sCls = Class.forName("com.mediatek.FMRadio.FMRadioNative", true, cl);
                }
            }
            cls = sCls;
            Method probe = cls.getDeclaredMethod("opendev", NONE);
            if (!Modifier.isStatic(probe.getModifiers())) nat = cls.newInstance();

            logLine("=== scan " + new java.util.Date() + " ===");
            Object ok = call("opendev", NONE);
            logLine("opendev=" + ok);
            ok = call("powerup", F, 87.5f);
            logLine("powerup=" + ok);
            try { logLine("isRDSsupport=" + call("isRDSsupport", NONE)); } catch (Throwable t) { logLine("isRDSsupport: " + t); }
            try { logLine("chipid=" + call("getchipid", NONE)); } catch (Throwable t) { logLine("chipid: " + t); }
            try { logLine("rdsset=" + call("rdsset", Z, true)); } catch (Throwable t) { logLine("rdsset: " + t); }
            try { call("setmute", Z, false); } catch (Throwable t) { logLine("setmute: " + t); }

            List<String[]> wl = whitelist();
            boolean cached = false;
            if (!getIntent().getBooleanExtra("rescan", false)) {
                String c = getSharedPreferences("kidz_radio", Context.MODE_PRIVATE).getString("stations", "");
                for (String part : c.split(";")) {
                    String[] x = part.split("\\|");
                    if (x.length == 2) {
                        try {
                            Station st = new Station();
                            st.freq = Float.parseFloat(x[0]); st.name = x[1]; st.ps = "";
                            stations.add(st);
                        } catch (Throwable ignore) { }
                    }
                }
                cached = !stations.isEmpty();
                if (cached) logLine("stations en mémoire : " + stations.size());
            }
            float f = 87.5f;
            int guard = cached ? 999 : 0;
            while (!closed && guard++ < 80) {
                Float n = (Float) call("seek", FZ, f, true);
                float nf = Math.round(n * 10f) / 10f;
                logLine("seek(" + f + ") -> " + n);
                if (nf <= f || nf > 108.0f || nf < 87.4f) break;
                f = nf;
                scanFreq = f;
                ui.post(new Runnable() { public void run() { view.invalidate(); } });
                String ps = "";
                try { call("tune", F, f); } catch (Throwable t) { logLine("tune: " + t); }
                try { call("rdsset", Z, true); } catch (Throwable t) { }
                try { logLine("  rssi=" + call("readRssi", NONE)); } catch (Throwable t) { }
                long end = System.currentTimeMillis() + 6000;
                long psSince = 0;
                int polls = 0;
                while (System.currentTimeMillis() < end && !closed) {
                    Object ev = null;
                    try { ev = call("readrds", NONE); } catch (Throwable t) { ev = "ERR " + t; }
                    int evi = (ev instanceof Number) ? ((Number) ev).intValue() : 0;
                    if ((evi & 8) != 0) {          // "programme name received" event
                        ps = readPs();
                        if (ps.length() >= 3 && psSince == 0) psSince = System.currentTimeMillis();
                    }
                    if (polls < 2 || evi != 0) logLine("  poll" + polls + " ev=" + ev + " ps='" + ps + "'");
                    polls++;
                    if (ps.length() >= 3 && psSince != 0 && System.currentTimeMillis() - psSince > 1500) break;
                    try { Thread.sleep(250); } catch (InterruptedException e) { }
                }
                logLine(String.format(Locale.ROOT, "station %.1f PS='%s'", f, ps));
                String up = ps.toUpperCase(Locale.ROOT);
                Station all = new Station();
                all.freq = f; all.ps = ps; all.name = ps.length() > 0 ? ps : String.format(Locale.ROOT, "%.1f", f);
                found.add(all);
                for (String[] e : wl) {
                    if (isFreq(e[0])) continue;
                    if (up.contains(e[0])) {
                        Station s = new Station();
                        s.freq = f; s.ps = ps; s.name = e[1];
                        stations.add(s);
                        break;
                    }
                }
            }
            if (!cached) {
                for (String[] e : wl) {
                    if (!isFreq(e[0]) || closed) continue;
                    float pf = Float.parseFloat(e[0]);
                    boolean already = false;
                    for (Station st : stations) if (Math.abs(st.freq - pf) < 0.05f) already = true;
                    if (already) continue;
                    scanFreq = pf;
                    ui.post(new Runnable() { public void run() { view.invalidate(); } });
                    try { call("tune", F, pf); } catch (Throwable t) { logLine("tune: " + t); }
                    try { Thread.sleep(1200); } catch (InterruptedException ie) { }
                    int rssi = -200;
                    try { rssi = ((Number) call("readRssi", NONE)).intValue(); } catch (Throwable t) { }
                    logLine(String.format(Locale.ROOT, "frequence fixe %.1f (%s) rssi=%d", pf, e[1], rssi));
                    if (rssi >= -90) {
                        Station st = new Station();
                        st.freq = pf; st.ps = ""; st.name = e[1];
                        stations.add(st);
                    }
                }
                java.util.Collections.sort(stations, new java.util.Comparator<Station>() {
                    public int compare(Station a, Station b) { return Float.compare(a.freq, b.freq); }
                });
            }
            scanning = false;
            if (!cached && !stations.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (Station st : stations) sb.append(String.format(Locale.ROOT, "%.1f", st.freq)).append('|').append(st.name.replace(';', ' ').replace('|', ' ')).append(';');
                getSharedPreferences("kidz_radio", Context.MODE_PRIVATE).edit().putString("stations", sb.toString()).commit();
            }
            if (stations.isEmpty() && !found.isEmpty()) {
                logLine("aucune radio de la liste reconnue : affichage de toutes les stations");
                stations.addAll(found);
            }
            if (stations.isEmpty()) {
                status = getString(com.kidz.y1.R.string.radio_none);
            } else {
                status = "";
                playSelected();
            }
            ui.post(new Runnable() { public void run() { view.invalidate(); } });
        } catch (final Throwable t) {
            scanning = false;
            logLine("ERREUR: " + t);
            ui.post(new Runnable() {
                public void run() {
                    Toast.makeText(RadioActivity.this, getString(com.kidz.y1.R.string.radio_toast, String.valueOf(t)), Toast.LENGTH_LONG).show();
                    status = getString(com.kidz.y1.R.string.radio_error);
                    view.invalidate();
                }
            });
        }
    }

    private static boolean isFreq(String k) {
        try { float v = Float.parseFloat(k); return v > 70f && v < 110f; } catch (Throwable t) { return false; }
    }

    private void playSelected() {
        try {
            Station s = stations.get(selected);
            call("setmute", Z, true);
            call("tune", F, s.freq);
            if (player == null) {
                player = new MediaPlayer();
                player.setAudioStreamType(volStream);
                player.setDataSource("MEDIATEK://MEDIAPLAYER_PLAYERTYPE_FM");
                player.prepare();
                player.start();
            }
            call("setmute", Z, muted);
        } catch (Throwable t) {
            logLine("playSelected: " + t);
        }
    }

    // ---------- keys ----------
    private boolean longHandled = false;

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent e) {
        if ((keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)
                && e.getRepeatCount() > 0 && !longHandled && !scanning) {
            longHandled = true;
            final Intent again = new Intent(this, RadioActivity.class);
            again.putExtra("rescan", true);
            finish();
            ui.postDelayed(new Runnable() { public void run() { startActivity(again); } }, 1200);
            return true;
        }
        return super.onKeyDown(keyCode, e);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent e) {
        if (longHandled) return true;
        switch (keyCode) {
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                step(-1); return true;
            case KeyEvent.KEYCODE_MEDIA_NEXT:
                step(1); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_UP:
                changeVolume(-1); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                changeVolume(1); return true;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (!scanning) {
                    muted = !muted;
                    try { call("setmute", Z, muted); } catch (Throwable t) { }
                    view.invalidate();
                }
                return true;
            case KeyEvent.KEYCODE_BACK:
                finish(); return true;
            default:
                return super.onKeyUp(keyCode, e);
        }
    }

    private long volShownUntil = 0;
    /** MediaTek has a dedicated FM stream (AudioSystem.STREAM_FM); volume must be set on it. */
    private int volStream = AudioManager.STREAM_MUSIC;

    private void resolveFmStream() {
        try {
            Class<?> as = Class.forName("android.media.AudioSystem");
            volStream = as.getField("STREAM_FM").getInt(null);
        } catch (Throwable t) {
            volStream = AudioManager.STREAM_MUSIC;
        }
        logLine("flux volume = " + volStream);
    }

    /** Wheel = volume, like in the player. */
    private void changeVolume(int d) {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            int max = KidzSettings.maxVolume(this, volStream);
            int cur = am.getStreamVolume(volStream);
            int nv = Math.max(0, Math.min(max, cur + d));
            am.setStreamVolume(volStream, nv, 0);
            logLine("volume " + cur + " -> " + nv + " / " + max + " (flux " + volStream + ")");
        } catch (Throwable ignore) { }
        volShownUntil = System.currentTimeMillis() + 1500;
        view.invalidate();
        ui.postDelayed(new Runnable() { public void run() { view.invalidate(); } }, 1600);
    }

    private void step(int d) {
        if (scanning || stations.isEmpty()) return;
        selected = (selected + d + stations.size()) % stations.size();
        Sfx.play();
        muted = false;
        playSelected();
        view.invalidate();
    }

    @Override
    protected void onDestroy() {
        closed = true;
        try { if (player != null) { player.stop(); player.release(); } } catch (Throwable ignore) { }
        try { if (cls != null) { call("setmute", Z, true); call("powerdown", I, 0); call("closedev", NONE); } } catch (Throwable ignore) { }
        super.onDestroy();
    }

    // ---------- drawing ----------
    private class RadioView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        RadioView(Context c) { super(c); }

        private void rr(Canvas c, float x, float y, float w, float h, float rad, int color) {
            p.setColor(color); r.set(x, y, x + w, y + h); c.drawRoundRect(r, rad, rad, p);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), s = w / 480f;
            c.drawColor(0xFF1E2227);
            p.setColor(0xFF2B3037);
            for (float x = 20 * s; x < w; x += 40 * s) for (float y = 20 * s; y < h; y += 40 * s) c.drawCircle(x, y, 3 * s, p);

            p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextAlign(Paint.Align.LEFT);
            p.setColor(0xFFFFFFFF); p.setTextSize(26 * s);
            c.drawText(getString(com.kidz.y1.R.string.radio_title), 20 * s, 40 * s, p);

            float bw = 300 * s, bh = 150 * s, bx = (w - bw) / 2, by = 70 * s;
            rr(c, bx, by + 6 * s, bw, bh, 18 * s, 0xFF094D22);
            rr(c, bx, by, bw, bh, 18 * s, 0xFF0F7A36);
            for (int i = 0; i < 4; i++) {
                float sx = bx + 45 * s + i * 70 * s;
                rr(c, sx - 16 * s, by - 8 * s, 32 * s, 12 * s, 6 * s, 0xFF0F7A36);
            }
            p.setTextAlign(Paint.Align.CENTER); p.setColor(0xFFFFFFFF);
            if (scanning) {
                p.setTextSize(30 * s);
                c.drawText(getString(com.kidz.y1.R.string.radio_searching), w / 2, by + 70 * s, p);
                p.setTextSize(44 * s);
                c.drawText(String.format(Locale.ROOT, "%.1f", scanFreq), w / 2, by + 120 * s, p);
            } else if (stations.isEmpty()) {
                p.setTextSize(28 * s);
                c.drawText(status, w / 2, by + 85 * s, p);
            } else {
                Station st = stations.get(selected);
                p.setTextSize(38 * s);
                c.drawText(st.name, w / 2, by + 75 * s, p);
                p.setTextSize(30 * s);
                c.drawText(String.format(Locale.ROOT, "%.1f MHz", st.freq) + (muted ? "  " + getString(com.kidz.y1.R.string.radio_muted) : ""), w / 2, by + 120 * s, p);
                float dx = w / 2 - (stations.size() - 1) * 14 * s;
                for (int i = 0; i < stations.size(); i++) {
                    p.setColor(i == selected ? 0xFFFFFFFF : 0x5AFFFFFF);
                    c.drawCircle(dx + i * 28 * s, h - 40 * s, (i == selected ? 7 : 5) * s, p);
                }
            }
            if (System.currentTimeMillis() < volShownUntil) {
                try {
                    AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
                    int max = KidzSettings.maxVolume(RadioActivity.this, volStream);
                    int cur = Math.min(max, am.getStreamVolume(volStream));
                    float bx2 = 90 * s, bw2 = w - 180 * s, by2 = h - 90 * s;
                    rr(c, bx2, by2, bw2, 14 * s, 7 * s, 0xFF2B3037);
                    rr(c, bx2, by2, Math.max(14 * s, bw2 * cur / Math.max(1, max)), 14 * s, 7 * s, 0xFFFADF3B);
                } catch (Throwable ignore) { }
            }
        }
    }
}
