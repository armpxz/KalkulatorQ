package com.kalkulatorq.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Menerima alarm timer selesai lalu menampilkan notifikasi. */
public class TimerReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        NotificationHelper.timerFired(context,
                intent.getStringExtra("title"), intent.getStringExtra("body"));
    }
}
