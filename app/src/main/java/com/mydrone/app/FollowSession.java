package com.mydrone.app;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.function.Consumer;

import dji.common.flightcontroller.virtualstick.FlightControlData;
import dji.common.flightcontroller.virtualstick.FlightCoordinateSystem;
import dji.common.flightcontroller.virtualstick.RollPitchControlMode;
import dji.common.flightcontroller.virtualstick.VerticalControlMode;
import dji.common.flightcontroller.virtualstick.YawControlMode;
import dji.common.remotecontroller.HardwareState;
import dji.common.Stick;
import dji.keysdk.KeyManager;
import dji.keysdk.RemoteControllerKey;
import dji.keysdk.callback.KeyListener;
import dji.sdk.flightcontroller.FlightController;
import dji.sdk.products.Aircraft;
import dji.sdk.remotecontroller.RemoteController;

/**
 * Manda el drone por Virtual Stick. Mientras está activo el drone no obedece las palancas,
 * así que también las vigila para soltar el control en cuanto alguien las mueva.
 */
final class FollowSession {
    private final Handler main = new Handler(Looper.getMainLooper());
    private RemoteController remote;
    private FlightController controller;
    private final StickWatch sticks = new StickWatch();
    private boolean listeningKeys;
    private final KeyListener leftListener = (oldValue, value) -> {
        if (value instanceof Stick) {
            left((Stick) value);
        }
    };
    private final KeyListener rightListener = (oldValue, value) -> {
        if (value instanceof Stick) {
            right((Stick) value);
        }
    };
    private final KeyListener pauseListener = (oldValue, value) -> {
        if (value instanceof HardwareState.Button) {
            sticks.pauseButton(((HardwareState.Button) value).isClicked(), SystemClock.elapsedRealtime());
        }
    };
    private final KeyListener goHomeListener = (oldValue, value) -> {
        if (value instanceof HardwareState.Button) {
            sticks.goHomeButton(((HardwareState.Button) value).isClicked(), SystemClock.elapsedRealtime());
        }
    };
    private boolean active;
    private boolean enabled;
    private long enabledAt;
    private int failures;
    private float altitude;

    void attach(Aircraft aircraft) {
        RemoteController newRemote = aircraft.getRemoteController();
        if (newRemote != null && newRemote != remote) {
            remote = newRemote;
            sticks.reset();
            newRemote.setHardwareStateCallback(this::onRemote);
            listenKeys();
        }
        // Si el control se desconecta hay que volver a comprobar las palancas.
        if (remote != null && !remote.isConnected()) {
            sticks.reset();
        }
        FlightController newController = aircraft.getFlightController();
        if (newController != null && newController != controller) {
            stop();
            controller = newController;
            // Por si la app se cerró con el control tomado.
            disable(newController, 2);
        }
    }

    void detach() {
        stop();
        if (remote != null) {
            remote.setHardwareStateCallback(null);
            remote = null;
        }
        KeyManager keys = KeyManager.getInstance();
        if (listeningKeys && keys != null) {
            keys.removeListener(leftListener);
            keys.removeListener(rightListener);
            keys.removeListener(pauseListener);
            keys.removeListener(goHomeListener);
            listeningKeys = false;
        }
        controller = null;
        sticks.reset();
    }

    /** Segunda vía de lectura: según el drone, puede llegar por una, por otra o por las dos. */
    private void listenKeys() {
        KeyManager keys = KeyManager.getInstance();
        if (listeningKeys || keys == null) {
            return;
        }
        keys.addListener(RemoteControllerKey.create(RemoteControllerKey.LEFT_STICK_VALUE), leftListener);
        keys.addListener(RemoteControllerKey.create(RemoteControllerKey.RIGHT_STICK_VALUE), rightListener);
        keys.addListener(RemoteControllerKey.create(RemoteControllerKey.PAUSE_BUTTON), pauseListener);
        keys.addListener(RemoteControllerKey.create(RemoteControllerKey.GO_HOME_BUTTON), goHomeListener);
        listeningKeys = true;
    }

    private void left(Stick stick) {
        sticks.left(stick.getHorizontalPosition(), stick.getVerticalPosition(), SystemClock.elapsedRealtime());
    }

    private void right(Stick stick) {
        sticks.right(stick.getHorizontalPosition(), stick.getVerticalPosition(), SystemClock.elapsedRealtime());
    }

    private void onRemote(HardwareState state) {
        long now = SystemClock.elapsedRealtime();
        if (state.getLeftStick() != null) {
            left(state.getLeftStick());
        }
        if (state.getRightStick() != null) {
            right(state.getRightStick());
        }
        if (state.getPauseButton() != null) {
            sticks.pauseButton(state.getPauseButton().isClicked(), now);
        }
        if (state.getGoHomeButton() != null) {
            sticks.goHomeButton(state.getGoHomeButton().isClicked(), now);
        }
    }

    /** Se ha comprobado que la app ve las palancas. */
    boolean sticksKnown() {
        return remote != null && remote.isConnected() && sticks.verified();
    }

    boolean sticksMoved() {
        return sticks.moved(SystemClock.elapsedRealtime());
    }

    /** Para la pantalla de pruebas. */
    String sticksDescription() {
        return sticks.describe();
    }

    boolean active() {
        return active;
    }

    /** altitude: metros sobre el despegue que se mantendrán. */
    void start(float altitude, Consumer<String> onError) {
        FlightController current = controller;
        if (current == null || active) {
            return;
        }
        this.altitude = altitude;
        active = true;
        enabled = false;
        failures = 0;
        current.setRollPitchControlMode(RollPitchControlMode.VELOCITY);
        current.setYawControlMode(YawControlMode.ANGULAR_VELOCITY);
        current.setVerticalControlMode(VerticalControlMode.POSITION);
        current.setRollPitchCoordinateSystem(FlightCoordinateSystem.BODY);
        current.setVirtualStickAdvancedModeEnabled(true);
        current.setVirtualStickModeEnabled(true, error -> main.post(() -> {
            if (!active) {
                // Se canceló mientras el drone respondía.
                disable(current, 3);
            } else if (error != null) {
                active = false;
                onError.accept(error.getDescription());
            } else {
                enabled = true;
                enabledAt = SystemClock.elapsedRealtime();
            }
        }));
    }

    /** turn en grados por segundo, forward en metros por segundo. Llamar unas 10 veces por segundo. */
    void send(float turn, float forward) {
        if (!enabled || controller == null) {
            return;
        }
        // En coordenadas del drone con velocidad, "roll" es adelante y "pitch" es de lado.
        controller.sendVirtualStickFlightControlData(new FlightControlData(0, forward, turn, altitude),
                error -> main.post(() -> failures = error == null ? 0 : failures + 1));
    }

    /** El drone no está aceptando las órdenes. */
    boolean rejected() {
        return enabled && (failures >= 5 || (SystemClock.elapsedRealtime() - enabledAt > 1000
                && !controller.isVirtualStickControlModeAvailable()));
    }

    /** Frena y devuelve el control: el drone queda quieto en el aire. */
    void stop() {
        if (!active) {
            return;
        }
        send(0, 0);
        active = false;
        enabled = false;
        if (controller != null) {
            disable(controller, 3);
        }
    }

    private void disable(FlightController target, int attempts) {
        target.setVirtualStickModeEnabled(false, error -> {
            if (error != null && attempts > 1) {
                main.postDelayed(() -> {
                    if (!active) {
                        disable(target, attempts - 1);
                    }
                }, 300);
            }
        });
    }
}
