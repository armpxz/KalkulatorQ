package com.kalkulatorq.app;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** Pekerjaan latar belakang berkala: pengingat air/kesehatan dan cek update. */
public class NotificationJobService extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        String kind = params.getExtras() != null
                ? params.getExtras().getString("kind", "") : "";
        new Thread(() -> {
            NotificationHelper.runJob(getApplicationContext(), kind);
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
