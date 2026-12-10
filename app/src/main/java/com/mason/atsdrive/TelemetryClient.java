package com.mason.atsdrive;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/**
 * Keeps a WebSocket open to TruckNav's telemetry server and hands parsed snapshots to the
 * listener on the main thread, at most a few times a second. Tries each configured host in turn
 * and reconnects on its own.
 */
final class TelemetryClient {
    interface Listener {
        void onTelemetry(Telemetry t);
        void onConnection(boolean connected, String host, String error);
    }

    private static final String TAG = "AtsDrive";
    private static final long MIN_UPDATE_MS = 250;

    private final Prefs prefs;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final OkHttpClient http = new OkHttpClient.Builder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .pingInterval(10, TimeUnit.SECONDS)
            .build();

    private WebSocket socket;
    private int hostIndex;
    private boolean running;
    private long lastDelivered;
    private String connectedHost;

    TelemetryClient(Prefs prefs, Listener listener) {
        this.prefs = prefs;
        this.listener = listener;
    }

    /** Address that answered last, or the first configured one. */
    String currentHost() {
        if (connectedHost != null) return connectedHost;
        String[] h = prefs.hosts();
        return h[Math.min(hostIndex, h.length - 1)];
    }

    void start() {
        if (running) return;
        running = true;
        connect();
    }

    void stop() {
        running = false;
        main.removeCallbacksAndMessages(null);
        if (socket != null) socket.cancel();
        socket = null;
    }

    private void connect() {
        if (!running) return;
        if (!prefs.configured()) {
            main.post(() -> listener.onConnection(false, "", "no address set"));
            return;
        }
        String[] hosts = prefs.hosts();
        if (hostIndex >= hosts.length) hostIndex = 0;
        final String host = hosts[hostIndex];
        Request req = new Request.Builder().url("ws://" + host + ":" + prefs.telemetryPort()).build();
        socket = http.newWebSocket(req, new WebSocketListener() {
            @Override public void onOpen(WebSocket ws, Response r) {
                main.post(() -> {
                    connectedHost = host;
                    listener.onConnection(true, host, null);
                });
            }

            @Override public void onMessage(WebSocket ws, String text) {
                long now = SystemClock.elapsedRealtime();
                if (now - lastDelivered < MIN_UPDATE_MS) return;
                lastDelivered = now;
                try {
                    Telemetry t = Telemetry.parse(text);
                    main.post(() -> listener.onTelemetry(t));
                } catch (Exception e) {
                    Log.w(TAG, "bad telemetry", e);
                }
            }

            @Override public void onFailure(WebSocket ws, Throwable e, Response r) {
                fail(ws, host, e.getClass().getSimpleName() + ": " + e.getMessage());
            }

            @Override public void onClosed(WebSocket ws, int code, String reason) {
                fail(ws, host, "closed " + code);
            }
        });
    }

    private void fail(WebSocket ws, String host, String why) {
        main.post(() -> {
            if (ws != socket) return;
            Log.i(TAG, "telemetry " + host + " failed: " + why);
            connectedHost = null;
            listener.onConnection(false, host, why);
            hostIndex++;
            main.postDelayed(this::connect, 3000);
        });
    }
}
