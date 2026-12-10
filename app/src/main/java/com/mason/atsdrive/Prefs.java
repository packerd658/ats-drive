package com.mason.atsdrive;

import android.content.Context;
import android.content.SharedPreferences;

/** App settings, edited on the phone in SettingsActivity. */
final class Prefs {
    static final String DEFAULT_MAP_PATH = "/maps/navvoice.html";

    private final SharedPreferences p;

    Prefs(Context c) { p = c.getSharedPreferences("ats_drive", Context.MODE_PRIVATE); }

    String host()         { return p.getString("host", "").trim(); }
    /** Second address to try when the first fails, e.g. the PC's Tailscale IP when the phone's Wi-Fi is on the Carsifi. */
    String fallbackHost() { return p.getString("fallback", "").trim(); }
    String mapPath()      { return p.getString("map_path", DEFAULT_MAP_PATH).trim(); }
    int mapPort()         { return p.getInt("map_port", 8628); }
    int telemetryPort()   { return p.getInt("tele_port", 30001); }
    boolean metric()      { return p.getBoolean("metric", false); }

    void save(String host, String fallback, String mapPath, boolean metric) {
        p.edit().putString("host", host.trim()).putString("fallback", fallback.trim())
                .putString("map_path", mapPath.trim()).putBoolean("metric", metric).apply();
    }

    /** True once the PC's address has been entered on the phone. */
    boolean configured() { return !host().isEmpty() || !fallbackHost().isEmpty(); }

    String[] hosts() {
        String h = host(), f = fallbackHost();
        if (h.isEmpty()) return new String[]{f};
        return f.isEmpty() ? new String[]{h} : new String[]{h, f};
    }

    String mapUrl(String host) {
        String path = mapPath();
        if (!path.startsWith("/")) path = "/" + path;
        return "http://" + host + ":" + mapPort() + path;
    }
}
