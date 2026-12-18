package com.kidz.y1.utils;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

/** Remembers the playback position per file and the last track played per album. */
public final class ResumeStore {
    private static final String PREFS = "kidz_resume";
    private static final String POS_PREFIX = "pos:";
    private static final String LAST_PREFIX = "last:";

    private ResumeStore() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Stories (folder Histoires), chaptered files and very long files resume; short music does not. */
    public static boolean isResumable(File file, boolean hasChapters, int durationMs) {
        String p = file.getAbsolutePath().toLowerCase(java.util.Locale.ROOT);
        return hasChapters || durationMs >= 20 * 60 * 1000 || p.contains("/histoires/");
    }

    public static void savePosition(Context c, File file, int posMs) {
        prefs(c).edit().putInt(POS_PREFIX + file.getAbsolutePath(), posMs).apply();
    }

    public static int getPosition(Context c, File file) {
        return prefs(c).getInt(POS_PREFIX + file.getAbsolutePath(), 0);
    }

    public static void clearPosition(Context c, File file) {
        prefs(c).edit().remove(POS_PREFIX + file.getAbsolutePath()).apply();
    }

    public static void saveLastTrack(Context c, File albumDir, File track) {
        if (albumDir == null) {
            return;
        }
        prefs(c).edit().putString(LAST_PREFIX + albumDir.getAbsolutePath(), track.getAbsolutePath()).apply();
    }

    public static String getLastTrack(Context c, File albumDir) {
        if (albumDir == null) {
            return null;
        }
        return prefs(c).getString(LAST_PREFIX + albumDir.getAbsolutePath(), null);
    }
}
