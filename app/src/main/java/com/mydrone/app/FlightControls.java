package com.mydrone.app;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;

import java.util.function.BiConsumer;
import java.util.function.Predicate;

import dji.common.util.CommonCallbacks;
import dji.sdk.flightcontroller.FlightController;
import dji.sdk.products.Aircraft;

/**
 * Botones de vuelo y ventanas de confirmación y alerta. No usa Virtual Stick,
 * así que las palancas del control remoto siguen manejando el drone.
 */
final class FlightControls {
    private final Activity activity;
    private final MessagePill messages;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AlertPolicy alerts = new AlertPolicy();
    private final View takeOff;
    private final View land;
    private final View home;
    private final View stop;
    private final View confirmLanding;
    private FlightStatus status = FlightStatus.DISCONNECTED;
    private CardDialog dialog;
    private Runnable beforeCommand = () -> { };

    FlightControls(Activity activity, MessagePill messages) {
        this.activity = activity;
        this.messages = messages;
        takeOff = activity.findViewById(R.id.take_off);
        land = activity.findViewById(R.id.land);
        home = activity.findViewById(R.id.go_home);
        stop = activity.findViewById(R.id.stop);
        confirmLanding = activity.findViewById(R.id.confirm_landing);

        takeOff.setOnClickListener(v -> askTakeOff());
        home.setOnClickListener(v -> askGoHome());
        // Aterrizar, detener y confirmar no piden ventana: deben actuar de inmediato.
        land.setOnClickListener(v -> land());
        confirmLanding.setOnClickListener(v ->
                run(FlightStatus::canConfirmLanding, FlightController::confirmLanding));
        stop.setOnClickListener(v -> {
            if (status.goingHome) {
                run(FlightStatus::canStop, FlightController::cancelGoHome);
            } else if (status.landing) {
                run(FlightStatus::canStop, FlightController::cancelLanding);
            } else {
                run(FlightStatus::canStop, FlightController::cancelTakeoff);
            }
        });
        update(status, null);
    }

    /** Para soltar el seguimiento antes de dar otra orden. */
    void setBeforeCommand(Runnable action) {
        beforeCommand = action;
    }

    void update(FlightStatus newStatus, Health health) {
        boolean confirmationStarted = newStatus.canConfirmLanding() && !status.canConfirmLanding();
        status = newStatus;
        show(takeOff, status.canTakeOff());
        show(land, status.canLand());
        show(home, status.canGoHome());
        show(stop, status.canStop());
        show(confirmLanding, status.canConfirmLanding());
        // Ninguna ventana debe tapar la confirmación del aterrizaje.
        if (!status.connected || confirmationStarted) {
            dismiss();
        }
        AlertPolicy.Alert alert = alerts.next(health, status.flying, SystemClock.elapsedRealtime());
        if (alert != null) {
            showAlert(alert);
        }
    }

    void dismiss() {
        if (dialog != null) {
            dialog.dismiss();
            dialog = null;
        }
    }

    private static void show(View view, boolean visible) {
        view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void askTakeOff() {
        CardDialog card = card(R.drawable.ic_takeoff, CardDialog.GREEN, R.string.take_off_title,
                activity.getString(R.string.take_off_message, status.satellites), R.string.cancel)
                .accept(R.string.take_off, CardDialog.GREEN,
                        () -> run(FlightStatus::canTakeOff, FlightController::startTakeoff));
        if (status.homeSet) {
            card.chip(R.string.home_set, "#D1FAE5", "#065F46");
        } else {
            card.chip(R.string.home_not_set, "#FEE2E2", "#991B1B");
        }
        dialog = card.show();
    }

    private void askGoHome() {
        dialog = card(R.drawable.ic_home, CardDialog.BLUE, R.string.go_home_title,
                activity.getString(R.string.go_home_message, status.goHomeHeight), R.string.cancel)
                .accept(R.string.go_home, CardDialog.BLUE, this::goHome)
                .show();
    }

    private void showAlert(AlertPolicy.Alert alert) {
        CardDialog card;
        switch (alert) {
            case BATTERY_CRITICAL:
                card = card(R.drawable.ic_warning, CardDialog.RED, R.string.battery_critical_title,
                        activity.getString(R.string.battery_critical_message), R.string.close);
                if (status.canLand()) {
                    card.accept(R.string.land, CardDialog.RED, this::land);
                }
                break;
            case BATTERY_LOW:
                card = card(R.drawable.ic_warning, CardDialog.ORANGE, R.string.battery_low_title,
                        activity.getString(R.string.battery_low_message),
                        status.flying ? R.string.keep_flying : R.string.close);
                if (status.canGoHome()) {
                    card.accept(R.string.go_home, CardDialog.ORANGE, this::goHome);
                }
                break;
            case CONTROL_WEAK:
                card = card(R.drawable.ic_no_signal, CardDialog.ORANGE, R.string.control_weak_title,
                        activity.getString(R.string.control_weak_message), R.string.keep_flying);
                if (status.canGoHome()) {
                    card.accept(R.string.go_home, CardDialog.ORANGE, this::goHome);
                }
                break;
            default:
                card = card(R.drawable.ic_warning, CardDialog.ORANGE, R.string.gps_weak_title,
                        activity.getString(R.string.gps_weak_message), R.string.keep_flying);
                if (status.canLand()) {
                    card.accept(R.string.land, CardDialog.ORANGE, this::land);
                }
                break;
        }
        dialog = card.show();
    }

    private CardDialog card(int icon, int color, int title, String message, int dismissText) {
        dismiss();
        return new CardDialog(activity, icon, color, activity.getString(title), message, dismissText);
    }

    private void land() {
        run(FlightStatus::canLand, FlightController::startLanding);
    }

    private void goHome() {
        run(FlightStatus::canGoHome, FlightController::startGoHome);
    }

    private void run(Predicate<FlightStatus> allowed,
                     BiConsumer<FlightController, CommonCallbacks.CompletionCallback> command) {
        // El estado pudo cambiar desde que se tocó el botón.
        Aircraft aircraft = DroneConnection.get().aircraft();
        FlightController controller = aircraft == null ? null : aircraft.getFlightController();
        if (controller == null || !allowed.test(status)) {
            messages.show(R.drawable.ic_warning_small, activity.getString(R.string.action_unavailable));
            return;
        }
        beforeCommand.run();
        command.accept(controller, error -> main.post(() -> {
            if (error == null) {
                messages.show(R.drawable.ic_check_small, activity.getString(R.string.command_sent));
            } else {
                messages.show(R.drawable.ic_error_small,
                        activity.getString(R.string.command_failed, error.getDescription()));
            }
        }));
    }
}
