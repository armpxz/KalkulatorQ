package com.kalkulatorq.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Jadwalkan ulang pengingat setelah HP dinyalakan ulang. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            if (intent != null
                    && Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
                NotificationHelper.scheduleJobs(context);
            }
        } catch (Exception ignored) {
        }
    }
}
