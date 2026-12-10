package com.mason.atsdrive;

import org.json.JSONArray;
import org.json.JSONObject;

/** One snapshot of TruckNav's telemetry feed (ws://PC:30001), with only the fields ATS Drive shows. */
final class Telemetry {
    String game = "";
    boolean paused;
    // truck
    String truckBrand = "", truckName = "";
    double speedKph, speedMph, cruiseKph, cruiseMph, rpm, odometerKm;
    boolean cruiseOn, parkingBrake, fuelWarning;
    int gear;
    double fuelLitres, fuelCapacityLitres, fuelRangeKm, avgConsumption;
    double dmgEngine, dmgTransmission, dmgCabin, dmgChassis, dmgWheels;
    // job
    boolean onJob, cargoLoaded;
    String cargo = "", citySource = "", companySource = "", cityDest = "", companyDest = "";
    double cargoMassKg, cargoDamage;
    long income;
    long deliveryMinutesLeft = -1;
    // navigation
    double navDistanceM, navTimeS, speedLimitKph, speedLimitMph;
    long restStopMinutes = -1;
    boolean trailerAttached;

    boolean gameRunning() {
        return !game.isEmpty() && !game.equalsIgnoreCase("unknown");
    }

    boolean hasRoute() { return navDistanceM > 100; }

    static Telemetry parse(String json) throws Exception {
        JSONObject o = new JSONObject(json);
        Telemetry t = new Telemetry();
        t.game = o.optString("game", "");
        t.paused = o.optBoolean("paused");

        JSONObject common = o.optJSONObject("common");
        if (common != null) t.restStopMinutes = common.optLong("nextRestStopMinutes", -1);

        JSONObject truck = o.optJSONObject("truck");
        if (truck != null) {
            JSONObject k = truck.optJSONObject("constants");
            if (k != null) {
                t.fuelCapacityLitres = k.optDouble("fuelCapacity", 0);
                t.truckBrand = k.optString("brand", "");
                t.truckName = k.optString("name", "");
            }
            JSONObject cur = truck.optJSONObject("current");
            if (cur != null) {
                t.parkingBrake = cur.optBoolean("parkingBrake");
                JSONObject d = cur.optJSONObject("dashboard");
                if (d != null) {
                    t.fuelLitres = d.optDouble("fuelAmount", 0);
                    t.avgConsumption = d.optDouble("averageConsumption", 0);
                    t.fuelRangeKm = d.optDouble("fuelRange", 0);
                    t.fuelWarning = d.optBoolean("fuelWarning");
                    t.gear = d.optInt("currentGear", 0);
                    t.speedKph = d.optDouble("speedKph", 0);
                    t.speedMph = d.optDouble("speedMph", 0);
                    t.cruiseKph = d.optDouble("cruiseControlSpeedKph", 0);
                    t.cruiseMph = d.optDouble("cruiseControlSpeedMph", 0);
                    t.cruiseOn = d.optBoolean("cruiseControlActive");
                    t.rpm = d.optDouble("rpm", 0);
                    t.odometerKm = d.optDouble("odometer", 0);
                }
                JSONObject dm = cur.optJSONObject("damage");
                if (dm != null) {
                    t.dmgEngine = dm.optDouble("engine", 0);
                    t.dmgTransmission = dm.optDouble("transmission", 0);
                    t.dmgCabin = dm.optDouble("cabin", 0);
                    t.dmgChassis = dm.optDouble("chassis", 0);
                    t.dmgWheels = dm.optDouble("wheels", 0);
                }
            }
        }

        JSONArray trailers = o.optJSONArray("trailers");
        if (trailers != null && trailers.length() > 0) {
            JSONObject tr = trailers.optJSONObject(0);
            if (tr != null) t.trailerAttached = tr.optBoolean("attached");
        }

        JSONObject job = o.optJSONObject("job");
        if (job != null) {
            t.cargoLoaded = job.optBoolean("cargoLoaded");
            t.income = job.optLong("income", 0);
            t.cityDest = job.optString("cityDestination", "");
            t.companyDest = job.optString("companyDestination", "");
            t.citySource = job.optString("citySource", "");
            t.companySource = job.optString("companySource", "");
            JSONObject c = job.optJSONObject("cargo");
            if (c != null) {
                t.cargo = c.optString("name", "");
                t.cargoMassKg = c.optDouble("mass", 0);
                t.cargoDamage = c.optDouble("cargoDamage", 0);
            }
            t.deliveryMinutesLeft = gameMinutes(job.optString("remainingDeliveryTime", ""));
        }
        JSONObject ev = o.optJSONObject("specialEvents");
        t.onJob = (ev != null && ev.optBoolean("onJob")) || t.income > 0;

        JSONObject nav = o.optJSONObject("navigation");
        if (nav != null) {
            t.navDistanceM = nav.optDouble("distance", 0);
            t.navTimeS = nav.optDouble("time", 0);
            t.speedLimitKph = nav.optDouble("speedLimitKph", 0);
            t.speedLimitMph = nav.optDouble("speedLimitMph", 0);
        }
        return t;
    }

    /**
     * TruckNav sends game durations as dates counted from 0001-01-01T00:00:00Z,
     * e.g. "0001-01-02T03:30:00Z" = 1 day 3 h 30 min. Returns minutes, or -1.
     */
    static long gameMinutes(String s) {
        try {
            if (s == null || !s.startsWith("0001-01-")) return -1;
            int day = Integer.parseInt(s.substring(8, 10));
            int h = Integer.parseInt(s.substring(11, 13));
            int m = Integer.parseInt(s.substring(14, 16));
            long total = (day - 1) * 1440L + h * 60L + m;
            return total > 0 ? total : -1;
        } catch (Exception e) {
            return -1;
        }
    }
}
