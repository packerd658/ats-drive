package com.mason.atsdrive;

import java.util.Locale;

/** Unit conversions and text for the car screen. ATS is US, so imperial is the default. */
final class Fmt {
    private Fmt() {}

    static int speed(Telemetry t, boolean metric) {
        return (int) Math.round(Math.abs(metric ? t.speedKph : t.speedMph));
    }

    static int limit(Telemetry t, boolean metric) {
        return (int) Math.round(metric ? t.speedLimitKph : t.speedLimitMph);
    }

    static String speedUnit(boolean metric) { return metric ? "km/h" : "mph"; }

    static String distanceKm(double km, boolean metric) {
        double v = metric ? km : km * 0.621371;
        return String.format(Locale.US, v < 10 ? "%.1f %s" : "%.0f %s", v, metric ? "km" : "mi");
    }

    static String fuel(double litres, boolean metric) {
        return metric ? Math.round(litres) + " L" : Math.round(litres * 0.264172) + " gal";
    }

    static String mass(double kg, boolean metric) {
        return metric ? String.format(Locale.US, "%.1f t", kg / 1000)
                : String.format(Locale.US, "%,d lb", Math.round(kg * 2.20462));
    }

    static String minutes(long min) {
        if (min < 0) return "–";
        long d = min / 1440, h = (min % 1440) / 60, m = min % 60;
        if (d > 0) return d + "d " + h + "h";
        if (h > 0) return h + "h " + m + "m";
        return m + "m";
    }

    static String gear(int g) {
        if (g == 0) return "N";
        if (g < 0) return "R" + (g < -1 ? -g : "");
        return String.valueOf(g);
    }

    static String pct(double frac) { return Math.round(frac * 100) + "%"; }

    static String place(String company, String city) {
        if (company.isEmpty()) return city.isEmpty() ? "–" : city;
        return city.isEmpty() ? company : company + ", " + city;
    }
}
