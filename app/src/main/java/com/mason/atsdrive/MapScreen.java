package com.mason.atsdrive;

import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.model.Action;
import androidx.car.app.model.ActionStrip;
import androidx.car.app.model.CarIcon;
import androidx.car.app.model.DateTimeWithZone;
import androidx.car.app.model.Distance;
import androidx.car.app.model.Template;
import androidx.car.app.navigation.model.MessageInfo;
import androidx.car.app.navigation.model.NavigationTemplate;
import androidx.car.app.navigation.model.RoutingInfo;
import androidx.car.app.navigation.model.Step;
import androidx.car.app.navigation.model.TravelEstimate;
import androidx.core.graphics.drawable.IconCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.util.TimeZone;

/** Main screen: TruckNav map full screen, job destination card, Truck / Job / zoom buttons. */
final class MapScreen extends Screen implements AtsSession.Observer {
    private static final long REFRESH_MS = 2000;

    private final AtsSession session;
    private long lastRefresh;
    private String lastKey = "";

    MapScreen(@NonNull CarContext car, AtsSession session) {
        super(car);
        this.session = session;
        getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override public void onStart(@NonNull LifecycleOwner o) { session.addObserver(MapScreen.this); }
            @Override public void onStop(@NonNull LifecycleOwner o) { session.removeObserver(MapScreen.this); }
        });
    }

    @Override
    public void onUpdate() {
        // The card only needs refreshing when what it shows changes, and not too often.
        Telemetry t = session.latest;
        String key = session.connected + "|" + t.gameRunning() + "|" + t.hasRoute() + "|" + t.cityDest
                + "|" + Math.round(t.navDistanceM / 800) + "|" + Math.round(t.navTimeS / 60);
        long now = SystemClock.elapsedRealtime();
        if (!key.equals(lastKey) && now - lastRefresh > REFRESH_MS) {
            lastKey = key;
            lastRefresh = now;
            invalidate();
        }
    }

    private CarIcon icon(int res) {
        return new CarIcon.Builder(IconCompat.createWithResource(getCarContext(), res)).build();
    }

    @NonNull
    @Override
    public Template onGetTemplate() {
        CarContext car = getCarContext();
        Telemetry t = session.latest;
        boolean metric = session.prefs.metric();

        ActionStrip actions = new ActionStrip.Builder()
                .addAction(new Action.Builder().setIcon(icon(R.drawable.ic_truck))
                        .setOnClickListener(() -> getScreenManager().push(new TruckScreen(car, session)))
                        .build())
                .addAction(new Action.Builder().setIcon(icon(R.drawable.ic_job))
                        .setOnClickListener(() -> getScreenManager().push(new JobScreen(car, session)))
                        .build())
                .build();

        ActionStrip mapActions = new ActionStrip.Builder()
                .addAction(new Action.Builder().setIcon(icon(R.drawable.ic_zoom_in))
                        .setOnClickListener(() -> session.map.zoom(true)).build())
                .addAction(new Action.Builder().setIcon(icon(R.drawable.ic_zoom_out))
                        .setOnClickListener(() -> session.map.zoom(false)).build())
                .addAction(Action.PAN)
                .build();

        NavigationTemplate.Builder b = new NavigationTemplate.Builder()
                .setActionStrip(actions)
                .setMapActionStrip(mapActions);

        if (!session.prefs.configured()) {
            b.setNavigationInfo(new MessageInfo.Builder("Set up ATS Drive")
                    .setText("Open ATS Drive on your phone and enter your PC's address").build());
        } else if (!session.connected) {
            b.setNavigationInfo(new MessageInfo.Builder("Not connected")
                    .setText("Trying " + session.client.currentHost()
                            + ". Set the PC address in the ATS Drive app on your phone.")
                    .build());
        } else if (!t.gameRunning()) {
            b.setNavigationInfo(new MessageInfo.Builder("ATS not running")
                    .setText("Start American Truck Simulator on the PC").build());
        } else if (t.hasRoute()) {
            String where = t.onJob ? Fmt.place(t.companyDest, t.cityDest) : "Route destination";
            String cue = (t.onJob && !t.cargo.isEmpty() ? t.cargo + " → " : "") + where;
            Distance remaining = distance(t.navDistanceM, metric);
            b.setNavigationInfo(new RoutingInfo.Builder()
                    .setCurrentStep(new Step.Builder(cue).build(), remaining)
                    .build());
            long secs = Math.max(0, Math.round(t.navTimeS));
            long arriveMs = System.currentTimeMillis() + secs * 1000;
            b.setDestinationTravelEstimate(new TravelEstimate.Builder(remaining,
                    DateTimeWithZone.create(arriveMs, TimeZone.getDefault()))
                    .setRemainingTimeSeconds(secs)
                    .build());
        } else {
            String title = t.onJob ? "Job: " + Fmt.place(t.companyDest, t.cityDest) : "Free roam";
            String text = t.onJob ? "Set a route in TruckNav or the in-game GPS"
                    : (t.truckBrand + " " + t.truckName).trim();
            b.setNavigationInfo(new MessageInfo.Builder(title)
                    .setText(text.isEmpty() ? "No job" : text).build());
        }
        return b.build();
    }

    static Distance distance(double meters, boolean metric) {
        if (metric) {
            double km = meters / 1000;
            return km < 1 ? Distance.create(Math.round(meters / 10) * 10, Distance.UNIT_METERS)
                    : Distance.create(km, km < 10 ? Distance.UNIT_KILOMETERS_P1 : Distance.UNIT_KILOMETERS);
        }
        double mi = meters / 1609.344;
        return mi < 0.2 ? Distance.create(Math.round(meters * 3.28084 / 50) * 50, Distance.UNIT_FEET)
                : Distance.create(mi, mi < 10 ? Distance.UNIT_MILES_P1 : Distance.UNIT_MILES);
    }
}
