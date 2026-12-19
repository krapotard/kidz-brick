package com.kidz.y1;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import com.kidz.y1.utils.Sfx;

public class KidzApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        com.kidz.y1.utils.Lang.init(this);
        // Android's key tick is a system setting that the system (or the stock app) can switch back on,
        // for instance right after power-on. Keep it off whoever changes it, not only when one of our
        // screens resumes, so that the "plop" is the only navigation sound from the very first scroll.
        final android.content.Context appCtx = this;
        com.kidz.y1.utils.Sfx.quiet(appCtx);
        try {
            getContentResolver().registerContentObserver(
                    android.provider.Settings.System.getUriFor("sound_effects_enabled"), false,
                    new android.database.ContentObserver(new android.os.Handler()) {
                        @Override public void onChange(boolean selfChange) {
                            com.kidz.y1.utils.Sfx.quiet(appCtx);
                        }
                    });
        } catch (Throwable ignore) { }
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            // Android's dry key tick can be switched back on by the stock UI: silence it again
            // every time one of our screens comes to the front.
            @Override public void onActivityResumed(final Activity a) {
                Sfx.quiet(a);
                com.kidz.y1.utils.Lang.apply(a);
            }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivityDestroyed(Activity a) { }
            // Window title kept as a harmless safeguard (the ROM script that matched on it is neutralised)
            @Override public void onActivityCreated(Activity a, Bundle b) {
                com.kidz.y1.utils.Lang.apply(a);
                try { a.getWindow().getAttributes().setTitle("Kidz"); } catch (Throwable ignore) { }
            }
            @Override public void onActivityStarted(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
        });
    }
}
