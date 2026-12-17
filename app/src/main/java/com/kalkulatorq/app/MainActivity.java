package com.kalkulatorq.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/**
 * KalkulatorQ: kalkulator serbaguna.
 * Antarmuka dan logika perhitungan ada di assets/index.html; kelas ini
 * membungkusnya dalam WebView dan menyediakan jembatan clipboard,
 * izin notifikasi, pengingat lokal, cek update, dan timer.
 *
 * Semua jalur startup dibungkus pengaman: kegagalan notifikasi, izin,
 * jadwal, atau pemulihan state WebView tidak boleh membuat aplikasi
 * crash saat dibuka ("keeps stopping").
 */
public class MainActivity extends Activity {

    private static final int REQ_NOTIFICATIONS = 1001;
    private WebView webView;
    private boolean pageLoaded = false;
    private String pendingTab = null;

    public class Bridge {
        @JavascriptInterface
        public void copyText(String text) {
            try {
                runOnUiThread(() -> {
                    try {
                        ClipboardManager cm = (ClipboardManager)
                                getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) {
                            cm.setPrimaryClip(ClipData.newPlainText("KalkulatorQ", text));
                        }
                    } catch (Exception ignored) {
                    }
                });
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public void toast(String message) {
            try {
                runOnUiThread(() -> {
                    try {
                        Toast.makeText(MainActivity.this, message,
                                Toast.LENGTH_SHORT).show();
                    } catch (Exception ignored) {
                    }
                });
            } catch (Exception ignored) {
            }
        }

        /** Halaman mengirim pengaturan + teks notifikasi terlokalisasi. */
        @JavascriptInterface
        public void syncNotifications(String json) {
            try {
                NotificationHelper.sync(MainActivity.this, json);
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public String notificationPermissionStatus() {
            try {
                return NotificationHelper.permissionStatus(MainActivity.this);
            } catch (Exception e) {
                return "denied";
            }
        }

        @JavascriptInterface
        public void requestNotificationPermission() {
            try {
                runOnUiThread(() -> {
                    try {
                        NotificationHelper.prefs(MainActivity.this).edit()
                                .putBoolean(NotificationHelper.KEY_PERMISSION_ASKED, true)
                                .apply();
                        if (Build.VERSION.SDK_INT >= 33
                                && !NotificationHelper.permissionGranted(MainActivity.this)) {
                            requestPermissions(new String[]{
                                    android.Manifest.permission.POST_NOTIFICATIONS},
                                    REQ_NOTIFICATIONS);
                        } else {
                            sendPermissionResult();
                        }
                    } catch (Exception ignored) {
                        sendPermissionResult();
                    }
                });
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public void scheduleTimer(int seconds, String title, String body) {
            try {
                NotificationHelper.scheduleTimer(MainActivity.this, seconds, title, body);
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public void notifyResult(String title, String body) {
            try {
                NotificationHelper.resultFired(MainActivity.this, title, body);
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public void openUrl(String url) {
            try {
                if (url == null || !url.startsWith("https://github.com/armpxz/KalkulatorQ"))
                    return;
                Intent view = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url));
                view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(view);
            } catch (Exception ignored) {
            }
        }

        @JavascriptInterface
        public void cancelTimer() {
            try {
                NotificationHelper.cancelTimer(MainActivity.this);
            } catch (Exception ignored) {
            }
        }
    }

    private void sendPermissionResult() {
        try {
            if (webView == null || !pageLoaded) return;
            String status = NotificationHelper.permissionStatus(this);
            webView.evaluateJavascript(
                    "window.onNotificationPermissionResult && "
                            + "window.onNotificationPermissionResult("
                            + JSONObject.quote(status) + ")",
                    null);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIFICATIONS) {
            try {
                NotificationHelper.scheduleJobs(this);
            } catch (Exception ignored) {
            }
            sendPermissionResult();
        }
    }

    private void handleOpenTab(Intent intent) {
        try {
            if (intent == null) return;
            String tab = intent.getStringExtra("open_tab");
            if (tab == null || tab.isEmpty()) return;
            if (pageLoaded && webView != null) {
                webView.evaluateJavascript(
                        "window.KalkulatorQ && window.KalkulatorQ.showTab("
                                + JSONObject.quote(tab) + ")",
                        null);
            } else {
                pendingTab = tab;
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        try {
            setIntent(intent);
        } catch (Exception ignored) {
        }
        handleOpenTab(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            webView = new WebView(this);
            WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);  // localStorage: riwayat & pengaturan
            settings.setAllowFileAccess(true);
            settings.setAllowContentAccess(false);
            settings.setSupportZoom(false);
            settings.setBuiltInZoomControls(false);
            settings.setTextZoom(100);

            webView.setWebViewClient(new WebViewClient() {
                @Override
                public void onPageFinished(WebView view, String url) {
                    pageLoaded = true;
                    sendPermissionResult();
                    if (pendingTab != null) {
                        String tab = pendingTab;
                        pendingTab = null;
                        try {
                            view.evaluateJavascript(
                                    "window.KalkulatorQ && window.KalkulatorQ.showTab("
                                            + JSONObject.quote(tab) + ")",
                                    null);
                        } catch (Exception ignored) {
                        }
                    }
                }
            });
            webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
            setContentView(webView);
        } catch (Exception e) {
            // WebView tidak tersedia di perangkat: tampilkan pesan, jangan crash.
            webView = null;
            TextView fallback = new TextView(this);
            fallback.setText("KalkulatorQ tidak dapat dibuka karena WebView "
                    + "tidak tersedia di perangkat ini. Perbarui Android System "
                    + "WebView lalu coba lagi.");
            fallback.setTextSize(16);
            fallback.setPadding(48, 48, 48, 48);
            setContentView(fallback);
            return;
        }

        // Jadwal notifikasi tidak boleh menggagalkan pembukaan aplikasi.
        try {
            NotificationHelper.scheduleJobs(this);
        } catch (Exception ignored) {
        }
        handleOpenTab(getIntent());

        boolean restored = false;
        if (savedInstanceState != null) {
            try {
                restored = webView.restoreState(savedInstanceState) != null;
            } catch (Exception ignored) {
                restored = false;
            }
        }
        if (!restored) {
            try {
                webView.loadUrl("file:///android_asset/index.html");
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        try {
            if (webView != null) {
                webView.saveState(outState);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onBackPressed() {
        if (webView == null) {
            finish();
            return;
        }
        try {
            webView.evaluateJavascript(
                    "window.handleBack ? window.handleBack() : false",
                    value -> {
                        if (!"true".equals(value)) {
                            finish();
                        }
                    });
        } catch (Exception e) {
            finish();
        }
    }
}
