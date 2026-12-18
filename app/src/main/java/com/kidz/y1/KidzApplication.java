package com.kidz.y1;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import com.kidz.y1.utils.Sfx;

public class KidzApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            // Android's dry key tick can be switched back on by the stock UI: silence it again
            // every time one of our screens comes to the front.
            @Override public void onActivityResumed(final Activity a) {
                Sfx.quiet(a);
            }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivityDestroyed(Activity a) { }
            // Window title kept as a harmless safeguard (the ROM script that matched on it is neutralised)
            @Override public void onActivityCreated(Activity a, Bundle b) {
                try { a.getWindow().getAttributes().setTitle("Kidz"); } catch (Throwable ignore) { }
            }
            @Override public void onActivityStarted(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
        });
    }
}
