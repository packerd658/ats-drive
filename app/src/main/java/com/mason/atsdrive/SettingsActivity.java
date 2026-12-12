package com.mason.atsdrive;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Phone screen: where to find the PC, plus a connection test and setup notes. */
public final class SettingsActivity extends Activity {
    private Prefs prefs;
    private EditText host, fallback, mapPath;
    private CheckBox metric;
    private TextView result;
    private TelemetryClient test;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(20);
        col.setPadding(pad, pad, pad, pad);

        TextView title = label("ATS Drive", 26, true);
        col.addView(title);
        col.addView(label("Shows your American Truck Simulator map, speed, fuel and job in Android Auto, "
                + "using TruckNav on your PC.", 14, false));

        col.addView(label("\nPC address (home Wi-Fi)", 15, true));
        host = field(prefs.host(), "192.168.1.50");
        col.addView(host);

        col.addView(label("\nFallback address (optional)", 15, true));
        col.addView(label("Tried when the first fails. While Android Auto runs through the Carsifi, the phone's "
                + "Wi-Fi may be on the Carsifi instead of home, so put the PC's Tailscale address here.", 13, false));
        fallback = field(prefs.fallbackHost(), "e.g. 100.x.y.z");
        col.addView(fallback);

        col.addView(label("\nMap page on TruckNav (port 8628)", 15, true));
        col.addView(label("/maps/navvoice.html adds spoken turn directions; / is the plain TruckNav map.", 13, false));
        mapPath = field(prefs.mapPath(), Prefs.DEFAULT_MAP_PATH);
        col.addView(mapPath);

        metric = new CheckBox(this);
        metric.setText("Metric units (km/h, km, litres)");
        metric.setChecked(prefs.metric());
        col.addView(metric);

        Button save = new Button(this);
        save.setText("Save and test connection");
        save.setOnClickListener(v -> saveAndTest());
        col.addView(save);

        result = label("", 14, true);
        col.addView(result);

        col.addView(label("\nSetup", 17, true));
        col.addView(label(
                "1. Install ATS Drive from Google Play. Android Auto hides copies installed from an APK, "
                + "even with \"Unknown sources\" on.\n"
                + "2. Android Auto → Settings → Customize launcher → make sure ATS Drive is ticked.\n"
                + "3. On the PC: keep TruckNav running (it serves the map on 8628 and telemetry on 30001) "
                + "and allow both ports through Windows Firewall.\n"
                + "4. Connect to the head unit (Pixel 4 XL through the Carsifi) and open ATS Drive.", 14, false));

        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);   // Android 15+ draws under the title bar and keyboard otherwise
        sv.addView(col);
        setContentView(sv);
    }

    private void saveAndTest() {
        prefs.save(host.getText().toString(), fallback.getText().toString(),
                mapPath.getText().toString(), metric.isChecked());
        if (test != null) test.stop();
        if (!prefs.configured()) {
            result.setTextColor(Color.rgb(255, 138, 128));
            result.setText("Enter your PC's address first");
            return;
        }
        result.setTextColor(Color.LTGRAY);
        result.setText("Testing " + String.join(" then ", prefs.hosts()) + "…");
        test = new TelemetryClient(prefs, new TelemetryClient.Listener() {
            boolean reported;
            @Override public void onTelemetry(Telemetry t) {
                if (reported) return;
                reported = true;
                result.setTextColor(Color.rgb(105, 240, 174));
                result.setText("✓ Connected to " + test.currentHost() + (t.gameRunning()
                        ? " — " + t.game.toUpperCase() + " is running" : " — TruckNav is up, game not running"));
                test.stop();
            }
            @Override public void onConnection(boolean ok, String h, String err) {
                if (!ok) {
                    result.setTextColor(Color.rgb(255, 138, 128));
                    result.setText("✗ " + h + ": " + err + "\n(retrying…)");
                }
            }
        });
        test.start();
    }

    @Override
    protected void onDestroy() {
        if (test != null) test.stop();
        super.onDestroy();
    }

    private TextView label(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private EditText field(String value, String hint) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        e.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
