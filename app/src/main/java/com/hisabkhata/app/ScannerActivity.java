package com.hisabkhata.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.media.AudioManager;
import android.media.Image;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.util.Size;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.FocusMeteringAction;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.MeteringPoint;
import androidx.camera.core.Preview;
import androidx.camera.core.ZoomState;
import androidx.camera.core.resolutionselector.AspectRatioStrategy;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Barcode scanner for serial / IMEI labels. Phone boxes carry several barcodes next to each other
 * (EAN, IMEI1, IMEI2, QR), so only the code lying on the red aiming line is taken. A code is
 * accepted after it is read the same twice in a row. Pinch to zoom, tap to focus, flash button.
 * Returns RESULT_OK with extra "value", or RESULT_CANCELED with an optional extra "error".
 */
public class ScannerActivity extends AppCompatActivity {

    static final String EXTRA_VALUE = "value";
    static final String EXTRA_ERROR = "error";
    /** "qr": a computer's login QR code (square frame, QR only) instead of a serial barcode. */
    static final String EXTRA_MODE = "mode";

    private boolean qrMode;

    private PreviewView previewView;
    private AimOverlay overlay;
    private TextView hint;
    private Button torch;
    private Camera camera;
    private BarcodeScanner scanner;
    private ExecutorService analysisThread;
    private ActivityResultLauncher<String> permission;
    private volatile boolean done;
    private String lastValue;
    private int sameCount;
    private boolean torchOn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        qrMode = "qr".equals(getIntent().getStringExtra(EXTRA_MODE));
        buildUi();
        scanner = BarcodeScanning.getClient(new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(qrMode ? Barcode.FORMAT_QR_CODE : Barcode.FORMAT_ALL_FORMATS).build());
        analysisThread = Executors.newSingleThreadExecutor();
        permission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), ok -> {
            if (ok) startCamera();
            else fail("Camera permission is needed to scan barcodes. Allow it in Settings.");
        });
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera();
        else permission.launch(Manifest.permission.CAMERA);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (analysisThread != null) analysisThread.shutdown();
        if (scanner != null) scanner.close();
    }

    private int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        previewView = new PreviewView(this);
        previewView.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        root.addView(previewView, new FrameLayout.LayoutParams(-1, -1));

        overlay = new AimOverlay(this, qrMode);
        root.addView(overlay, new FrameLayout.LayoutParams(-1, -1));

        hint = new TextView(this);
        hint.setText(qrMode
                ? "কম্পিউটারের স্ক্রিনের QR কোডটা ফ্রেমের ভেতরে রাখুন\nPoint at the QR code on the computer screen"
                : "যে বারকোডটা চান সেটা লাল লাইনের উপর রাখুন\nPut the barcode you want on the red line");
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(15);
        hint.setGravity(Gravity.CENTER);
        hint.setShadowLayer(4, 0, 1, Color.BLACK);
        hint.setPadding(dp(16), dp(10), dp(16), dp(10));
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        root.addView(hint, hp);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dp(12), dp(12), dp(12), dp(20));
        Button close = barButton("✕  Close");
        close.setOnClickListener(v -> { setResult(RESULT_CANCELED, new Intent().putExtra(EXTRA_ERROR, "cancel")); finish(); });
        torch = barButton("Flash");
        torch.setVisibility(View.GONE);
        torch.setOnClickListener(v -> {
            if (camera == null) return;
            torchOn = !torchOn;
            camera.getCameraControl().enableTorch(torchOn);
            torch.setText(torchOn ? "Flash off" : "Flash");
        });
        bar.addView(close, new LinearLayout.LayoutParams(0, dp(48), 1f));
        View gap = new View(this);
        bar.addView(gap, new LinearLayout.LayoutParams(dp(12), 1));
        bar.addView(torch, new LinearLayout.LayoutParams(0, dp(48), 1f));
        root.addView(bar, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

        TextView tip = new TextView(this);
        tip.setText("Pinch to zoom · tap to focus");
        tip.setTextColor(0xCCFFFFFF);
        tip.setTextSize(13);
        tip.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        tp.bottomMargin = dp(84);
        root.addView(tip, tp);

        setContentView(root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets b = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            hint.setPadding(dp(16), b.top + dp(10), dp(16), dp(10));
            bar.setPadding(dp(12) + b.left, dp(12), dp(12) + b.right, dp(20) + b.bottom);
            tp.bottomMargin = dp(84) + b.bottom;
            tip.setLayoutParams(tp);
            return insets;
        });
    }

    private Button barButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(16);
        b.setBackgroundColor(0xCC222222);
        return b;
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                bind(future.get());
            } catch (Exception e) {
                fail("The camera could not be opened.");
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @SuppressLint("ClickableViewAccessibility")
    private void bind(ProcessCameraProvider provider) {
        // same 16:9 shape for the preview and the analysed frames, so the aiming frame maps 1:1
        ResolutionSelector previewSel = new ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY).build();
        ResolutionSelector analysisSel = new ResolutionSelector.Builder()
                .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                .setResolutionStrategy(new ResolutionStrategy(new Size(1920, 1080),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
                .build();
        Preview preview = new Preview.Builder().setResolutionSelector(previewSel).build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());
        ImageAnalysis analysis = new ImageAnalysis.Builder()
                .setResolutionSelector(analysisSel)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build();
        analysis.setAnalyzer(analysisThread, this::analyze);

        provider.unbindAll();
        camera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis);
        if (camera.getCameraInfo().hasFlashUnit()) torch.setVisibility(View.VISIBLE);

        // small labels: start a little zoomed in so the phone can be held farther away and stay in focus
        ZoomState z = camera.getCameraInfo().getZoomState().getValue();
        if (z != null && !qrMode) camera.getCameraControl().setZoomRatio(Math.min(1.6f, z.getMaxZoomRatio()));

        ScaleGestureDetector pinch = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                ZoomState s = camera.getCameraInfo().getZoomState().getValue();
                if (s == null) return false;
                float r = Math.max(s.getMinZoomRatio(), Math.min(s.getMaxZoomRatio(), s.getZoomRatio() * d.getScaleFactor()));
                camera.getCameraControl().setZoomRatio(r);
                return true;
            }
        });
        previewView.setOnTouchListener((v, e) -> {
            pinch.onTouchEvent(e);
            if (e.getAction() == MotionEvent.ACTION_UP && !pinch.isInProgress() && e.getPointerCount() == 1) {
                MeteringPoint p = previewView.getMeteringPointFactory().createPoint(e.getX(), e.getY());
                camera.getCameraControl().startFocusAndMetering(new FocusMeteringAction.Builder(p).build());
            }
            return true;
        });
        // the overlay sits on top; let touches through to the preview
        overlay.setOnTouchListener((v, e) -> previewView.dispatchTouchEvent(e));
    }

    private void analyze(ImageProxy proxy) {
        @SuppressLint("UnsafeOptInUsageError") Image media = proxy.getImage();
        if (media == null || done) { proxy.close(); return; }
        int rot = proxy.getImageInfo().getRotationDegrees();
        int w = rot % 180 == 0 ? proxy.getWidth() : proxy.getHeight();
        int h = rot % 180 == 0 ? proxy.getHeight() : proxy.getWidth();
        InputImage input = InputImage.fromMediaImage(media, rot);
        scanner.process(input)
                .addOnSuccessListener(ContextCompat.getMainExecutor(this), list -> choose(list, w, h))
                .addOnCompleteListener(t -> proxy.close());
    }

    /** Takes the barcode on the red line (nearest to it when several are in view). */
    private void choose(List<Barcode> list, int imgW, int imgH) {
        if (done || list == null || list.isEmpty()) return;
        float vw = previewView.getWidth(), vh = previewView.getHeight();
        if (vw <= 0 || vh <= 0) return;
        RectF f = overlay.frame();
        // view -> image coordinates (PreviewView FILL_CENTER: scaled to cover, centred)
        float scale = Math.max(vw / imgW, vh / imgH);
        float ox = (imgW * scale - vw) / 2f, oy = (imgH * scale - vh) / 2f;
        RectF fi = new RectF((f.left + ox) / scale, (f.top + oy) / scale, (f.right + ox) / scale, (f.bottom + oy) / scale);
        float lineY = fi.centerY(), midX = fi.centerX(), tol = fi.height() * 0.35f;

        Barcode best = null;
        float bestD = Float.MAX_VALUE;
        for (Barcode b : list) {
            Rect r = b.getBoundingBox();
            String v = b.getRawValue();
            if (r == null || v == null || v.trim().isEmpty()) continue;
            if (!RectF.intersects(fi, new RectF(r))) continue;
            if (qrMode) {
                if (!v.startsWith("HKLOGIN1.")) continue;                       // only Hisab Khata login codes
            } else if (lineY < r.top - tol || lineY > r.bottom + tol) continue; // must lie on the red line
            float d = Math.abs(r.exactCenterY() - lineY) + 0.25f * Math.abs(r.exactCenterX() - midX);
            if (d < bestD) { bestD = d; best = b; }
        }
        if (best == null) return;
        String value = best.getRawValue().trim();
        if (value.equals(lastValue)) sameCount++;
        else { lastValue = value; sameCount = 1; }
        overlay.setFound(true);
        if (sameCount >= (qrMode ? 1 : 2)) finishWith(value);
    }

    private void finishWith(String value) {
        if (done) return;
        done = true;
        previewView.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
        try {
            ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70);
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 120);
            previewView.postDelayed(tg::release, 300);
        } catch (Exception ignored) { }
        if (torchOn && camera != null) camera.getCameraControl().enableTorch(false);
        setResult(RESULT_OK, new Intent().putExtra(EXTRA_VALUE, value));
        previewView.postDelayed(this::finish, 150);
    }

    private void fail(String msg) {
        setResult(RESULT_CANCELED, new Intent().putExtra(EXTRA_ERROR, msg));
        finish();
    }

    /** Dims everything but a wide, short window and draws the red aiming line. */
    static final class AimOverlay extends View {
        private final Paint dim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint corner = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF frame = new RectF();
        private boolean found;
        private final boolean square;

        AimOverlay(Context c, boolean square) {
            super(c);
            this.square = square;
            dim.setColor(0x99000000);
            corner.setColor(Color.WHITE);
            corner.setStyle(Paint.Style.STROKE);
            corner.setStrokeWidth(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 3, c.getResources().getDisplayMetrics()));
            line.setColor(0xFFFF1744);
            line.setStrokeWidth(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 2, c.getResources().getDisplayMetrics()));
        }

        RectF frame() { return new RectF(frame); }

        void setFound(boolean f) {
            if (found == f) return;
            found = f;
            line.setColor(f ? 0xFF00E676 : 0xFFFF1744);
            invalidate();
            if (f) postDelayed(() -> setFound(false), 400);
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            float fw = Math.min(w * 0.88f, h * 0.9f);
            float fh = Math.max(w * 0.2f, fw * 0.22f);
            if (square) { fw = Math.min(w, h) * 0.72f; fh = fw; }
            float cx = w / 2f, cy = h * 0.45f;
            frame.set(cx - fw / 2f, cy - fh / 2f, cx + fw / 2f, cy + fh / 2f);
        }

        @Override
        protected void onDraw(Canvas c) {
            Path p = new Path();
            p.setFillType(Path.FillType.EVEN_ODD);
            p.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
            p.addRect(frame, Path.Direction.CW);
            c.drawPath(p, dim);
            float k = frame.height() * 0.3f;
            c.drawLine(frame.left, frame.top, frame.left + k, frame.top, corner);
            c.drawLine(frame.left, frame.top, frame.left, frame.top + k, corner);
            c.drawLine(frame.right, frame.top, frame.right - k, frame.top, corner);
            c.drawLine(frame.right, frame.top, frame.right, frame.top + k, corner);
            c.drawLine(frame.left, frame.bottom, frame.left + k, frame.bottom, corner);
            c.drawLine(frame.left, frame.bottom, frame.left, frame.bottom - k, corner);
            c.drawLine(frame.right, frame.bottom, frame.right - k, frame.bottom, corner);
            c.drawLine(frame.right, frame.bottom, frame.right, frame.bottom - k, corner);
            if (square) { if (found) c.drawRect(frame, line); return; }
            float y = frame.centerY();
            c.drawLine(frame.left + k * 0.4f, y, frame.right - k * 0.4f, y, line);
        }
    }
}
