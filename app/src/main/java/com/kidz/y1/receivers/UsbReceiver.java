package com.kidz.y1.receivers;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

/**
 * Plugging the Y1 into a computer opens the stock Android interface (adult access, USB storage
 * prompt); unplugging brings Kidz back.
 */
public class UsbReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context ctx, Intent intent) {
        boolean connected = intent.getBooleanExtra("connected", false);
        SharedPreferences sp = ctx.getSharedPreferences("kidz_usb", Context.MODE_PRIVATE);
        boolean was = sp.getBoolean("connected", false);
        if (connected == was) {
            return; // only react to real plug / unplug, not to USB function changes
        }
        sp.edit().putBoolean("connected", connected).commit();
        if (connected) {
            Intent i = new Intent();
            i.setComponent(new ComponentName("com.innioasis.y1", "com.innioasis.y1.activity.SplashActivity"));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            // Android pops up its "turn on USB storage" prompt right at plug time, but a cold start of
            // the stock UI lands on top of it. Re-open the prompt once the stock UI is on screen.
            final PendingResult pr = goAsync();
            final SharedPreferences prefs = sp;
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                public void run() {
                    try {
                        if (prefs.getBoolean("connected", false)) {
                            Intent u = new Intent();
                            u.setComponent(new ComponentName("com.android.systemui",
                                    "com.android.systemui.usb.UsbStorageActivity"));
                            u.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            ctx.startActivity(u);
                        }
                    } catch (Throwable ignore) {
                    } finally {
                        pr.finish();
                    }
                }
            }, 4000);
        } else {
            // the stock app relaunches itself when the card is remounted: come back a bit later
            final Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.setClassName("com.kidz.y1", "com.kidz.y1.activities.HomeActivity");
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            Handler h = new Handler(Looper.getMainLooper());
            ctx.startActivity(home);
            h.postDelayed(new Runnable() { public void run() { ctx.startActivity(home); } }, 4000);
        }
    }
}
