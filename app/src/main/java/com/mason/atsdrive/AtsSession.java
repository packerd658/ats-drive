package com.mason.atsdrive;

import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.car.app.Screen;
import androidx.car.app.Session;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.util.ArrayList;
import java.util.List;

/** One Android Auto connection: owns the telemetry feed and the map, shared by all screens. */
final class AtsSession extends Session implements TelemetryClient.Listener {
    interface Observer { void onUpdate(); }

    Prefs prefs;
    MapRenderer map;
    TelemetryClient client;
    Telemetry latest = new Telemetry();
    boolean connected;
    String lastError;
    private final List<Observer> observers = new ArrayList<>();

    @NonNull
    @Override
    public Screen onCreateScreen(@NonNull Intent intent) {
        prefs = new Prefs(getCarContext());
        map = new MapRenderer(getCarContext(), prefs);
        client = new TelemetryClient(prefs, this);
        map.showStatus(prefs.configured() ? "Connecting to " + prefs.hosts()[0] + "…"
                : "Open ATS Drive on your phone and enter your PC's address");
        getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override public void onStart(@NonNull LifecycleOwner o) { client.start(); }
            @Override public void onStop(@NonNull LifecycleOwner o) { client.stop(); }
            @Override public void onDestroy(@NonNull LifecycleOwner o) { map.release(); }
        });
        return new MapScreen(getCarContext(), this);
    }

    void addObserver(Observer o) { observers.add(o); }
    void removeObserver(Observer o) { observers.remove(o); }

    private void notifyObservers() {
        for (Observer o : new ArrayList<>(observers)) o.onUpdate();
    }

    @Override
    public void onTelemetry(Telemetry t) {
        latest = t;
        map.showTelemetry(t);
        map.showStatus(t.gameRunning() ? null : "Waiting for American Truck Simulator…");
        notifyObservers();
    }

    @Override
    public void onConnection(boolean ok, String host, String error) {
        connected = ok;
        lastError = error;
        if (ok) {
            map.showMap(host);
            map.showStatus(null);
        } else {
            map.showStatus(host.isEmpty() ? "Open ATS Drive on your phone and enter your PC's address"
                    : "Can't reach the PC at " + host
                    + "\nIs TruckNav running? (retrying)");
        }
        notifyObservers();
    }
}
