package com.mason.atsdrive;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The current delivery: cargo, route, pay and deadline. */
final class JobScreen extends InfoScreen {
    JobScreen(@NonNull CarContext car, AtsSession session) { super(car, session); }

    @Override
    String title() { return "Job"; }

    @Override
    List<String[]> rows(Telemetry t, boolean metric) {
        List<String[]> r = new ArrayList<>();
        if (!t.gameRunning() || !t.onJob) {
            r.add(new String[]{"No active job", t.gameRunning()
                    ? "Take a job from the freight market" : "Waiting for American Truck Simulator"});
            return r;
        }
        r.add(new String[]{t.cargo.isEmpty() ? "Cargo" : t.cargo,
                Fmt.mass(t.cargoMassKg, metric) + "  ·  damage " + Fmt.pct(t.cargoDamage)
                        + (t.cargoLoaded ? "" : "  ·  not loaded yet")});
        r.add(new String[]{"To " + Fmt.place(t.companyDest, t.cityDest),
                "From " + Fmt.place(t.companySource, t.citySource)});
        String left = t.hasRoute() ? Fmt.distanceKm(t.navDistanceM / 1000, metric) + " to go  ·  "
                + Fmt.minutes(Math.round(t.navTimeS / 60)) + " driving" : "No route set";
        r.add(new String[]{"Deliver within " + Fmt.minutes(t.deliveryMinutesLeft), left});
        r.add(new String[]{String.format(Locale.US, "Pays $%,d", t.income), ""});
        return r;
    }
}
