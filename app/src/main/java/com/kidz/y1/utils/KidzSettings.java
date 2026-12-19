package com.kidz.y1.utils;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.provider.Settings;

import com.kidz.y1.receivers.ShutdownReceiver;

/** Child-facing settings: brightness, volume cap, screen timeout, auto power-off, shutdown. */
public final class KidzSettings {
    public static final int[] BRIGHT = {25, 70, 130, 190, 255};
    public static final int[] SLEEP_MS = {15000, 30000, 60000, 120000, 300000};
    public static final String[] SLEEP_LABEL = {"15 s", "30 s", "1 min", "2 min", "5 min"};
    public static final int[] VOL_PCT = {30, 45, 60, 80, 100};
    public static final int[] TIMER_MIN = {0, 15, 30, 45, 60, 90};
    public static final String[] TIMER_LABEL = {"-", "15 min", "30 min", "45 min", "1 h", "1 h 30"};

    private KidzSettings() { }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("kidz_settings", Context.MODE_PRIVATE);
    }

    public static int get(Context c, String key, int def) { return sp(c).getInt(key, def); }
    public static void set(Context c, String key, int v) { sp(c).edit().putInt(key, v).commit(); }

    public static int brightnessIndex(Context c) { return get(c, "bright", 3); }
    public static int volumeIndex(Context c) { return get(c, "volmax", 3); }
    public static int sleepIndex(Context c) { return get(c, "sleep", 2); }
    public static int timerIndex(Context c) { return get(c, "timer", 0); }

    /** Highest allowed volume step for a stream. */
    public static int maxVolume(Context c, int stream) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        int max = am.getStreamMaxVolume(stream);
        return Math.max(1, Math.round(max * VOL_PCT[volumeIndex(c)] / 100f));
    }

    public static void clampVolume(Context c, int stream) {
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            int cap = maxVolume(c, stream);
            if (am.getStreamVolume(stream) > cap) am.setStreamVolume(stream, cap, 0);
        } catch (Throwable ignore) { }
    }

    public static void applyAll(Context c) {
        try {
            android.content.ContentResolver cr = c.getContentResolver();
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0);
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, BRIGHT[brightnessIndex(c)]);
            Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, SLEEP_MS[sleepIndex(c)]);
        } catch (Throwable ignore) { }
        clampVolume(c, AudioManager.STREAM_MUSIC);
    }

    /** Arms (or cancels, minutes == 0) the automatic power-off. */
    public static void scheduleShutdown(Context c, int minutes) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(c, 7, new Intent(c, ShutdownReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        if (minutes > 0) {
            am.set(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + minutes * 60000L, pi);
        }
    }

    public static void shutdown(Context c) {
        try {
            Intent i = new Intent("android.intent.action.ACTION_REQUEST_SHUTDOWN");
            i.putExtra("android.intent.extra.KEY_CONFIRM", false);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return;
        } catch (Throwable ignore) { }
        try {
            Class<?> sm = Class.forName("android.os.ServiceManager");
            Object b = sm.getMethod("getService", String.class).invoke(null, "power");
            Class<?> stub = Class.forName("android.os.IPowerManager$Stub");
            Object pm = stub.getMethod("asInterface", android.os.IBinder.class).invoke(null, b);
            pm.getClass().getMethod("shutdown", boolean.class, boolean.class).invoke(pm, false, false);
        } catch (Throwable t) {
            android.widget.Toast.makeText(c, Lang.s(com.kidz.y1.R.string.shutdown_failed, String.valueOf(t)),android.widget.Toast.LENGTH_LONG).show();
        }
    }
}
