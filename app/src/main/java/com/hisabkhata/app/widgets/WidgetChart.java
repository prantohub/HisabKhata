package com.hisabkhata.app.widgets;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Small charts drawn into a bitmap for the widgets. */
final class WidgetChart {
    private WidgetChart() {}

    /** Income vs expense bars for up to six months; sel = highlighted month. Hidden amounts draw grey bars. */
    static Bitmap months(String[] labels, double[] inc, double[] exp, int sel, boolean shown, boolean night, int green, int red) {
        int W = 720, H = 210, base = H - 34;
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int n = labels.length;
        double mx = 1;
        for (int i = 0; i < n; i++) mx = Math.max(mx, Math.max(inc[i], exp[i]));
        float slot = (float) W / n, bw = slot * 0.24f, top = 8;
        p.setColor(night ? 0x22FFFFFF : 0x14000000);
        cv.drawRect(0, base, W, base + 2, p);
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTextSize(24);
        for (int i = 0; i < n; i++) {
            float cx = slot * i + slot / 2;
            double a = shown ? inc[i] / mx : 0.35 + 0.1 * (i % 3), e = shown ? exp[i] / mx : 0.25 + 0.1 * ((i + 1) % 3);
            float h1 = (float) Math.max(3, a * (base - top)), h2 = (float) Math.max(3, e * (base - top));
            int alpha = i == sel ? 0xFF : 0x8C;
            int gc = shown ? green : (night ? 0xFF555A63 : 0xFFC9CDD3), rc = shown ? red : (night ? 0xFF444850 : 0xFFDDE0E4);
            p.setColor((gc & 0x00FFFFFF) | (alpha << 24));
            cv.drawRoundRect(new RectF(cx - bw - 3, base - h1, cx - 3, base), 8, 8, p);
            p.setColor((rc & 0x00FFFFFF) | (alpha << 24));
            cv.drawRoundRect(new RectF(cx + 3, base - h2, cx + bw + 3, base), 8, 8, p);
            tp.setColor(i == sel ? (night ? 0xFFF2F3F5 : 0xFF14161A) : (night ? 0xFF7D838D : 0xFF8A909A));
            tp.setFakeBoldText(i == sel);
            String l = labels[i];
            int sp = l.indexOf(' ');
            cv.drawText(sp > 0 ? l.substring(0, sp) : l, cx, H - 6, tp);
        }
        return b;
    }

    /** One bar split into money in (green) and money out (red). */
    static Bitmap split(double in, double out, boolean shown, boolean night, int green, int red) {
        int W = 720, H = 30;
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        double t = in + out;
        float f = !shown || t <= 0 ? 0.5f : (float) (in / t);
        p.setColor(shown && t > 0 ? red : (night ? 0xFF3A3E46 : 0xFFE3E6EA));
        cv.drawRoundRect(new RectF(0, 4, W, H - 4), 11, 11, p);
        if (shown && t > 0 && f > 0) {
            p.setColor(green);
            cv.drawRoundRect(new RectF(0, 4, Math.max(22, W * f), H - 4), 11, 11, p);
        }
        return b;
    }
}
