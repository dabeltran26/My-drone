package com.mydrone.app;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dji.common.flightcontroller.simulator.InitializationData;
import dji.common.model.LocationCoordinate2D;
import dji.sdk.flightcontroller.FlightController;
import dji.sdk.flightcontroller.Simulator;
import dji.sdk.products.Aircraft;

/** Detección, elección del objetivo y seguimiento: une el video, las reglas y el vuelo. */
final class FollowPanel {
    private static final long TICK_MS = 100;
    private static final long NOTICE_MS = 6000;
    private static final long TARGET_FRESH_MS = 300;

    private enum Mode {OFF, PEOPLE, CARS}

    private final Activity activity;
    private final LiveVideoView video;
    private final Telemetry telemetry;
    private final MessagePill messages;
    private final TargetOverlayView overlay;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final TargetTracker tracker = new TargetTracker();
    private final FollowSession session = new FollowSession();
    /** Solo se usa en el hilo de detección. */
    private ObjectFinder finder;

    private Mode mode = Mode.OFF;
    private int speed = 1;
    private boolean detecting;
    private boolean running;
    private long detectionAt;
    private FollowController follower;
    private boolean turnOnly;
    private String notice;
    private long noticeUntil;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            step();
            main.postDelayed(this, TICK_MS);
        }
    };

    FollowPanel(Activity activity, LiveVideoView video, Telemetry telemetry, MessagePill messages) {
        this.activity = activity;
        this.video = video;
        this.telemetry = telemetry;
        this.messages = messages;
        overlay = activity.findViewById(R.id.overlay);
        overlay.setOnSelect(id -> {
            // Para cambiar de objetivo primero hay que terminar el seguimiento.
            if (!session.active()) {
                tracker.select(id);
                noticeUntil = 0;
            }
        });
        click(R.id.detect_people, () -> setMode(Mode.PEOPLE));
        click(R.id.detect_cars, () -> setMode(Mode.CARS));
        click(R.id.speed1, () -> speed = 1);
        click(R.id.speed2, () -> speed = 2);
        click(R.id.speed3, () -> speed = 3);
        click(R.id.follow_start, this::startFollowing);
        click(R.id.follow_stop, () -> stopFollowing(activity.getString(R.string.follow_ended)));
        click(R.id.simulator, this::toggleSimulator);
    }

    private void click(int id, Runnable action) {
        activity.findViewById(id).setOnClickListener(v -> action.run());
    }

    void resume() {
        running = true;
        main.removeCallbacks(tick);
        main.post(tick);
    }

    /** La app deja de estar al frente: nunca se sigue a ciegas. */
    void pause() {
        stopFollowing(activity.getString(R.string.follow_background));
        running = false;
        main.removeCallbacks(tick);
    }

    void destroy() {
        worker.execute(() -> {
            if (finder != null) {
                finder.close();
            }
        });
        worker.shutdown();
    }

    /** Antes de cualquier otra orden de vuelo. */
    void interrupt() {
        stopFollowing(activity.getString(R.string.follow_other_command));
    }

    private void setMode(Mode chosen) {
        if (session.active()) {
            return;
        }
        mode = mode == chosen ? Mode.OFF : chosen;
        tracker.clear();
        overlay.clear();
        noticeUntil = 0;
    }

    private void step() {
        Aircraft aircraft = DroneConnection.get().aircraft();
        boolean connected = aircraft != null && aircraft.isConnected();
        if (connected) {
            telemetry.attach(aircraft);
            session.attach(aircraft);
        } else {
            stopFollowing(activity.getString(R.string.follow_disconnected));
            session.detach();
            tracker.clear();
            overlay.clear();
        }
        detect();

        long now = SystemClock.elapsedRealtime();
        FollowRules.State state = state(now);
        if (session.active()) {
            FollowRules.Block block = FollowRules.stopReason(state);
            if (block == null && session.rejected()) {
                block = FollowRules.Block.NOT_ACCEPTED;
            }
            if (block != null) {
                stopFollowing(reason(block));
            } else {
                TargetTracker.Track target = tracker.selected();
                FollowMath.Position position =
                        target != null && now - target.seenAt <= TARGET_FRESH_MS ? locate(target) : null;
                float turn = follower.turn(position);
                float forward = follower.forward(position);
                session.send(turn, forward);
                banner(turnOnly ? activity.getString(R.string.follow_turning, Math.round(turn))
                        : activity.getString(R.string.follow_active,
                        position == null || Float.isNaN(position.distance)
                                ? "?" : String.valueOf(Math.round(position.distance)),
                        Math.round(follower.followDistance()), Math.round(forward), Math.round(turn)));
            }
        }
        refresh(state, connected, now);
    }

    private void detect() {
        if (!running || mode == Mode.OFF || detecting || !video.hasVideo() || video.getWidth() == 0) {
            return;
        }
        Bitmap frame = video.getBitmap(640, 640 * video.videoHeight() / video.videoWidth());
        if (frame == null) {
            return;
        }
        detecting = true;
        long capturedAt = SystemClock.elapsedRealtime();
        Mode asked = mode;
        worker.execute(() -> {
            List<Detection> found = null;
            try {
                if (finder == null) {
                    finder = new ObjectFinder(activity.getApplicationContext());
                }
                found = finder.find(frame);
            } catch (Throwable error) {
                Log.e("MyDrone", "Detector", error);
            }
            frame.recycle();
            List<Detection> result = found;
            main.post(() -> onDetections(asked, capturedAt, result));
        });
    }

    private void onDetections(Mode asked, long capturedAt, List<Detection> found) {
        detecting = false;
        if (found == null) {
            setMode(mode);
            messages.show(R.drawable.ic_error_small, activity.getString(R.string.detector_failed));
            return;
        }
        if (asked != mode) {
            return;
        }
        List<Detection> wanted = new ArrayList<>();
        for (Detection detection : found) {
            if (detection.person == (mode == Mode.PEOPLE)) {
                wanted.add(detection);
            }
        }
        detectionAt = capturedAt;
        tracker.update(wanted, capturedAt);
        TargetTracker.Track selected = tracker.selected();
        overlay.show(tracker.visible(capturedAt), selected == null ? -1 : selected.id, video);
        // Sin esperar al siguiente ciclo, para no acumular retraso (como mucho 10 por segundo).
        main.postDelayed(this::detect, Math.max(0, TICK_MS - (SystemClock.elapsedRealtime() - capturedAt)));
    }

    private FollowMath.Position locate(TargetTracker.Track target) {
        float pitch = telemetry.gimbalPitch();
        // Mirando casi en vertical el giro se vuelve errático.
        if (!(pitch <= 0 && pitch >= -75)) {
            return null;
        }
        return FollowMath.locate(target.detection, pitch, telemetry.height());
    }

    private FollowRules.State state(long now) {
        FollowRules.State s = new FollowRules.State();
        FlightStatus flight = telemetry.flight();
        s.flying = flight.flying;
        s.busy = flight.takingOff || flight.landing || flight.goingHome;
        TargetTracker.Track target = tracker.selected();
        s.hasTarget = target != null;
        s.targetLost = tracker.lost();
        s.height = telemetry.height();
        s.advancing = session.active() && !turnOnly;
        s.batteryLow = telemetry.batteryLow();
        s.batteryPercent = telemetry.batteryPercent();
        s.controlSignal = telemetry.controlSignal();
        s.gps = telemetry.gps();
        s.compassError = telemetry.compassError();
        s.wind = telemetry.windLevel();
        s.sticksKnown = session.sticksKnown();
        s.sticksMoved = session.sticksMoved();
        s.videoAgeMs = video.hasVideo() ? video.frameAge() : Long.MAX_VALUE;
        s.detectionAgeMs = detectionAt == 0 ? Long.MAX_VALUE : now - detectionAt;
        s.flightDataAgeMs = telemetry.flightAge();
        s.homeSet = flight.homeSet;
        s.homeDistance = telemetry.homeDistance();
        FollowMath.Position position = target == null ? null : locate(target);
        s.targetDistance = position == null ? Float.NaN : position.distance;
        return s;
    }

    private void startFollowing() {
        FollowRules.State state = state(SystemClock.elapsedRealtime());
        FollowRules.Block block = FollowRules.startBlock(state);
        if (block != null) {
            messages.show(R.drawable.ic_warning_small,
                    activity.getString(R.string.follow_needs, reason(block)));
            return;
        }
        turnOnly = !FollowRules.canAdvance(state.height);
        // Con velocidad 0 nunca avanza.
        follower = turnOnly ? new FollowController(0, FollowController.MIN_DISTANCE)
                : new FollowController(speed, state.targetDistance);
        noticeUntil = 0;
        session.start(state.height, error -> {
            notice = activity.getString(R.string.command_failed, error);
            noticeUntil = SystemClock.elapsedRealtime() + NOTICE_MS;
        });
    }

    private void stopFollowing(String why) {
        if (!session.active()) {
            return;
        }
        session.stop();
        tracker.clear();
        notice = activity.getString(R.string.follow_stopped, why);
        noticeUntil = SystemClock.elapsedRealtime() + NOTICE_MS;
    }

    private void refresh(FollowRules.State state, boolean connected, long now) {
        boolean following = session.active();
        boolean selected = tracker.selected() != null;
        show(R.id.follow_panel, connected);
        show(R.id.speeds, mode != Mode.OFF);
        chip(R.id.detect_people, mode == Mode.PEOPLE);
        chip(R.id.detect_cars, mode == Mode.CARS);
        chip(R.id.speed1, speed == 1);
        chip(R.id.speed2, speed == 2);
        chip(R.id.speed3, speed == 3);
        show(R.id.follow_stop, following);
        show(R.id.follow_start, !following && selected && state.flying);

        boolean simulating = simulating();
        show(R.id.simulator, BuildConfig.DEBUG);
        chip(R.id.simulator, simulating);
        show(R.id.stick_debug, BuildConfig.DEBUG);
        ((TextView) activity.findViewById(R.id.stick_debug)).setText(session.sticksDescription()
                + "\nCasa: " + (telemetry.flight().homeSet ? "fijada, a " + Math.round(telemetry.homeDistance()) + " m" : "sin fijar")
                + " · satélites " + telemetry.flight().satellites + " · " + telemetry.gps());

        if (following) {
            return;
        }
        if (now < noticeUntil) {
            banner(notice);
        } else if (selected) {
            FollowRules.Block block = FollowRules.startBlock(state);
            activity.findViewById(R.id.follow_start).setAlpha(block == null ? 1f : 0.5f);
            banner(block == null ? activity.getString(FollowRules.canAdvance(state.height)
                    ? R.string.follow_ready : R.string.follow_ready_turning)
                    : activity.getString(R.string.follow_needs, reason(block)));
        } else if (tracker.lost()) {
            banner(activity.getString(R.string.reason_target_lost));
        } else if (simulating) {
            banner(activity.getString(R.string.simulator_active));
        } else {
            banner(null);
        }
    }

    private void banner(String text) {
        TextView banner = activity.findViewById(R.id.follow_banner);
        banner.setVisibility(text == null ? View.GONE : View.VISIBLE);
        banner.setText(text);
    }

    private void show(int id, boolean visible) {
        activity.findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void chip(int id, boolean on) {
        activity.findViewById(id).setBackgroundTintList(
                ColorStateList.valueOf(Color.parseColor(on ? "#2563EB" : "#D10B1220")));
    }

    private String reason(FollowRules.Block block) {
        int id = activity.getResources().getIdentifier("reason_" + block.name().toLowerCase(java.util.Locale.ROOT),
                "string", activity.getPackageName());
        return activity.getString(id);
    }

    private Simulator simulator() {
        Aircraft aircraft = DroneConnection.get().aircraft();
        FlightController controller = aircraft == null ? null : aircraft.getFlightController();
        return controller == null ? null : controller.getSimulator();
    }

    private boolean simulating() {
        Simulator simulator = simulator();
        return BuildConfig.DEBUG && simulator != null && simulator.isSimulatorActive();
    }

    /** Solo en la versión de pruebas: vuelo simulado, con las hélices quitadas. */
    private void toggleSimulator() {
        Simulator simulator = simulator();
        if (simulator == null || telemetry.flight().motorsOn && !simulator.isSimulatorActive()) {
            messages.show(R.drawable.ic_warning_small, activity.getString(R.string.action_unavailable));
            return;
        }
        stopFollowing(activity.getString(R.string.follow_other_command));
        if (simulator.isSimulatorActive()) {
            simulator.stop(this::showCommand);
        } else {
            simulator.start(InitializationData.createInstance(
                    new LocationCoordinate2D(22.5429, 113.9577), 10, 10), this::showCommand);
        }
    }

    private void showCommand(dji.common.error.DJIError error) {
        main.post(() -> messages.show(error == null ? R.drawable.ic_check_small : R.drawable.ic_error_small,
                error == null ? activity.getString(R.string.command_sent)
                        : activity.getString(R.string.command_failed, error.getDescription())));
    }
}
