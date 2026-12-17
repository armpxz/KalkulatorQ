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
            try {
                NotificationHelper.runJob(getApplicationContext(), kind);
            } catch (Exception ignored) {
            } finally {
                try {
                    jobFinished(params, false);
                } catch (Exception ignored) {
                }
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }
}
