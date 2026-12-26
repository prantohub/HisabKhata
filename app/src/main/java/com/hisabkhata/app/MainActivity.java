package com.hisabkhata.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.IntentSenderRequest;
import androidx.annotation.NonNull;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewCompat;

import com.google.android.gms.auth.GoogleAuthUtil;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.Scope;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import org.json.JSONObject;
import androidx.webkit.WebViewFeature;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Hisab Khata for Android. The web app (web/index.html) is packed inside the APK and shown full-screen.
 * The owner signs in with Google on the phone; the page then keeps the books in that person's own
 * Google Drive. This class adds what a plain WebView is missing: Google sign-in and Drive access
 * tokens, report/invoice pop-ups, printing and Save as PDF, downloads, file uploads, camera and location.
 */
public class MainActivity extends AppCompatActivity {
    /** the running screen, so a widget's refresh button can ask the page for fresh figures */
    private static volatile java.lang.ref.WeakReference<MainActivity> live;
    /** where a tapped widget wants to go; the page takes it with HKAndroid.takeOpen() */
    private volatile String pendingOpen;

    /** Widget refresh: if the app is running, have the page send its latest figures now. */
    public static void pokeWidgets() {
        MainActivity a = live == null ? null : live.get();
        if (a == null || a.web == null) return;
        a.runOnUiThread(() -> { if (a.web != null && a.pageTrusted) a.web.evaluateJavascript("window.hkwPushNow&&hkwPushNow()", null); });
    }

    private void takeWidgetIntent(Intent i) {
        if (i == null) return;
        String o = i.getStringExtra(com.hisabkhata.app.widgets.WidgetBase.EXTRA_OPEN);
        if (o == null) return;
        i.removeExtra(com.hisabkhata.app.widgets.WidgetBase.EXTRA_OPEN);
        pendingOpen = o;
        if (web != null && pageTrusted) web.evaluateJavascript("window.hkwOpenPending&&hkwOpenPending()", null);
    }

    private ActivityResultLauncher<String> notifLauncher;
    private SwipeRefreshLayout swipe;
    private View splash;
    private long splashAt;
    private volatile boolean pullOk = true;
    private final Runnable pullStop = () -> { if (swipe != null) swipe.setRefreshing(false); };

    /** The bundled web files are served from this (virtual, on-device) https address. */
    private static final String ASSET_HOST = "appassets.androidplatform.net";
    private static final String START_URL = "https://" + ASSET_HOST + "/assets/index.html";
    private static final String DRIVE_FILE = "https://www.googleapis.com/auth/drive.file";
    private static final String USER_EMAIL = "https://www.googleapis.com/auth/userinfo.email";

    private FrameLayout root;
    private WebView web;
    private ProgressBar progress;
    private View errorView;
    private final List<View> popups = new ArrayList<>();      // pop-up containers, top one last
    private final List<WebView> popupWebs = new ArrayList<>();

    private WebViewAssetLoader assetLoader;
    private Updater updater;
    private CredentialManager credentials;
    private ActivityResultLauncher<IntentSenderRequest> authLauncher;
    private String pendingAuthId;
    private String pendingScanId;
    private String pendingScanCb = "__hkScanned";
    private ActivityResultLauncher<Intent> scanLauncher;
    private volatile String siteOrigin = "";
    private volatile boolean pageTrusted = false;
    private boolean mainError = false;
    private String bridgeJs = "";

    private ValueCallback<Uri[]> fileCallback;
    private Runnable permGranted, permDenied;
    private byte[] pendingBytes; private String pendingName, pendingMime;

    private ActivityResultLauncher<Intent> fileLauncher;
    private ActivityResultLauncher<String[]> permLauncher;

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        fileLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            if (fileCallback == null) return;
            Uri[] result = null;
            Intent data = r.getData();
            if (r.getResultCode() == Activity.RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    result = new Uri[n];
                    for (int i = 0; i < n; i++) result[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) {
                    result = new Uri[]{data.getData()};
                }
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        });
        notifLauncher = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });
        permLauncher = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), res -> {
            boolean ok = !res.isEmpty() && !res.containsValue(false);
            Runnable g = permGranted, d = permDenied;
            permGranted = null; permDenied = null;
            if (ok) { if (g != null) g.run(); }
            else {
                if (d != null) d.run();
                Toast.makeText(this, R.string.perm_needed, Toast.LENGTH_LONG).show();
            }
        });

        authLauncher = registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), r -> {
            String id = pendingAuthId;
            pendingAuthId = null;
            if (id == null) return;
            if (r.getResultCode() != Activity.RESULT_OK || r.getData() == null) { sendToken(id, null, "cancel"); return; }
            try {
                finishAuth(id, Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(r.getData()));
            } catch (ApiException e) {
                sendToken(id, null, "android:" + e.getStatusCode());
            }
        });
        scanLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), r -> {
            String id = pendingScanId;
            pendingScanId = null;
            if (id == null) return;
            Intent d = r.getData();
            String v = d == null ? null : d.getStringExtra(ScannerActivity.EXTRA_VALUE);
            if (r.getResultCode() == Activity.RESULT_OK && v != null) sendScan(id, v, null);
            else {
                String err = d == null ? null : d.getStringExtra(ScannerActivity.EXTRA_ERROR);
                sendScan(id, null, err == null ? "cancel" : err);
            }
        });
        credentials = CredentialManager.create(this);
        assetLoader = new WebViewAssetLoader.Builder()
                .setDomain(ASSET_HOST)
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        bridgeJs = readAsset("hk_bridge.js");
        buildUi();
        updater = new Updater(this);
        updater.onStart();
        UpdateWorker.schedule(this);
        NoticeWorker.schedule(this);
        askNotificationPermission();
        if (getIntent() != null && getIntent().getBooleanExtra(UpdateWorker.EXTRA_UPDATE, false)) updater.check(true);
        live = new java.lang.ref.WeakReference<>(this);
        takeWidgetIntent(getIntent());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { goBack(); }
        });

        siteOrigin = "https://" + ASSET_HOST;
        installStartScript();
        if (savedInstanceState == null) showSplash();
        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) web.loadUrl(START_URL);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra(UpdateWorker.EXTRA_UPDATE, false) && updater != null) updater.check(true);
        takeWidgetIntent(intent);
    }

    /** Android 13+: ask once so update notifications can be shown. */
    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (ContextCompat.checkSelfPermission(this, "android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED) return;
        android.content.SharedPreferences sp = getSharedPreferences("hk_update", MODE_PRIVATE);
        if (sp.getBoolean("asked_notif", false)) return;
        sp.edit().putBoolean("asked_notif", true).apply();
        try { notifLauncher.launch("android.permission.POST_NOTIFICATIONS"); } catch (Exception ignored) { }
    }

    // ------------------------------------------------------------------ splash screen
    /** Full-screen splash: 3D icon on the red–orange gradient, name and tagline. Gone when the page has loaded. */
    private void showSplash() {
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        box.setBackgroundResource(R.drawable.splash_bg);
        box.setClickable(true);

        android.widget.LinearLayout col = new android.widget.LinearLayout(this);
        col.setOrientation(android.widget.LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);

        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageResource(R.drawable.splash_icon);
        icon.setContentDescription("Hisab Khata");
        col.addView(icon, new android.widget.LinearLayout.LayoutParams(dp(220), dp(220)));

        android.widget.TextView name = new android.widget.TextView(this);
        android.text.SpannableString sp = new android.text.SpannableString("Hisab Khata");
        sp.setSpan(new android.text.style.ForegroundColorSpan(0xFFFFD278), 6, 11, 0);
        name.setText(sp);
        name.setTextColor(Color.WHITE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36);
        name.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        name.setGravity(Gravity.CENTER);
        name.setShadowLayer(dp(6), 0, dp(2), 0x55600010);
        android.widget.LinearLayout.LayoutParams np = new android.widget.LinearLayout.LayoutParams(-2, -2);
        np.topMargin = dp(6);
        col.addView(name, np);

        android.widget.TextView tag = new android.widget.TextView(this);
        tag.setText("Smart Accounting. Easy Business.");
        tag.setTextColor(0xFFFFECE4);
        tag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tag.setGravity(Gravity.CENTER);
        tag.setLetterSpacing(0.02f);
        android.widget.LinearLayout.LayoutParams tp = new android.widget.LinearLayout.LayoutParams(-2, -2);
        tp.topMargin = dp(8);
        col.addView(tag, tp);

        android.widget.LinearLayout dots = new android.widget.LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        for (int i = 0; i < 3; i++) {
            View d = new View(this);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            g.setColor(Color.WHITE);
            d.setBackground(g);
            android.widget.LinearLayout.LayoutParams dlp = new android.widget.LinearLayout.LayoutParams(dp(8), dp(8));
            dlp.setMargins(dp(5), 0, dp(5), 0);
            dots.addView(d, dlp);
            android.animation.ObjectAnimator a = android.animation.ObjectAnimator.ofFloat(d, "alpha", 1f, 0.25f);
            a.setDuration(520);
            a.setStartDelay(i * 170L);
            a.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            a.setRepeatCount(android.animation.ValueAnimator.INFINITE);
            a.start();
        }
        android.widget.LinearLayout.LayoutParams dp2 = new android.widget.LinearLayout.LayoutParams(-2, -2);
        dp2.topMargin = dp(34);
        col.addView(dots, dp2);

        box.addView(col, new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        android.widget.TextView by = new android.widget.TextView(this);
        by.setText("by PrantoHub");
        by.setTextColor(0xFFFFE1D7);
        by.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        android.widget.FrameLayout.LayoutParams bp = new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bp.bottomMargin = dp(48);
        box.addView(by, bp);

        // gentle entrance: the icon rises and settles, the words fade in
        icon.setScaleX(0.82f); icon.setScaleY(0.82f); icon.setAlpha(0f);
        icon.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(650)
                .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
        name.setAlpha(0f); name.setTranslationY(dp(12));
        name.animate().alpha(1f).translationY(0).setStartDelay(250).setDuration(450).start();
        tag.setAlpha(0f);
        tag.animate().alpha(1f).setStartDelay(450).setDuration(450).start();

        // 3D: after it settles, the icon turns slowly left and right in 3D and floats a little
        icon.setCameraDistance(dp(220) * 12f);
        android.animation.ObjectAnimator turn = android.animation.ObjectAnimator.ofFloat(icon, "rotationY", -14f, 14f);
        turn.setDuration(2200);
        turn.setStartDelay(650);
        turn.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        turn.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        turn.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        android.animation.ObjectAnimator tilt = android.animation.ObjectAnimator.ofFloat(icon, "rotationX", 4f, -4f);
        tilt.setDuration(3100);
        tilt.setStartDelay(650);
        tilt.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        tilt.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        tilt.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        android.animation.ObjectAnimator bob = android.animation.ObjectAnimator.ofFloat(icon, "translationY", 0f, -dp(8));
        bob.setDuration(1600);
        bob.setStartDelay(650);
        bob.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        bob.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        bob.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        float animScale = android.provider.Settings.Global.getFloat(getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        if (animScale > 0f) { turn.start(); tilt.start(); bob.start(); }

        ((ViewGroup) getWindow().getDecorView()).addView(box, new ViewGroup.LayoutParams(-1, -1));
        splash = box;
        splashAt = System.currentTimeMillis();
        root.postDelayed(this::hideSplash, 8000);   // never stay longer than this
    }

    private void hideSplash() {
        final View s = splash;
        if (s == null) return;
        long wait = 1400 - (System.currentTimeMillis() - splashAt);   // show it long enough to be seen
        if (wait > 0) { root.postDelayed(this::hideSplash, wait); return; }
        splash = null;
        s.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(380)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).withEndAction(() -> {
            ViewGroup p = (ViewGroup) s.getParent();
            if (p != null) p.removeView(s);
        }).start();
    }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }
    @Override protected void onPause() { super.onPause(); CookieManager.getInstance().flush(); web.onPause(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); updater.onResume(); }

    @Override
    protected void onDestroy() {
        if (live != null && live.get() == this) live = null;
        if (updater != null) updater.onDestroy();
        for (WebView w : popupWebs) w.destroy();
        if (web != null) web.destroy();
        super.onDestroy();
    }

    // ------------------------------------------------------------------ UI

    private int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

    private void buildUi() {
        int brand = ContextCompat.getColor(this, R.color.brand);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat ic = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        ic.setAppearanceLightStatusBars(false);
        ic.setAppearanceLightNavigationBars(false);

        root = new FrameLayout(this);
        root.setBackgroundColor(brand);
        setContentView(root);
        // keep content clear of the status bar, navigation bar and keyboard
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(b.left, b.top, b.right, b.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        web = new WebView(this);
        web.setBackgroundColor(Color.WHITE);
        setupWebView(web, false);
        swipe = new SwipeRefreshLayout(this);
        swipe.setColorSchemeColors(brand, 0xFFF5A623);
        swipe.addView(web, new ViewGroup.LayoutParams(-1, -1));
        // only when the page is at the very top and the finger is not inside a scrolled list or menu
        swipe.setOnChildScrollUpCallback((parent, child) -> web.getScrollY() > 0 || !pullOk);
        swipe.setOnRefreshListener(() -> {
            web.evaluateJavascript("window.hkPullRefresh?hkPullRefresh():location.reload()", null);
            web.removeCallbacks(pullStop);
            web.postDelayed(pullStop, 10000);
        });
        root.addView(swipe, new FrameLayout.LayoutParams(-1, -1));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setIndeterminate(false);
        progress.setVisibility(View.GONE);
        root.addView(progress, new FrameLayout.LayoutParams(-1, dp(4), Gravity.TOP));

        errorView = buildErrorView();
        errorView.setVisibility(View.GONE);
        root.addView(errorView, new FrameLayout.LayoutParams(-1, -1));
    }

    private View buildErrorView() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(Color.WHITE);
        box.setPadding(dp(28), dp(28), dp(28), dp(28));
        box.setClickable(true);

        TextView t = new TextView(this);
        t.setText(R.string.offline_title);
        t.setTextSize(20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ContextCompat.getColor(this, R.color.blue));
        t.setGravity(Gravity.CENTER);
        box.addView(t);

        TextView m = new TextView(this);
        m.setText(R.string.offline_msg);
        m.setTextSize(15);
        m.setTextColor(0xFF444444);
        m.setGravity(Gravity.CENTER);
        m.setPadding(0, dp(10), 0, dp(22));
        box.addView(m);

        Button retry = new Button(this);
        retry.setText(R.string.retry);
        retry.setOnClickListener(v -> { errorView.setVisibility(View.GONE); web.reload(); });
        box.addView(retry);

        return box;
    }

    private boolean startScriptInstalled = false;
    private androidx.webkit.ScriptHandler startScript;

    private void installStartScript() {
        // run the bridge before the page's own scripts, on the Hisab Khata site only
        // (on old WebViews it is run when each page finishes loading instead)
        if (bridgeJs.isEmpty() || siteOrigin.isEmpty()) return;
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return;
        try {
            if (startScript != null) startScript.remove();
            startScript = WebViewCompat.addDocumentStartJavaScript(web, bridgeJs, Collections.singleton(siteOrigin));
            startScriptInstalled = true;
        } catch (Exception e) {
            startScriptInstalled = false;
        }
    }

    private boolean isOurSite(Uri u) {
        if (u == null || u.getHost() == null) return false;
        String o = u.getScheme() + "://" + u.getHost() + (u.getPort() > 0 ? ":" + u.getPort() : "");
        return o.equalsIgnoreCase(siteOrigin);
    }

    // ------------------------------------------------------------------ WebView setup

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private void setupWebView(WebView w, boolean popup) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setGeolocationEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setUserAgentString(s.getUserAgentString() + " HisabKhataAndroid/" + BuildConfig.VERSION_NAME);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(w, true);

        if (!popup) w.addJavascriptInterface(new Bridge(), "HKAndroid");
        w.setWebViewClient(new Client(popup));
        w.setWebChromeClient(new Chrome());
        w.setDownloadListener((url, ua, cd, mime, len) -> downloadFromServer(url, ua, cd, mime));
    }

    private class Client extends WebViewClient {
        final boolean popup;
        Client(boolean popup) { this.popup = popup; }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
            Uri u = req.getUrl();
            // a folder address inside the app (e.g. ".../assets/") means its index.html, like on a web server
            if (ASSET_HOST.equals(u.getHost()) && u.getPath() != null && u.getPath().endsWith("/")) {
                u = u.buildUpon().path(u.getPath() + "index.html").build();
            }
            return assetLoader.shouldInterceptRequest(u);
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
            Uri u = req.getUrl();
            String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
            if ((scheme.equals("http") || scheme.equals("https")) && isOurSite(u)) return false;
            if (scheme.equals("about") || scheme.equals("blob") || scheme.equals("data") || scheme.equals("javascript")) return false;
            // other websites, maps, phone, e-mail, WhatsApp... open in their own apps
            openExternal(u);
            if (popup && !view.canGoBack()) closePopup(view);
            return true;
        }

        @Override
        public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
            if (view == web) {
                mainError = false;
                pageTrusted = url != null && isOurSite(Uri.parse(url));
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            if (view == web) {
                hideSplash();
                progress.setVisibility(View.GONE);
                if (!mainError) errorView.setVisibility(View.GONE);
                if (!startScriptInstalled && pageTrusted) view.evaluateJavascript(bridgeJs, null);
                CookieManager.getInstance().flush();
            }
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
            if (view == web && req.isForMainFrame()) {
                mainError = true;
                errorView.setVisibility(View.VISIBLE);
            }
        }
    }

    private class Chrome extends WebChromeClient {
        @Override
        public void onProgressChanged(WebView view, int p) {
            if (view != web) return;
            progress.setProgress(p);
            progress.setVisibility(p < 100 ? View.VISIBLE : View.GONE);
        }

        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
            WebView child = openPopup();
            WebView.WebViewTransport t = (WebView.WebViewTransport) resultMsg.obj;
            t.setWebView(child);
            resultMsg.sendToTarget();
            return true;
        }

        @Override
        public void onCloseWindow(WebView window) { closePopup(window); }

        @Override
        public void onReceivedTitle(WebView view, String title) {
            View box = popupBoxOf(view);
            if (box != null) {
                TextView tv = box.findViewWithTag("title");
                if (tv != null) tv.setText(title == null || title.startsWith("about:") ? "" : title);
            }
        }

        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb, FileChooserParams params) {
            if (fileCallback != null) fileCallback.onReceiveValue(null);
            fileCallback = cb;
            try {
                Intent i = params.createIntent();
                i.addCategory(Intent.CATEGORY_OPENABLE);
                if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                // ".csv" style accept lists are not MIME types; let the user pick any file then
                String[] acc = params.getAcceptTypes();
                boolean mimeOk = acc != null && acc.length > 0 && !acc[0].isEmpty();
                if (mimeOk) for (String a : acc) if (a.startsWith(".")) { mimeOk = false; break; }
                if (!mimeOk) { i.setType("*/*"); }
                fileLauncher.launch(i);
            } catch (ActivityNotFoundException e) {
                fileCallback = null;
                Toast.makeText(MainActivity.this, R.string.no_app, Toast.LENGTH_SHORT).show();
                return false;
            }
            return true;
        }

        @Override
        public void onPermissionRequest(PermissionRequest req) {
            boolean wantsCam = false;
            for (String r : req.getResources()) if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) wantsCam = true;
            if (!wantsCam || !isOurSite(req.getOrigin())) { req.deny(); return; }
            withPermissions(new String[]{Manifest.permission.CAMERA},
                    () -> req.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE}),
                    req::deny);
        }

        @Override
        public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
            if (!isOurSite(Uri.parse(origin))) { cb.invoke(origin, false, false); return; }
            withPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    () -> cb.invoke(origin, true, false),
                    () -> cb.invoke(origin, false, false));
        }
    }

    private void withPermissions(String[] perms, Runnable granted, Runnable denied) {
        boolean all = true;
        for (String p : perms) if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) all = false;
        if (all) { granted.run(); return; }
        if (permDenied != null) permDenied.run();   // only one request at a time
        permGranted = granted; permDenied = denied;
        permLauncher.launch(perms);
    }

    // ------------------------------------------------------------------ pop-up windows (reports, invoices, vouchers)

    private WebView openPopup() {
        int brand = ContextCompat.getColor(this, R.color.brand);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.WHITE);
        box.setClickable(true);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(brand);
        bar.setPadding(dp(4), 0, dp(4), 0);

        WebView child = new WebView(this);
        child.setBackgroundColor(Color.WHITE);
        setupWebView(child, true);

        Button close = barButton("✕  Close");
        close.setOnClickListener(v -> closePopup(child));
        bar.addView(close);

        TextView title = new TextView(this);
        title.setTag("title");
        title.setTextColor(Color.WHITE);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        Button print = barButton("Print / PDF");
        print.setOnClickListener(v -> printView(child));
        bar.addView(print);

        box.addView(bar, new LinearLayout.LayoutParams(-1, dp(48)));
        box.addView(child, new LinearLayout.LayoutParams(-1, 0, 1f));

        root.addView(box, root.indexOfChild(progress), new FrameLayout.LayoutParams(-1, -1));
        popups.add(box);
        popupWebs.add(child);
        return child;
    }

    private Button barButton(String text) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        return b;
    }

    private View popupBoxOf(WebView w) {
        int i = popupWebs.indexOf(w);
        return i < 0 ? null : popups.get(i);
    }

    private void closePopup(WebView w) {
        int i = popupWebs.indexOf(w);
        if (i < 0) return;
        root.removeView(popups.remove(i));
        popupWebs.remove(i);
        w.destroy();
    }

    private void closeAllPopups() {
        while (!popupWebs.isEmpty()) closePopup(popupWebs.get(popupWebs.size() - 1));
    }

    private WebView topWebView() {
        return popupWebs.isEmpty() ? web : popupWebs.get(popupWebs.size() - 1);
    }

    private void goBack() {
        if (!popupWebs.isEmpty()) {
            WebView top = topWebView();
            if (top.canGoBack()) top.goBack(); else closePopup(top);
        } else if (errorView.getVisibility() == View.VISIBLE || !web.canGoBack()) {
            finish();
        } else {
            web.goBack();
        }
    }

    // ------------------------------------------------------------------ printing

    private void printView(WebView w) {
        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (pm == null) return;
        String name = w.getTitle();
        if (name == null || name.isEmpty() || name.startsWith("about:")) name = getString(R.string.app_name);
        name = name.replaceAll("[^\\p{L}\\p{N} _.-]+", " ").trim();
        PrintAttributes attrs = new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .build();
        pm.print(name, w.createPrintDocumentAdapter(name), attrs);
    }

    /** Called from the page through window.HKAndroid. Only the Hisab Khata site may use it. */
    private class Bridge {
        @JavascriptInterface
        public void print() {
            if (!pageTrusted) return;
            runOnUiThread(() -> printView(topWebView()));
        }

        @JavascriptInterface
        public void saveDataUrl(String dataUrl, String name) {
            if (!pageTrusted || dataUrl == null) return;
            try {
                int comma = dataUrl.indexOf(',');
                String head = dataUrl.substring(5, comma);           // after "data:"
                String body = dataUrl.substring(comma + 1);
                boolean b64 = head.endsWith(";base64");
                String mime = head.split(";")[0];
                byte[] bytes = b64 ? Base64.decode(body, Base64.DEFAULT)
                        : URLDecoder.decode(body, "UTF-8").getBytes(StandardCharsets.UTF_8);
                runOnUiThread(() -> saveBytes(bytes, name, mime));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, R.string.save_failed, Toast.LENGTH_LONG).show());
            }
        }

        /** Gets a Google Drive access token for the page; the answer goes to window.__hkGTok(id, token, error, seconds). */
        @JavascriptInterface
        public void googleToken(String id, boolean interactive, boolean pick) {
            if (!pageTrusted || id == null) return;
            runOnUiThread(() -> {
                if (pick) pickAccount(id);
                else authorize(id, interactive);
            });
        }

        /** Scans a computer's QR login code; the result goes to window.__hkQrScanned(id, value, error). */
        @JavascriptInterface
        public void scanQr(String id) {
            if (!pageTrusted || id == null) return;
            runOnUiThread(() -> startScanner(id, "qr", "__hkQrScanned"));
        }

        /** Opens the camera barcode scanner; the result goes to window.__hkScanned(id, value, error). */
        @JavascriptInterface
        public void scanBarcode(String id) {
            if (!pageTrusted || id == null) return;
            runOnUiThread(() -> startScanner(id, null, "__hkScanned"));
        }

        @JavascriptInterface
        public String appVersion() { return BuildConfig.VERSION_NAME; }

        @JavascriptInterface
        public void checkUpdate() {
            if (!pageTrusted) return;
            runOnUiThread(() -> updater.check(true));
        }

        /** Forgets a token Google no longer accepts, so the next request gets a fresh one. Runs on the bridge thread. */
        @JavascriptInterface
        public void googleClearToken(String token) {
            if (!pageTrusted || token == null || token.isEmpty()) return;
            try { GoogleAuthUtil.clearToken(MainActivity.this, token); } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void googleSignOut() {
            if (!pageTrusted) return;
            runOnUiThread(() -> credentials.clearCredentialStateAsync(new ClearCredentialStateRequest(), null,
                    ContextCompat.getMainExecutor(MainActivity.this),
                    new CredentialManagerCallback<Void, ClearCredentialException>() {
                        @Override public void onResult(Void unused) { }
                        @Override public void onError(@NonNull ClearCredentialException e) { }
                    }));
        }

        /** Sends a PDF (base64) to WhatsApp, opening the chat of the given number (digits with country code). */
        @JavascriptInterface
        public void shareWhatsApp(String b64, String name, String phone, String text) {
            if (!pageTrusted || b64 == null) return;
            try {
                java.io.File dir = new java.io.File(getCacheDir(), "share");
                if (!dir.exists()) dir.mkdirs();
                java.io.File[] old = dir.listFiles();
                if (old != null) for (java.io.File o : old) {
                    if (System.currentTimeMillis() - o.lastModified() > 24L * 3600 * 1000) o.delete();
                }
                String safe = (name == null || name.isEmpty() ? "Invoice.pdf" : name).replaceAll("[^A-Za-z0-9._ -]", "_");
                java.io.File f = new java.io.File(dir, safe);
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
                    out.write(Base64.decode(b64, Base64.DEFAULT));
                }
                final Uri uri = androidx.core.content.FileProvider.getUriForFile(MainActivity.this,
                        getPackageName() + ".files", f);
                final String num = phone == null ? "" : phone.replaceAll("\\D", "");
                runOnUiThread(() -> sendToWhatsApp(uri, num, text));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Could not prepare the PDF: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }

        /** The page says whether a pull down may refresh (false inside scrolled lists, menus and dialogs). */
        @JavascriptInterface
        public void setPull(boolean ok) { pullOk = ok; }

        /** The page finished a pull-to-refresh sync. */
        @JavascriptInterface
        public void pullDone() { runOnUiThread(() -> { web.removeCallbacks(pullStop); pullStop.run(); }); }

        @JavascriptInterface
        public boolean reduceMotion() {
            // Android "Remove animations" (animator duration scale 0) -> the page turns its motion off
            try {
                return android.provider.Settings.Global.getFloat(getContentResolver(), android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
            } catch (Exception e) { return false; }
        }

        /** Firebase sign-in of this user, so the background check can also show messages sent to them. Empty = signed out. */
        @JavascriptInterface
        public void setFirebase(String refreshToken, String uid, String apiKey) {
            getSharedPreferences("hk_notice", MODE_PRIVATE).edit()
                    .putString("rt", refreshToken == null ? "" : refreshToken)
                    .putString("uid", uid == null ? "" : uid)
                    .putString("key", apiKey == null ? "" : apiKey)
                    .apply();
        }

        /** Figures for the home screen widgets, worked out by the page. */
        @JavascriptInterface
        public void widgetData(String json) {
            if (!pageTrusted || json == null || json.length() > 300_000) return;
            com.hisabkhata.app.widgets.WidgetBase.store(MainActivity.this, json);
        }

        /** Logout: the widgets forget the figures and hide amounts again. */
        @JavascriptInterface
        public void widgetClear() {
            if (!pageTrusted) return;
            com.hisabkhata.app.widgets.WidgetBase.clearAll(MainActivity.this);
        }

        /** Settings → Home Screen Widgets */
        @JavascriptInterface
        public void openWidgets() {
            if (!pageTrusted) return;
            runOnUiThread(() -> startActivity(new Intent(MainActivity.this, com.hisabkhata.app.widgets.WidgetListActivity.class)));
        }

        /** The page asks where a tapped widget wanted to go (empty when nothing is waiting). */
        @JavascriptInterface
        public String takeOpen() {
            if (!pageTrusted) return "";
            String s = pendingOpen;
            pendingOpen = null;
            return s == null ? "" : s;
        }

        @JavascriptInterface
        public void toast(String msg) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show());
        }
    }

    // ------------------------------------------------------------------ Google sign-in and Drive access

    /** Lets the user choose a Google account (Credential Manager), then asks for Drive access for it. */
    private void pickAccount(String id) {
        String clientId = BuildConfig.GOOGLE_WEB_CLIENT_ID;
        if (clientId.isEmpty()) { sendToken(id, null, "noclient"); return; }
        GetSignInWithGoogleOption option = new GetSignInWithGoogleOption.Builder(clientId).build();
        GetCredentialRequest request = new GetCredentialRequest.Builder().addCredentialOption(option).build();
        Runnable ask = () -> credentials.getCredentialAsync(this, request, null, ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse res) {
                        Credential c = res.getCredential();
                        if (c instanceof CustomCredential && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
                            // the chosen account is now the app's default account for authorize()
                            authorize(id, true);
                        } else {
                            sendToken(id, null, "android:unexpected credential");
                        }
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) sendToken(id, null, "cancel");
                        else if (e instanceof NoCredentialException) sendToken(id, null, "android:no Google account on this phone. Add one in Settings > Accounts.");
                        else sendToken(id, null, "android:" + (e.getMessage() == null ? e.getType() : e.getMessage()));
                    }
                });
        // forget the previous choice so the account list is shown
        credentials.clearCredentialStateAsync(new ClearCredentialStateRequest(), null, ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override public void onResult(Void unused) { ask.run(); }
                    @Override public void onError(@NonNull ClearCredentialException e) { ask.run(); }
                });
    }

    /** Drive access token for the app's default Google account. interactive=false never shows a screen. */
    private void authorize(String id, boolean interactive) {
        AuthorizationRequest request = AuthorizationRequest.builder()
                .setRequestedScopes(Arrays.asList(new Scope(DRIVE_FILE), new Scope(USER_EMAIL)))
                .build();
        Identity.getAuthorizationClient(this).authorize(request)
                .addOnSuccessListener(result -> {
                    if (result.hasResolution()) {
                        if (!interactive || result.getPendingIntent() == null) { sendToken(id, null, "gauth"); return; }
                        if (pendingAuthId != null) sendToken(pendingAuthId, null, "cancel");
                        pendingAuthId = id;
                        authLauncher.launch(new IntentSenderRequest.Builder(result.getPendingIntent().getIntentSender()).build());
                    } else {
                        finishAuth(id, result);
                    }
                })
                .addOnFailureListener(e -> sendToken(id, null,
                        e instanceof ApiException && ((ApiException) e).getStatusCode() == 7 ? "net" : "android:" + e.getMessage()));
    }

    private void finishAuth(String id, AuthorizationResult result) {
        List<String> granted = result.getGrantedScopes();
        if (granted == null || !granted.contains(DRIVE_FILE)) { sendToken(id, null, "scope"); return; }
        String token = result.getAccessToken();
        if (token == null || token.isEmpty()) { sendToken(id, null, "gauth"); return; }
        sendToken(id, token, null);
    }

    private void sendToken(String id, String token, String error) {
        String js = "window.__hkGTok&&window.__hkGTok(" + JSONObject.quote(id) + "," + (token == null ? "null" : JSONObject.quote(token))
                + "," + (error == null ? "null" : JSONObject.quote(error)) + ",3000)";
        web.evaluateJavascript(js, null);
    }

    // ------------------------------------------------------------------ barcode scanning

    /** Opens the app's own scanner (aiming line, picks one barcode out of several on a box label). */
    private void startScanner(String id, String mode, String callback) {
        if (pendingScanId != null) sendScan(pendingScanId, null, "cancel");
        pendingScanId = id;
        pendingScanCb = callback;
        try {
            Intent i = new Intent(this, ScannerActivity.class);
            if (mode != null) i.putExtra(ScannerActivity.EXTRA_MODE, mode);
            scanLauncher.launch(i);
        } catch (Exception e) {
            pendingScanId = null;
            sendScan(id, null, "Scanner could not start.");
        }
    }

    private void sendScan(String id, String value, String error) {
        String cb = pendingScanCb == null ? "__hkScanned" : pendingScanCb;
        web.evaluateJavascript("window." + cb + "&&window." + cb + "(" + JSONObject.quote(id) + ","
                + (value == null ? "null" : JSONObject.quote(value)) + ","
                + (error == null ? "null" : JSONObject.quote(error)) + ")", null);
    }

    // ------------------------------------------------------------------ downloads

    private void saveBytes(byte[] bytes, String name, String mime) {
        name = cleanName(name);
        if (mime == null || mime.isEmpty() || mime.equals("application/octet-stream")) {
            String ext = MimeTypeMap.getFileExtensionFromUrl(name.replace(' ', '_'));
            String guess = ext == null ? null : MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase(Locale.ROOT));
            if (guess != null) mime = guess;
            else if (mime == null || mime.isEmpty()) mime = "application/octet-stream";
        }
        final String fName = name, fMime = mime;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            pendingBytes = bytes; pendingName = fName; pendingMime = fMime;
            withPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, () -> {
                byte[] b = pendingBytes; pendingBytes = null;
                if (b != null) saveBytes(b, pendingName, pendingMime);
            }, () -> pendingBytes = null);
            return;
        }
        try {
            Uri uri;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, fName);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, fMime);
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) throw new IllegalStateException("no uri");
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new IllegalStateException("no stream");
                    os.write(bytes);
                }
            } else {
                File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
                File f = uniqueFile(dir, fName);
                try (FileOutputStream os = new FileOutputStream(f)) { os.write(bytes); }
                uri = FileProvider.getUriForFile(this, getPackageName() + ".files", f);
            }
            showSaved(uri, fName, fMime);
        } catch (Exception e) {
            Toast.makeText(this, R.string.save_failed, Toast.LENGTH_LONG).show();
        }
    }

    private static File uniqueFile(File dir, String name) {
        File f = new File(dir, name);
        if (!f.exists()) return f;
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name, ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; ; i++) { f = new File(dir, base + " (" + i + ")" + ext); if (!f.exists()) return f; }
    }

    private static String cleanName(String n) {
        n = n == null ? "" : n.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", "_").trim();
        return n.isEmpty() ? "download" : n;
    }

    private void showSaved(Uri uri, String name, String mime) {
        new AlertDialog.Builder(this)
                .setMessage(getString(R.string.saved_to, name))
                .setPositiveButton(R.string.open, (d, w) -> {
                    Intent v = new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try { startActivity(v); } catch (ActivityNotFoundException e) {
                        Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Share", (d, w) -> {
                    Intent s = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(s, name));
                })
                .setNegativeButton("OK", null)
                .show();
    }

    /** A real file link on the server (not made inside the page): let Android's download manager fetch it. */
    private void downloadFromServer(String url, String ua, String contentDisposition, String mime) {
        if (url.startsWith("blob:") || url.startsWith("data:")) return; // handled by the page bridge
        try {
            String name = cleanName(URLUtil.guessFileName(url, contentDisposition, mime));
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null) r.addRequestHeader("Cookie", cookies);
            r.addRequestHeader("User-Agent", ua);
            r.setMimeType(mime);
            r.setTitle(name);
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            dm.enqueue(r);
            Toast.makeText(this, getString(R.string.saved_to, name), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            openExternal(Uri.parse(url));
        }
    }

    // ------------------------------------------------------------------ helpers

    private void sendToWhatsApp(Uri uri, String num, String text) {
        for (String pkg : new String[]{"com.whatsapp", "com.whatsapp.w4b"}) {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("application/pdf");
            i.setPackage(pkg);
            i.putExtra(Intent.EXTRA_STREAM, uri);
            if (text != null && !text.isEmpty()) i.putExtra(Intent.EXTRA_TEXT, text);
            if (!num.isEmpty()) i.putExtra("jid", num + "@s.whatsapp.net");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try { startActivity(i); return; } catch (ActivityNotFoundException ignored) { }
        }
        // WhatsApp is not installed: let the user pick another app
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("application/pdf");
        i.putExtra(Intent.EXTRA_STREAM, uri);
        if (text != null && !text.isEmpty()) i.putExtra(Intent.EXTRA_TEXT, text);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        Toast.makeText(this, "WhatsApp is not installed on this phone.", Toast.LENGTH_LONG).show();
        try { startActivity(Intent.createChooser(i, "Send invoice")); } catch (Exception ignored) { }
    }

    private void openExternal(Uri u) {
        try {
            Intent i;
            if ("intent".equalsIgnoreCase(u.getScheme())) {
                i = Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME);
                i.addCategory(Intent.CATEGORY_BROWSABLE);
                i.setComponent(null);
                i.setSelector(null);
            } else {
                i = new Intent(Intent.ACTION_VIEW, u);
            }
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show();
        }
    }

    private String readAsset(String name) {
        try (InputStream in = getAssets().open(name); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }
}
