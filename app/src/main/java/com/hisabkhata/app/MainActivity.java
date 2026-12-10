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
import android.content.SharedPreferences;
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
import android.text.InputType;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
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
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Hisab Khata for Android: opens the Hisab Khata website (index.html + api.php on your server)
 * in a full-screen WebView, and adds what a plain WebView is missing: report/invoice pop-ups,
 * printing and Save as PDF, file downloads, file uploads, camera and location for attendance.
 */
public class MainActivity extends AppCompatActivity {

    static final String ACTION_CHANGE_SITE = "com.hisabkhata.app.CHANGE_SITE";
    private static final String PREFS = "hk";
    private static final String KEY_SITE = "site_url";

    private FrameLayout root;
    private WebView web;
    private ProgressBar progress;
    private View errorView;
    private final List<View> popups = new ArrayList<>();      // pop-up containers, top one last
    private final List<WebView> popupWebs = new ArrayList<>();

    private String siteUrl;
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

        bridgeJs = readAsset("hk_bridge.js");
        buildUi();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { goBack(); }
        });

        siteUrl = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_SITE, "");
        if (siteUrl.isEmpty() && !BuildConfig.DEFAULT_SITE_URL.isEmpty()) siteUrl = normalize(BuildConfig.DEFAULT_SITE_URL);

        if (savedInstanceState != null && web.restoreState(savedInstanceState) != null && !siteUrl.isEmpty()) {
            setOrigin(siteUrl);
            installStartScript();
        } else if (siteUrl.isEmpty() || ACTION_CHANGE_SITE.equals(getIntent().getAction())) {
            askSite(siteUrl.isEmpty());
        } else {
            openSite(siteUrl);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (ACTION_CHANGE_SITE.equals(intent.getAction())) askSite(false);
    }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }
    @Override protected void onPause() { super.onPause(); CookieManager.getInstance().flush(); web.onPause(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); }

    @Override
    protected void onDestroy() {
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
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));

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

        Button change = new Button(this);
        change.setText(R.string.change_site);
        change.setOnClickListener(v -> askSite(false));
        box.addView(change);
        return box;
    }

    // ------------------------------------------------------------------ site address

    static String normalize(String s) {
        s = s == null ? "" : s.trim();
        if (s.isEmpty()) return "";
        if (!s.matches("(?i)^https?://.*")) s = "https://" + s;
        Uri u = Uri.parse(s);
        if (u.getHost() == null || u.getHost().isEmpty()) return "";
        String path = u.getPath() == null ? "" : u.getPath();
        if (path.isEmpty()) path = "/";
        String last = u.getLastPathSegment();
        // api.php is found next to index.html, so a folder address needs its trailing slash
        if (!path.endsWith("/") && (last == null || !last.contains("."))) path = path + "/";
        return u.buildUpon().path(path).fragment(null).build().toString();
    }

    private void askSite(boolean firstRun) {
        EditText in = new EditText(this);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        in.setHint(R.string.setup_hint);
        in.setSingleLine(true);
        in.setText(siteUrl);
        FrameLayout pad = new FrameLayout(this);
        pad.setPadding(dp(20), dp(8), dp(20), 0);
        pad.addView(in);

        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle(R.string.setup_title)
                .setMessage(R.string.setup_msg)
                .setView(pad)
                .setCancelable(!firstRun)
                .setPositiveButton(R.string.ok, null)
                .setNegativeButton(R.string.cancel, (x, y) -> { if (siteUrl.isEmpty()) finish(); })
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String u = normalize(in.getText().toString());
            if (u.isEmpty()) { in.setError("Enter a web address"); return; }
            siteUrl = u;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_SITE, u).apply();
            d.dismiss();
            closeAllPopups();
            openSite(u);
        }));
        d.show();
    }

    private void setOrigin(String url) {
        Uri u = Uri.parse(url);
        siteOrigin = u.getScheme() + "://" + u.getHost() + (u.getPort() > 0 ? ":" + u.getPort() : "");
    }

    private void openSite(String url) {
        setOrigin(url);
        installStartScript();
        errorView.setVisibility(View.GONE);
        web.clearHistory();
        web.loadUrl(url);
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

        @JavascriptInterface
        public void toast(String msg) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show());
        }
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
