package com.kalkulatorq.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

/**
 * KalkulatorQ: kalkulator serbaguna.
 * Antarmuka dan logika perhitungan ada di assets/index.html; kelas ini
 * membungkusnya dalam WebView dan menyediakan jembatan clipboard,
 * izin notifikasi, pengingat lokal, cek update, dan timer.
 */
public class MainActivity extends Activity {

    private static final int REQ_NOTIFICATIONS = 1001;
    private WebView webView;
    private boolean pageLoaded = false;
    private String pendingTab = null;

    public class Bridge {
        @JavascriptInterface
        public void copyText(String text) {
            runOnUiThread(() -> {
                ClipboardManager cm =
                        (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("KalkulatorQ", text));
                }
            });
        }

        @JavascriptInterface
        public void toast(String message) {
            runOnUiThread(() ->
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show());
        }

        /** Halaman mengirim pengaturan + teks notifikasi terlokalisasi. */
        @JavascriptInterface
        public void syncNotifications(String json) {
            NotificationHelper.sync(MainActivity.this, json);
        }

        @JavascriptInterface
        public String notificationPermissionStatus() {
            return NotificationHelper.permissionStatus(MainActivity.this);
        }

        @JavascriptInterface
        public void requestNotificationPermission() {
            runOnUiThread(() -> {
                NotificationHelper.prefs(MainActivity.this).edit()
                        .putBoolean(NotificationHelper.KEY_PERMISSION_ASKED, true)
                        .apply();
                if (Build.VERSION.SDK_INT >= 33
                        && !NotificationHelper.permissionGranted(MainActivity.this)) {
                    requestPermissions(
                            new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                            REQ_NOTIFICATIONS);
                } else {
                    sendPermissionResult();
                }
            });
        }

        @JavascriptInterface
        public void scheduleTimer(int seconds, String title, String body) {
            NotificationHelper.scheduleTimer(MainActivity.this, seconds, title, body);
        }

        @JavascriptInterface
        public void cancelTimer() {
            NotificationHelper.cancelTimer(MainActivity.this);
        }
    }

    private void sendPermissionResult() {
        if (webView == null || !pageLoaded) return;
        String status = NotificationHelper.permissionStatus(this);
        webView.evaluateJavascript(
                "window.onNotificationPermissionResult && window.onNotificationPermissionResult("
                        + JSONObject.quote(status) + ")",
                null);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIFICATIONS) {
            NotificationHelper.scheduleJobs(this);
            sendPermissionResult();
        }
    }

    private void handleOpenTab(Intent intent) {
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
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleOpenTab(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);      // localStorage: riwayat & pengaturan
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
                    view.evaluateJavascript(
                            "window.KalkulatorQ && window.KalkulatorQ.showTab("
                                    + JSONObject.quote(tab) + ")",
                            null);
                }
            }
        });
        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        setContentView(webView);
        NotificationHelper.scheduleJobs(this);
        handleOpenTab(getIntent());

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl("file:///android_asset/index.html");
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    public void onBackPressed() {
        webView.evaluateJavascript(
                "window.handleBack ? window.handleBack() : false",
                value -> {
                    if (!"true".equals(value)) {
                        finish();
                    }
                });
    }
}
