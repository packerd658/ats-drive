package com.mason.atsdrive;

import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.model.Action;
import androidx.car.app.model.Pane;
import androidx.car.app.model.PaneTemplate;
import androidx.car.app.model.Row;
import androidx.car.app.model.Template;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.util.List;

/** A live-updating list of label/value rows (used by the Truck and Job screens). */
abstract class InfoScreen extends Screen implements AtsSession.Observer {
    final AtsSession session;
    private long lastRefresh;
    private String lastText = "";

    InfoScreen(@NonNull CarContext car, AtsSession session) {
        super(car);
        this.session = session;
        getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override public void onStart(@NonNull LifecycleOwner o) { session.addObserver(InfoScreen.this); }
            @Override public void onStop(@NonNull LifecycleOwner o) { session.removeObserver(InfoScreen.this); }
        });
    }

    abstract String title();

    /** Pairs of {title, detail}. Pane templates show up to 4 rows on most cars. */
    abstract List<String[]> rows(Telemetry t, boolean metric);

    @Override
    public void onUpdate() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastRefresh < 3000) return;
        String text = flatten(rows(session.latest, session.prefs.metric()));
        if (text.equals(lastText)) return;
        lastRefresh = now;
        invalidate();
    }

    private static String flatten(List<String[]> rows) {
        StringBuilder sb = new StringBuilder();
        for (String[] r : rows) sb.append(r[0]).append('|').append(r[1]).append('\n');
        return sb.toString();
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        List<String[]> rows = rows(session.latest, session.prefs.metric());
        lastText = flatten(rows);
        Pane.Builder pane = new Pane.Builder();
        int n = 0;
        for (String[] r : rows) {
            if (n++ >= 4) break;
            Row.Builder row = new Row.Builder().setTitle(r[0]);
            if (r[1] != null && !r[1].isEmpty()) row.addText(r[1]);
            pane.addRow(row.build());
        }
        return new PaneTemplate.Builder(pane.build())
                .setTitle(title())
                .setHeaderAction(Action.BACK)
                .build();
    }
}
