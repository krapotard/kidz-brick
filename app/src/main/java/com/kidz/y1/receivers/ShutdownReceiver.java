package com.kidz.y1.receivers;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.kidz.y1.utils.KidzSettings;

/** Fired by the "arrêt automatique" timer. */
public class ShutdownReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        KidzSettings.shutdown(context);
    }
}
