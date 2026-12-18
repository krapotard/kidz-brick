package com.kidz.y1.utils;

import android.content.Context;
import android.media.AudioManager;
import android.media.SoundPool;
import android.provider.Settings;

import com.kidz.y1.R;

/** Short "plop" for navigation. Also mutes Android's own dry key tick. */
public final class Sfx {
    private static SoundPool pool;
    private static int soundId;
    private static volatile boolean ready;

    private Sfx() { }

    /** Turns Android's own key tick off (cheap: only writes when it is on). */
    public static void quiet(Context ctx) {
        try {
            android.content.ContentResolver cr = ctx.getApplicationContext().getContentResolver();
            if (Settings.System.getInt(cr, "sound_effects_enabled", 1) != 0) {
                Settings.System.putInt(cr, "sound_effects_enabled", 0);
            }
        } catch (Throwable ignore) { }
    }

    public static synchronized void init(Context ctx) {
        quiet(ctx);
        if (pool != null) return;
        Context app = ctx.getApplicationContext();
        pool = new SoundPool(2, AudioManager.STREAM_MUSIC, 0);
        pool.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() {
            @Override public void onLoadComplete(SoundPool sp, int id, int status) { ready = status == 0; }
        });
        soundId = pool.load(app, R.raw.plop, 1);
    }

    public static void play() {
        SoundPool p = pool;
        if (p != null && ready) p.play(soundId, 0.8f, 0.8f, 1, 0, 1f);
    }
}
