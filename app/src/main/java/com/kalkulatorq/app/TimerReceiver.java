package com.kalkulatorq.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Menerima alarm timer selesai lalu menampilkan notifikasi. */
public class TimerReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            if (intent != null && "health".equals(intent.getStringExtra("kind"))) {
                NotificationHelper.healthFired(context);
            } else {
                NotificationHelper.timerFired(context,
                        intent != null ? intent.getStringExtra("title") : null,
                        intent != null ? intent.getStringExtra("body") : null);
            }
        } catch (Exception ignored) {
        }
    }
}
