package com.kidz.y1.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.util.Locale;

/**
 * Interface language (English, French, Spanish). The choice lives in the "kidz_settings" preferences
 * under "lang"; until the child's parent picks one, the system language is used (English if it is
 * not one of ours). To add a language: add its code and name below, and a values-xx/strings.xml.
 */
public final class Lang {
    public static final String[] CODES = {"en", "fr", "es"};
    public static final String[] NAMES = {"English", "Français", "Español"};

    private static Context app;
    private static String systemLang = "en";

    private Lang() { }

    /** Call once from Application.onCreate, before any screen is shown. */
    public static void init(Context c) {
        app = c.getApplicationContext();
        systemLang = Locale.getDefault().getLanguage();
        apply(app);
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("kidz_settings", Context.MODE_PRIVATE);
    }

    /** Index in CODES of the language in use. */
    public static int index(Context c) {
        SharedPreferences p = sp(c);
        if (p.contains("lang")) {
            int v = p.getInt("lang", 0);
            return Math.max(0, Math.min(CODES.length - 1, v));
        }
        for (int i = 0; i < CODES.length; i++) {
            if (CODES[i].equals(systemLang)) return i;
        }
        return 0;
    }

    public static void set(Context c, int index) {
        sp(c).edit().putInt("lang", index).commit();
        apply(c);
    }

    /** Makes the resources of this context (and of the application) use the chosen language. */
    public static void apply(Context c) {
        Locale l = new Locale(CODES[index(c)]);
        update(c.getResources(), l);
        if (app != null) update(app.getResources(), l);
    }

    private static void update(Resources r, Locale l) {
        Configuration cfg = new Configuration(r.getConfiguration());
        if (l.equals(cfg.locale)) return;
        cfg.locale = l;
        r.updateConfiguration(cfg, r.getDisplayMetrics());
    }

    /** Text from anywhere in the app (view models, helpers) in the language in use. */
    public static String s(int id, Object... args) {
        if (app == null) return "";
        return args.length == 0 ? app.getString(id) : app.getString(id, args);
    }

    /** Names of the folders a profile may have on the card: the first one that exists is used. */
    public static String[] profileFolders(int tile) {
        return tile == 0
                ? new String[]{"Musique", "Music", "Música"}
                : new String[]{"Histoires", "Stories", "Historias"};
    }
}
