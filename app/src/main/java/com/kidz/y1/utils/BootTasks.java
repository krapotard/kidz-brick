package com.kidz.y1.utils;

import android.widget.Toast;

import java.io.File;

/** Tasks run once when Kidz starts as the home app (self-update from the card). */
public class BootTasks {
    private BootTasks() { }

    /** @return true when an update was started and the caller should stop. */
    public static boolean run(android.content.Context ctx) {
        return trySelfUpdate(ctx);
    }

    /**
     * Installs <storage>/Kidz/update.apk (system uid allows pm install) then restarts Kidz.
     * The file is renamed to update.apk.done first so a failure can never loop.
     */
    static boolean trySelfUpdate(final android.content.Context ctx) {
        try {
            File dir = new File(android.os.Environment.getExternalStorageDirectory(), Constants.KIDZ_DIRECTORY_NAME);
            File apk = new File(dir, "update.apk");
            if (!apk.isFile()) {
                return false;
            }
            File done = new File(dir, "update.apk.done");
            if (done.exists()) {
                done.delete();
            }
            if (!apk.renameTo(done)) {
                android.widget.Toast.makeText(ctx,
                        Lang.s(com.kidz.y1.R.string.update_write_denied),
                        android.widget.Toast.LENGTH_LONG).show();
                return false;
            }
            android.widget.Toast.makeText(ctx, Lang.s(com.kidz.y1.R.string.updating_kidz),
                    android.widget.Toast.LENGTH_LONG).show();
            final String cmd = "pm install -r " + done.getAbsolutePath()
                    + " > " + new File(dir, "update.log").getAbsolutePath() + " 2>&1;"
                    + " am start -n com.kidz.y1/.activities.HomeActivity";
            new Thread(() -> {
                try {
                    Runtime.getRuntime().exec(new String[] {"sh", "-c", cmd}).waitFor();
                } catch (Exception e) {
                    Logger.e("BootTasks", "Self-update failed", e);
                }
            }).start();
            return true;
        } catch (Exception e) {
            Logger.e("BootTasks", "Self-update check failed", e);
            return false;
        }
    }

}
