package com.mydrone.app;

import android.os.Handler;
import android.location.Location;
import android.os.Looper;
import android.os.SystemClock;

import dji.common.flightcontroller.FlightControllerState;
import dji.common.flightcontroller.FlightMode;
import dji.common.flightcontroller.FlightWindWarning;
import dji.common.flightcontroller.GPSSignalLevel;
import dji.common.flightcontroller.LocationCoordinate3D;
import dji.common.model.LocationCoordinate2D;
import dji.sdk.battery.Battery;
import dji.sdk.gimbal.Gimbal;
import dji.keysdk.FlightControllerKey;
import dji.keysdk.KeyManager;
import dji.keysdk.callback.KeyListener;
import dji.sdk.airlink.AirLink;
import dji.sdk.flightcontroller.Compass;
import dji.sdk.flightcontroller.FlightController;
import dji.sdk.products.Aircraft;

/** Lee altura, viento, brújula y estado de vuelo. Solo escucha: las órdenes están en FlightControls. */
final class Telemetry {
    interface Listener {
        /** height y heading valen NaN cuando no hay dato. */
        /** windLevel es el nombre del enum FlightWindWarning, o null. */
        void onData(float height, String wind, String windLevel, float heading, boolean compassError,
                    FlightStatus flight, Health health);
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private FlightController controller;
    private AirLink airLink;
    private int controlSignal = Health.UNKNOWN;
    private boolean batteryLow;
    private boolean batteryCritical;
    private String gps;

    private float height = Float.NaN;
    private float heading = Float.NaN;
    private boolean compassError;
    private String warning;
    private int windSpeed;
    private String windDirection;
    private FlightStatus flight = FlightStatus.DISCONNECTED;
    private long flightAt;
    private float homeDistance = Float.NaN;
    private Battery battery;
    private int batteryPercent = -1;
    private Gimbal gimbal;
    private float gimbalPitch = Float.NaN;

    private final KeyListener speedListener = (oldValue, newValue) -> main.post(() -> {
        windSpeed = newValue instanceof Number ? ((Number) newValue).intValue() : 0;
        publish();
    });

    private final KeyListener directionListener = (oldValue, newValue) -> main.post(() -> {
        windDirection = newValue instanceof Enum ? ((Enum<?>) newValue).name() : null;
        publish();
    });

    Telemetry(Listener listener) {
        this.listener = listener;
    }

    float height() {
        return height;
    }

    FlightStatus flight() {
        return flight;
    }

    boolean batteryLow() {
        return batteryLow || batteryCritical;
    }

    /** -1 sin dato. */
    int batteryPercent() {
        return batteryPercent;
    }

    int controlSignal() {
        return controlSignal;
    }

    String gps() {
        return gps;
    }

    boolean compassError() {
        return compassError;
    }

    String windLevel() {
        return warning;
    }

    /** Grados; negativo hacia abajo. NaN sin dato. */
    float gimbalPitch() {
        return gimbalPitch;
    }

    /** Metros al punto de casa; NaN sin dato. */
    float homeDistance() {
        return homeDistance;
    }

    /** Milisegundos desde el último dato de vuelo. */
    long flightAge() {
        return flightAt == 0 ? Long.MAX_VALUE : SystemClock.elapsedRealtime() - flightAt;
    }

    void attach(Aircraft aircraft) {
        FlightController current = aircraft == null ? null : aircraft.getFlightController();
        if (current == null) {
            detach();
            return;
        }
        if (current == controller) {
            attachComponents(aircraft);
            return;
        }
        detach();
        controller = current;
        current.setStateCallback(this::onState);
        KeyManager keys = KeyManager.getInstance();
        if (keys != null) {
            keys.addListener(FlightControllerKey.create(FlightControllerKey.WIND_SPEED), speedListener);
            keys.addListener(FlightControllerKey.create(FlightControllerKey.WIND_DIRECTION), directionListener);
        }
        attachComponents(aircraft);
    }

    /** El enlace puede aparecer después que el controlador de vuelo. */
    private void attachComponents(Aircraft aircraft) {
        Battery newBattery = aircraft.getBattery();
        if (newBattery != null && newBattery != battery) {
            battery = newBattery;
            newBattery.setStateCallback(state -> main.post(() -> {
                if (battery == newBattery) {
                    batteryPercent = state.getChargeRemainingInPercent();
                }
            }));
        }
        Gimbal newGimbal = aircraft.getGimbal();
        if (newGimbal != null && newGimbal != gimbal) {
            gimbal = newGimbal;
            newGimbal.setStateCallback(state -> {
                float pitch = state.getAttitudeInDegrees().getPitch();
                main.post(() -> {
                    if (gimbal == newGimbal) {
                        gimbalPitch = pitch;
                    }
                });
            });
        }
        AirLink newLink = aircraft.getAirLink();
        if (newLink != null && newLink != airLink) {
            airLink = newLink;
            newLink.setUplinkSignalQualityCallback(quality -> main.post(() -> {
                if (airLink == newLink) {
                    controlSignal = quality;
                    publish();
                }
            }));
        }
    }

    void detach() {
        if (airLink != null) {
            airLink.setUplinkSignalQualityCallback(null);
            airLink = null;
        }
        if (battery != null) {
            battery.setStateCallback(null);
            battery = null;
        }
        if (gimbal != null) {
            gimbal.setStateCallback(null);
            gimbal = null;
        }
        batteryPercent = -1;
        gimbalPitch = Float.NaN;
        homeDistance = Float.NaN;
        flightAt = 0;
        controlSignal = Health.UNKNOWN;
        batteryLow = false;
        batteryCritical = false;
        gps = null;
        if (controller != null) {
            controller.setStateCallback(null);
            KeyManager keys = KeyManager.getInstance();
            if (keys != null) {
                keys.removeListener(speedListener);
                keys.removeListener(directionListener);
            }
            controller = null;
        }
        height = Float.NaN;
        heading = Float.NaN;
        compassError = false;
        warning = null;
        windSpeed = 0;
        windDirection = null;
        flight = FlightStatus.DISCONNECTED;
        publish();
    }

    private void onState(FlightControllerState state) {
        float newHeight = state.getAircraftLocation() == null
                ? Float.NaN : state.getAircraftLocation().getAltitude();
        FlightWindWarning level = state.getFlightWindWarning();
        FlightController source = controller;
        Compass compass = source == null ? null : source.getCompass();
        float newHeading = compass == null ? Float.NaN : compass.getHeading();
        boolean newError = compass != null && compass.hasError();
        FlightMode mode = state.getFlightMode();
        FlightStatus newFlight = new FlightStatus(true, state.isFlying(), state.areMotorsOn(),
                mode == FlightMode.AUTO_TAKEOFF,
                mode == FlightMode.AUTO_LANDING || mode == FlightMode.CONFIRM_LANDING,
                state.isGoingHome(), state.isLandingConfirmationNeeded(), state.isHomeLocationSet(),
                state.getGoHomeHeight(), state.getSatelliteCount());
        boolean low = state.isLowerThanBatteryWarningThreshold();
        boolean critical = state.isLowerThanSeriousBatteryWarningThreshold();
        GPSSignalLevel gpsLevel = state.getGPSSignalLevel();
        float newHomeDistance = Float.NaN;
        LocationCoordinate2D home = state.getHomeLocation();
        LocationCoordinate3D position = state.getAircraftLocation();
        if (state.isHomeLocationSet() && home != null && position != null
                && !Double.isNaN(position.getLatitude()) && !Double.isNaN(home.getLatitude())) {
            float[] meters = new float[1];
            Location.distanceBetween(home.getLatitude(), home.getLongitude(),
                    position.getLatitude(), position.getLongitude(), meters);
            newHomeDistance = meters[0];
        }
        float distanceFromHome = newHomeDistance;
        main.post(() -> {
            if (source != controller) {
                return;
            }
            height = newHeight;
            flightAt = SystemClock.elapsedRealtime();
            homeDistance = distanceFromHome;
            heading = newHeading;
            compassError = newError;
            warning = level == null ? null : level.name();
            flight = newFlight;
            batteryLow = low;
            batteryCritical = critical;
            gps = gpsLevel == null ? null : gpsLevel.name();
            publish();
        });
    }

    private void publish() {
        StringBuilder wind = new StringBuilder(Formats.windWarning(warning));
        // La velocidad y dirección solo se muestran si el drone las envía (p. ej. Matrice 300).
        if (windSpeed > 0) {
            wind.append(" · ").append(Formats.windSpeed(windSpeed));
            if (windDirection != null) {
                wind.append(' ').append(Formats.windDirection(windDirection));
            }
        }
        Health health = controller == null ? null
                : new Health(batteryLow, batteryCritical, gps, controlSignal);
        listener.onData(height, wind.toString(), warning, heading, compassError, flight, health);
    }
}
