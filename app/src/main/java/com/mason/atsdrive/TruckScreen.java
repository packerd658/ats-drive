package com.mason.atsdrive;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Fuel, damage, cruise and rest status of the truck. */
final class TruckScreen extends InfoScreen {
    TruckScreen(@NonNull CarContext car, AtsSession session) { super(car, session); }

    @Override
    String title() {
        Telemetry t = session.latest;
        String name = (t.truckBrand + " " + t.truckName).trim();
        return name.isEmpty() ? "Truck" : name;
    }

    @Override
    List<String[]> rows(Telemetry t, boolean metric) {
        List<String[]> r = new ArrayList<>();
        if (!t.gameRunning()) {
            r.add(new String[]{"No truck data", session.connected
                    ? "Start American Truck Simulator on the PC"
                    : "Can't reach the PC at " + session.client.currentHost()});
            return r;
        }
        int fuelPct = t.fuelCapacityLitres > 0 ? (int) Math.round(100 * t.fuelLitres / t.fuelCapacityLitres) : 0;
        r.add(new String[]{"Fuel " + fuelPct + "%" + (t.fuelWarning ? "  ⚠ low" : ""),
                Fmt.fuel(t.fuelLitres, metric) + " of " + Fmt.fuel(t.fuelCapacityLitres, metric)
                        + "  ·  range " + Fmt.distanceKm(t.fuelRangeKm, metric)});

        double worst = Math.max(Math.max(t.dmgEngine, t.dmgTransmission),
                Math.max(Math.max(t.dmgCabin, t.dmgChassis), t.dmgWheels));
        r.add(new String[]{"Wear " + Fmt.pct(worst),
                String.format(Locale.US, "Engine %s · Trans %s · Cabin %s · Chassis %s · Wheels %s",
                        Fmt.pct(t.dmgEngine), Fmt.pct(t.dmgTransmission), Fmt.pct(t.dmgCabin),
                        Fmt.pct(t.dmgChassis), Fmt.pct(t.dmgWheels))});

        String cruise = t.cruiseOn ? "Cruise " + Math.round(metric ? t.cruiseKph : t.cruiseMph)
                + " " + Fmt.speedUnit(metric) : "Cruise off";
        r.add(new String[]{Fmt.speed(t, metric) + " " + Fmt.speedUnit(metric) + "  ·  gear " + Fmt.gear(t.gear),
                cruise + "  ·  " + Math.round(t.rpm) + " rpm" + (t.parkingBrake ? "  ·  parking brake" : "")});

        r.add(new String[]{"Rest stop in " + Fmt.minutes(t.restStopMinutes),
                "Odometer " + Fmt.distanceKm(t.odometerKm, metric)
                        + (t.trailerAttached ? "  ·  trailer attached" : "")});
        return r;
    }
}
