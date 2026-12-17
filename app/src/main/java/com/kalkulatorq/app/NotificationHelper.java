package com.kalkulatorq.app;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PersistableBundle;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Calendar;

/**
 * Notifikasi lokal KalkulatorQ: pengingat minum air, pengingat kesehatan
 * harian, cek update release GitHub, dan timer selesai.
 * Semua jadwal lokal di perangkat; internet hanya untuk cek update.
 */
public final class NotificationHelper {

    public static final String PREFS = "kalkulatorq_notifications";
    public static final String KEY_PERMISSION_ASKED = "permission_asked";
    static final String CH_WATER = "water";
    static final String CH_HEALTH = "health";
    static final String CH_UPDATE = "update";
    static final String CH_TIMER = "timer";
    static final String CH_RESULT = "result";
    private static final int JOB_WATER = 4101;
    private static final int JOB_HEALTH = 4102;
    private static final int JOB_UPDATE = 4103;
    private static final int REQ_TIMER = 4201;
    private static final int REQ_HEALTH = 4202;
    static final String CURRENT_VERSION = "1.1.2";
    static final String RELEASES_URL = "https://github.com/armpxz/KalkulatorQ/releases";

    private NotificationHelper() {}

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Simpan pengaturan + teks terlokalisasi dari halaman, lalu jadwalkan ulang. */
    public static void sync(Context ctx, String json) {
        try {
            JSONObject o = new JSONObject(json);
            SharedPreferences.Editor e = prefs(ctx).edit();
            e.putBoolean("master", o.optBoolean("master", true));
            e.putBoolean("water", o.optBoolean("water", true));
            e.putBoolean("health", o.optBoolean("health", true));
            e.putBoolean("update", o.optBoolean("update", true));
            e.putBoolean("timer", o.optBoolean("timer", true));
            e.putBoolean("result", o.optBoolean("result", true));
            e.putBoolean("quiet", o.optBoolean("quiet", true));
            int wm = o.optInt("waterMinutes", 0);
            if (wm != 30 && wm != 60 && wm != 90 && wm != 120) {
                int oldHours = prefs(ctx).getInt("waterHours", 2);
                wm = Math.max(30, Math.min(120, oldHours * 60));
            }
            e.putInt("waterMinutes", wm);
            String ht = o.optString("healthTime", "08:00");
            e.putString("healthTime", ht.matches("\\d{2}:\\d{2}") ? ht : "08:00");
            JSONObject texts = o.optJSONObject("texts");
            if (texts != null) {
                java.util.Iterator<String> keys = texts.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    e.putString("txt_" + k, texts.optString(k, ""));
                }
            }
            e.apply();
        } catch (Exception ignored) {
        }
        scheduleJobs(ctx);
    }

    static String txt(Context ctx, String key, String fallback) {
        String v = prefs(ctx).getString("txt_" + key, "");
        return v == null || v.isEmpty() ? fallback : v;
    }

    public static boolean permissionGranted(Context ctx) {
        try {
            if (Build.VERSION.SDK_INT < 33) return true;
            return ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Exception e) {
            return false;
        }
    }

    public static String permissionStatus(Context ctx) {
        if (permissionGranted(ctx)) return "granted";
        return prefs(ctx).getBoolean(KEY_PERMISSION_ASKED, false) ? "denied" : "not_asked";
    }

    /**
     * Jadwalkan ulang semua pekerjaan berkala. Tidak pernah melempar:
     * kegagalan satu job (izin, API, atau kebijakan perangkat) tidak
     * boleh membuat aplikasi crash saat dibuka atau setelah reboot.
     */
    public static void scheduleJobs(Context ctx) {
        try {
            JobScheduler js = (JobScheduler)
                    ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            SharedPreferences p = prefs(ctx);
            boolean master = p.getBoolean("master", true);
            ComponentName svc = new ComponentName(ctx, NotificationJobService.class);
            long flex = 15 * 60_000L;

            try {
                if (master && p.getBoolean("water", true)) {
                    int minutes = p.getInt("waterMinutes", 60);
                    if (minutes != 30 && minutes != 60 && minutes != 90 && minutes != 120)
                        minutes = 60;
                    long period = minutes * 60_000L;
                    js.schedule(job(JOB_WATER, svc, "water")
                            .setPeriodic(period, Math.min(flex, period / 2)).build());
                } else {
                    js.cancel(JOB_WATER);
                }
            } catch (Exception ignored) {
            }
            try {
                js.cancel(JOB_HEALTH); // diganti alarm harian pada jam pilihan
                scheduleHealthAlarm(ctx, master && p.getBoolean("health", true));
            } catch (Exception ignored) {
            }
            try {
                if (master && p.getBoolean("update", true)) {
                    js.schedule(job(JOB_UPDATE, svc, "update")
                            .setPeriodic(24 * 3600_000L, flex)
                            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                            .build());
                } else {
                    js.cancel(JOB_UPDATE);
                }
            } catch (Exception ignored) {
            }
        } catch (Exception ignored) {
        }
    }

    private static JobInfo.Builder job(int id, ComponentName svc, String kind) {
        PersistableBundle extras = new PersistableBundle();
        extras.putString("kind", kind);
        return new JobInfo.Builder(id, svc)
                .setExtras(extras)
                .setPersisted(true);
    }

    static boolean quietNow(Context ctx) {
        if (!prefs(ctx).getBoolean("quiet", true)) return false;
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        return hour >= 22 || hour < 7;
    }

    static void ensureChannels(Context ctx) {
        try {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm =
                (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel(CH_WATER,
                txt(ctx, "chWater", "Pengingat minum air"), NotificationManager.IMPORTANCE_DEFAULT));
        nm.createNotificationChannel(new NotificationChannel(CH_HEALTH,
                txt(ctx, "chHealth", "Pengingat kesehatan"), NotificationManager.IMPORTANCE_DEFAULT));
        nm.createNotificationChannel(new NotificationChannel(CH_UPDATE,
                txt(ctx, "chUpdate", "Update aplikasi"), NotificationManager.IMPORTANCE_DEFAULT));
        nm.createNotificationChannel(new NotificationChannel(CH_TIMER,
                txt(ctx, "chTimer", "Timer"), NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel(CH_RESULT,
                txt(ctx, "chResult", "Hasil perhitungan"), NotificationManager.IMPORTANCE_DEFAULT));
        } catch (Exception ignored) {
        }
    }

    static void notify(Context ctx, int id, String channel, String title, String body,
                       Intent tapIntent) {
        try {
        SharedPreferences p = prefs(ctx);
        if (!p.getBoolean("master", true) || !permissionGranted(ctx)) return;
        ensureChannels(ctx);
        NotificationManager nm =
                (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        PendingIntent pi = PendingIntent.getActivity(ctx, id, tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(ctx, channel)
                : new Notification.Builder(ctx);
        b.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(pi)
                .setAutoCancel(true);
        nm.notify(id, b.build());
        } catch (Exception ignored) {
        }
    }

    static Intent openAppIntent(Context ctx, String tab) {
        Intent i = new Intent(ctx, MainActivity.class);
        i.putExtra("open_tab", tab);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return i;
    }

    /** Dipanggil NotificationJobService sesuai jenis pekerjaan. */
    public static void runJob(Context ctx, String kind) {
        try {
        SharedPreferences p = prefs(ctx);
        if (!p.getBoolean("master", true)) return;
        if ("water".equals(kind)) {
            if (!p.getBoolean("water", true) || quietNow(ctx)) return;
            notify(ctx, 5101, CH_WATER,
                    txt(ctx, "waterTitle", "Waktunya minum air 💧"),
                    txt(ctx, "waterBody", "Minum segelas air dulu yuk, jaga hidrasimu."),
                    openAppIntent(ctx, "bmi"));
        } else if ("health".equals(kind)) {
            if (!p.getBoolean("health", true) || quietNow(ctx)) return;
            notify(ctx, 5102, CH_HEALTH,
                    txt(ctx, "healthTitle", "Cek kesehatan hari ini"),
                    txt(ctx, "healthBody", "Hitung BMI, kebutuhan kalori, dan air minummu di KalkulatorQ."),
                    openAppIntent(ctx, "bmi"));
        } else if ("update".equals(kind)) {
            if (p.getBoolean("update", true)) checkUpdate(ctx);
        }
        } catch (Exception ignored) {
        }
    }

    /** Cek release terbaru GitHub; notifikasi sekali per versi baru. */
    public static void checkUpdate(Context ctx) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://api.github.com/repos/armpxz/KalkulatorQ/releases/latest");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "KalkulatorQ-Android");
            if (conn.getResponseCode() != 200) return;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
            JSONObject o = new JSONObject(sb.toString());
            String tag = o.optString("tag_name", "").replaceFirst("^v", "");
            String html = o.optString("html_url", RELEASES_URL);
            if (tag.isEmpty() || compareVersion(tag, CURRENT_VERSION) <= 0) return;
            SharedPreferences p = prefs(ctx);
            if (tag.equals(p.getString("notified_version", ""))) return;
            p.edit().putString("notified_version", tag).apply();
            Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(html));
            view.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            notify(ctx, 5103, CH_UPDATE,
                    txt(ctx, "updateTitle", "Update KalkulatorQ tersedia"),
                    txt(ctx, "updateBody", "Versi {v} sudah terbit. Ketuk untuk membuka halaman release.")
                            .replace("{v}", tag),
                    view);
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    static int compareVersion(String a, String b) {
        String[] pa = a.split("\\."), pb = b.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int va = i < pa.length ? parseIntSafe(pa[i]) : 0;
            int vb = i < pb.length ? parseIntSafe(pb[i]) : 0;
            if (va != vb) return va - vb;
        }
        return 0;
    }

    private static int parseIntSafe(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", ""));
        } catch (Exception e) {
            return 0;
        }
    }

    /** Alarm harian pengingat kesehatan pada jam pilihan (default 08:00). */
    static void scheduleHealthAlarm(Context ctx, boolean enabled) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, TimerReceiver.class);
            i.putExtra("kind", "health");
            PendingIntent pi = PendingIntent.getBroadcast(ctx, REQ_HEALTH, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            if (!enabled) {
                am.cancel(pi);
                return;
            }
            String ht = prefs(ctx).getString("healthTime", "08:00");
            int hour = 8, minute = 0;
            try {
                String[] parts = ht.split(":");
                hour = Math.max(0, Math.min(23, Integer.parseInt(parts[0])));
                minute = Math.max(0, Math.min(59, Integer.parseInt(parts[1])));
            } catch (Exception ignored) {
            }
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, hour);
            cal.set(Calendar.MINUTE, minute);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis())
                cal.add(Calendar.DAY_OF_YEAR, 1);
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP,
                    cal.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
        } catch (Exception ignored) {
        }
    }

    static void healthFired(Context ctx) {
        try {
            SharedPreferences p = prefs(ctx);
            if (!p.getBoolean("health", true) || quietNow(ctx)) return;
            notify(ctx, 5102, CH_HEALTH,
                    txt(ctx, "healthTitle", "Cek kesehatan hari ini"),
                    txt(ctx, "healthBody", "Hitung BMI, kebutuhan kalori, dan air minummu di KalkulatorQ."),
                    openAppIntent(ctx, "bmi"));
        } catch (Exception ignored) {
        }
    }

    /** Notifikasi hasil perhitungan seperti Space, bila dinyalakan. */
    public static void resultFired(Context ctx, String title, String body) {
        try {
            if (!prefs(ctx).getBoolean("result", true)) return;
            notify(ctx, 5105, CH_RESULT,
                    title == null || title.isEmpty()
                            ? txt(ctx, "resultTitle", "Hasil perhitungan") : title,
                    body == null ? "" : body,
                    openAppIntent(ctx, "hist"));
        } catch (Exception ignored) {
        }
    }

    /** Jadwalkan notifikasi timer selesai (alarm tidak eksak, tanpa izin khusus). */
    public static void scheduleTimer(Context ctx, long seconds, String title, String body) {
        try {
        cancelTimer(ctx);
        if (!prefs(ctx).getBoolean("master", true)
                || !prefs(ctx).getBoolean("timer", true)) return;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(ctx, TimerReceiver.class);
        i.putExtra("title", title);
        i.putExtra("body", body);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, REQ_TIMER, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long at = System.currentTimeMillis() + Math.max(1, seconds) * 1000L;
        if (Build.VERSION.SDK_INT >= 23) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, at, pi);
        }
        } catch (Exception ignored) {
        }
    }

    public static void cancelTimer(Context ctx) {
        try {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(ctx, TimerReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, REQ_TIMER, i,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pi != null) {
            am.cancel(pi);
            pi.cancel();
        }
        } catch (Exception ignored) {
        }
    }

    static void timerFired(Context ctx, String title, String body) {
        try {
        if (!prefs(ctx).getBoolean("timer", true)) return;
        notify(ctx, 5104, CH_TIMER,
                title == null || title.isEmpty()
                        ? txt(ctx, "timerTitle", "Timer selesai ⏰") : title,
                body == null || body.isEmpty()
                        ? txt(ctx, "timerBody", "Waktu hitung mundurmu sudah habis.") : body,
                openAppIntent(ctx, "other"));
        } catch (Exception ignored) {
        }
    }
}
