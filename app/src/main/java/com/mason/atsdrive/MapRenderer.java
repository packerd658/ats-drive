package com.mason.atsdrive;

import android.annotation.SuppressLint;
import android.app.Presentation;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.car.app.AppManager;
import androidx.car.app.CarContext;
import androidx.car.app.SurfaceCallback;
import androidx.car.app.SurfaceContainer;

import java.util.Locale;

/**
 * Draws on the Android Auto map surface. The surface becomes a private virtual display, and a
 * Presentation on it holds a WebView showing TruckNav's map from the PC, plus a speed / limit /
 * fuel strip drawn on top. Pan, zoom and taps from the car are passed to the WebView.
 */
final class MapRenderer implements SurfaceCallback {
    private static final String TAG = "AtsDrive";

    private final CarContext car;
    private final Prefs prefs;

    private VirtualDisplay display;
    private Presentation presentation;
    private WebView web;
    private TextView speedText, speedUnit, limitText, infoText, statusText;
    private View limitSign;
    private LinearLayout strip;
    private float density = 1f;
    private final Rect visible = new Rect();
    private String loadedUrl;

    MapRenderer(CarContext car, Prefs prefs) {
        this.car = car;
        this.prefs = prefs;
        car.getCarService(AppManager.class).setSurfaceCallback(this);
    }

    // ---------------------------------------------------------------- surface lifecycle

    @Override
    public void onSurfaceAvailable(@NonNull SurfaceContainer sc) {
        release();
        if (sc.getSurface() == null) return;
        density = sc.getDpi() / 160f;
        DisplayManager dm = car.getSystemService(DisplayManager.class);
        display = dm.createVirtualDisplay("ATS Drive map", sc.getWidth(), sc.getHeight(),
                sc.getDpi(), sc.getSurface(), 0);
        presentation = new Presentation(car, display.getDisplay());
        presentation.setContentView(buildViews(presentation.getContext()));
        presentation.show();
        visible.set(0, 0, sc.getWidth(), sc.getHeight());
        placeOverlay();
    }

    @Override
    public void onVisibleAreaChanged(@NonNull Rect area) {
        visible.set(area);
        placeOverlay();
    }

    @Override
    public void onStableAreaChanged(@NonNull Rect area) { }

    @Override
    public void onSurfaceDestroyed(@NonNull SurfaceContainer sc) {
        release();
    }

    void release() {
        if (presentation != null) presentation.dismiss();
        if (web != null) web.destroy();
        if (display != null) display.release();
        presentation = null;
        web = null;
        strip = null;
        display = null;
        loadedUrl = null;
    }

    // ---------------------------------------------------------------- views

    @SuppressLint("SetJavaScriptEnabled")
    private View buildViews(android.content.Context ctx) {
        FrameLayout root = new FrameLayout(ctx);
        root.setBackgroundColor(Color.rgb(27, 30, 34));

        web = new WebView(ctx);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));

        // status line (shown while the PC can't be reached)
        statusText = text(ctx, 16, Typeface.BOLD);
        statusText.setBackground(pill(Color.argb(230, 20, 22, 26)));
        statusText.setPadding(dp(16), dp(10), dp(16), dp(10));
        statusText.setGravity(Gravity.CENTER);
        root.addView(statusText, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        // speed / limit / info strip, bottom-left of the visible area
        strip = new LinearLayout(ctx);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setBackground(pill(Color.argb(225, 20, 22, 26)));
        strip.setPadding(dp(14), dp(6), dp(14), dp(6));

        LinearLayout spd = new LinearLayout(ctx);
        spd.setOrientation(LinearLayout.VERTICAL);
        spd.setGravity(Gravity.CENTER_HORIZONTAL);
        speedText = text(ctx, 34, Typeface.BOLD);
        speedUnit = text(ctx, 11, Typeface.NORMAL);
        speedUnit.setTextColor(Color.rgb(170, 175, 182));
        spd.addView(speedText);
        spd.addView(speedUnit);
        strip.addView(spd);

        // US-style speed limit sign
        LinearLayout sign = new LinearLayout(ctx);
        sign.setOrientation(LinearLayout.VERTICAL);
        sign.setGravity(Gravity.CENTER);
        GradientDrawable sb = new GradientDrawable();
        sb.setColor(Color.WHITE);
        sb.setStroke(dp(2), Color.BLACK);
        sb.setCornerRadius(dp(5));
        sign.setBackground(sb);
        sign.setPadding(dp(6), dp(2), dp(6), dp(3));
        TextView lim = text(ctx, 8, Typeface.BOLD);
        lim.setText("SPEED\nLIMIT");
        lim.setGravity(Gravity.CENTER);
        lim.setTextColor(Color.BLACK);
        lim.setLineSpacing(0, 0.85f);
        limitText = text(ctx, 22, Typeface.BOLD);
        limitText.setTextColor(Color.BLACK);
        sign.addView(lim);
        sign.addView(limitText);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.leftMargin = dp(12);
        strip.addView(sign, slp);
        limitSign = sign;

        infoText = text(ctx, 14, Typeface.BOLD);
        infoText.setLineSpacing(dp(2), 1f);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-2, -2);
        ilp.leftMargin = dp(14);
        strip.addView(infoText, ilp);

        root.addView(strip, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START));
        strip.setVisibility(View.GONE);
        return root;
    }

    private void placeOverlay() {
        if (presentation == null) return;
        if (strip == null) return;
        strip.post(() -> {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) strip.getLayoutParams();
            lp.leftMargin = visible.left + dp(12);
            lp.topMargin = Math.max(visible.top, visible.bottom - strip.getHeight() - dp(12));
            strip.setLayoutParams(lp);
        });
    }

    // ---------------------------------------------------------------- data

    /** Loads (or keeps) the TruckNav map from this host. */
    void showMap(String host) {
        if (web == null) return;
        String url = prefs.mapUrl(host);
        if (url.equals(loadedUrl)) return;
        loadedUrl = url;
        Log.i(TAG, "map " + url);
        web.loadUrl(url);
    }

    void reloadMap() {
        if (web != null && loadedUrl != null) web.reload();
    }

    void showStatus(String msg) {
        if (statusText == null) return;
        statusText.setText(msg);
        statusText.setVisibility(msg == null ? View.GONE : View.VISIBLE);
    }

    void showTelemetry(Telemetry t) {
        if (presentation == null) return;
        boolean metric = prefs.metric();
        if (!t.gameRunning()) {
            strip.setVisibility(View.GONE);
            return;
        }
        boolean wasHidden = strip.getVisibility() != View.VISIBLE;
        strip.setVisibility(View.VISIBLE);

        int spd = Fmt.speed(t, metric), lim = Fmt.limit(t, metric);
        speedText.setText(String.valueOf(spd));
        speedText.setTextColor(lim > 0 && spd > lim + 2 ? Color.rgb(255, 82, 82) : Color.WHITE);
        speedUnit.setText(Fmt.speedUnit(metric) + "  ·  " + Fmt.gear(t.gear));
        limitSign.setVisibility(lim > 0 ? View.VISIBLE : View.GONE);
        limitText.setText(String.valueOf(lim));

        StringBuilder sb = new StringBuilder();
        sb.append("⛽ ").append(Fmt.fuel(t.fuelLitres, metric))
          .append("  ·  ").append(Fmt.distanceKm(t.fuelRangeKm, metric));
        if (t.cruiseOn) {
            sb.append("\nCruise ").append(Math.round(metric ? t.cruiseKph : t.cruiseMph));
        }
        if (t.paused) sb.append("\nPaused");
        infoText.setText(sb);
        infoText.setTextColor(t.fuelWarning ? Color.rgb(255, 171, 64) : Color.WHITE);
        if (wasHidden) placeOverlay();
    }

    // ---------------------------------------------------------------- input from the car

    @Override
    public void onScroll(float dx, float dy) {
        if (web == null) return;
        float cx = visible.exactCenterX(), cy = visible.exactCenterY();
        long t = SystemClock.uptimeMillis();
        touch(MotionEvent.ACTION_DOWN, cx, cy, t, t);
        touch(MotionEvent.ACTION_MOVE, cx - dx / 2, cy - dy / 2, t, t + 8);
        touch(MotionEvent.ACTION_MOVE, cx - dx, cy - dy, t, t + 16);
        touch(MotionEvent.ACTION_UP, cx - dx, cy - dy, t, t + 24);
    }

    @Override
    public void onFling(float vx, float vy) { }

    @Override
    public void onScale(float fx, float fy, float scale) {
        if (fx < 0 || fy < 0) { fx = visible.exactCenterX(); fy = visible.exactCenterY(); }
        wheel(fx, fy, scale > 1 ? -1 : 1);
    }

    @Override
    public void onClick(float x, float y) {
        if (web == null) return;
        long t = SystemClock.uptimeMillis();
        touch(MotionEvent.ACTION_DOWN, x, y, t, t);
        touch(MotionEvent.ACTION_UP, x, y, t, t + 40);
    }

    void zoom(boolean in) {
        wheel(visible.exactCenterX(), visible.exactCenterY(), in ? -1 : 1);
    }

    private void touch(int action, float x, float y, long down, long when) {
        MotionEvent e = MotionEvent.obtain(down, when, action, x, y, 0);
        web.dispatchTouchEvent(e);
        e.recycle();
    }

    /**
     * Zooms the web map the way a mouse wheel would. navvoice.html wraps TruckNav in a
     * same-origin iframe, so the event goes to whatever element is under the point inside it.
     */
    private void wheel(float x, float y, int direction) {
        if (web == null) return;
        String js = String.format(Locale.US,
            "(function(x,y,d){var w=window,el=document.elementFromPoint(x,y);"
          + "if(el&&el.tagName==='IFRAME'){try{var r=el.getBoundingClientRect();w=el.contentWindow;"
          + "x-=r.left;y-=r.top;el=w.document.elementFromPoint(x,y);}catch(e){}}"
          + "if(!el)return;for(var i=0;i<3;i++){el.dispatchEvent(new w.WheelEvent('wheel',"
          + "{deltaY:d*120,deltaMode:0,clientX:x,clientY:y,bubbles:true,cancelable:true}));}})(%f,%f,%d)",
            x / density, y / density, direction);
        web.evaluateJavascript(js, null);
    }

    // ---------------------------------------------------------------- helpers

    private TextView text(android.content.Context ctx, int sp, int style) {
        TextView v = new TextView(ctx);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTypeface(Typeface.create(Typeface.SANS_SERIF, style));
        v.setTextColor(Color.WHITE);
        v.setIncludeFontPadding(false);
        return v;
    }

    private GradientDrawable pill(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(14));
        return g;
    }

    private int dp(int v) {
        return Math.round(v * density);
    }
}
