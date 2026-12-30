package com.mydrone.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.hardware.usb.UsbManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import dji.sdk.products.Aircraft;
import dji.sdk.sdkmanager.DJISDKManager;

public class MainActivity extends AppCompatActivity {
    private static final int PERMISSION_REQUEST = 1;
    private static final long REFRESH_MS = 500;
    private static final String[] PERMISSIONS = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_PHONE_STATE,
    };

    static final int IMMERSIVE = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final PhotoSaver photoSaver = new PhotoSaver();
    private DroneConnection connection;
    private Telemetry telemetry;
    private FlightControls flightControls;
    private MessagePill messages;
    private LiveVideoView video;
    private View center;
    private View photo;
    private boolean connected;
    private boolean saving;
    private final TutorialFlow tutorialFlow = new TutorialFlow();
    private TutorialView tutorial;
    private boolean wasFlying;
    private FollowPanel follow;

    private final Runnable refreshVideo = new Runnable() {
        @Override
        public void run() {
            updateTutorial();
            boolean hasVideo = video.hasVideo();
            // Sin conexión, el centro explica qué falta; con conexión, solo mientras no haya video.
            center.setVisibility(connected && hasVideo ? View.GONE : View.VISIBLE);
            photo.setEnabled(hasVideo && !saving);
            photo.setAlpha(hasVideo && !saving ? 1f : 0.5f);
            main.postDelayed(this, REFRESH_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_main);
        video = findViewById(R.id.video);
        center = findViewById(R.id.center);
        photo = findViewById(R.id.photo);
        photo.setOnClickListener(v -> takePhoto());
        findViewById(R.id.status).setOnClickListener(v -> requestPermissionsOrRegister());

        messages = new MessagePill(findViewById(R.id.message));
        flightControls = new FlightControls(this, messages);
        tutorial = new TutorialView(this);
        telemetry = new Telemetry(this::showData);
        follow = new FollowPanel(this, video, telemetry, messages);
        flightControls.setBeforeCommand(follow::interrupt);
        connection = DroneConnection.get();
        requestPermissionsOrRegister();
        forwardUsbAttach(getIntent());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(IMMERSIVE);
        }
    }

    private void showData(float meters, String wind, String windLevel, float degrees, boolean compassError,
                          FlightStatus flight, Health health) {
        ((TextView) findViewById(R.id.height)).setText(Formats.height(meters));
        ((TextView) findViewById(R.id.wind)).setText(wind);
        ((TextView) findViewById(R.id.compass)).setText(
                compassError ? getString(R.string.no_value) : Formats.heading(degrees));

        String windColor = "LEVEL_2".equals(windLevel) ? "#F2DC2626"
                : "LEVEL_1".equals(windLevel) ? "#F2D97706" : null;
        highlight(R.id.wind_card, R.id.wind_label, windColor);
        highlight(R.id.compass_card, R.id.compass_label, compassError ? "#F2DC2626" : null);
        findViewById(R.id.compass_error).setVisibility(compassError ? View.VISIBLE : View.GONE);

        if (flight.connected) {
            wasFlying = flight.flying;
        }
        flightControls.update(flight, health);
    }

    private void highlight(int cardId, int labelId, String color) {
        View card = findViewById(cardId);
        card.setBackgroundTintList(color == null ? null : ColorStateList.valueOf(Color.parseColor(color)));
        card.setBackgroundTintMode(PorterDuff.Mode.SRC);
        if (color == null) {
            card.setBackgroundResource(R.drawable.bg_card);
        }
        ((TextView) findViewById(labelId)).setTextColor(Color.parseColor(color == null ? "#9CA3AF" : "#FFFFFF"));
    }

    @Override
    protected void onStart() {
        super.onStart();
        connection.setListener(this::refreshConnection);
        refreshConnection();
        main.post(refreshVideo);
    }

    @Override
    protected void onResume() {
        super.onResume();
        follow.resume();
    }

    @Override
    protected void onPause() {
        follow.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        follow.destroy();
        super.onDestroy();
    }

    @Override
    protected void onStop() {
        main.removeCallbacks(refreshVideo);
        connection.setListener(null);
        video.stop();
        telemetry.detach();
        flightControls.dismiss();
        super.onStop();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        forwardUsbAttach(intent);
    }

    /** Avisa al SDK de que se conectó el control por USB. */
    private void forwardUsbAttach(Intent intent) {
        if (intent != null && UsbManager.ACTION_USB_ACCESSORY_ATTACHED.equals(intent.getAction())) {
            sendBroadcast(new Intent(DJISDKManager.USB_ACCESSORY_ATTACHED));
        }
    }

    private boolean hasPermissions() {
        for (String permission : PERMISSIONS) {
            if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void requestPermissionsOrRegister() {
        if (hasPermissions()) {
            connection.register(this);
        } else {
            requestPermissions(PERMISSIONS, PERMISSION_REQUEST);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (hasPermissions()) {
            connection.register(this);
        }
        refreshConnection();
    }

    private void refreshConnection() {
        Aircraft aircraft = connection.aircraft();
        connected = aircraft != null && aircraft.isConnected();
        if (connected) {
            video.start();
            telemetry.attach(aircraft);
        } else {
            video.stop();
            telemetry.detach();
        }

        int dataVisibility = connected ? View.VISIBLE : View.GONE;
        findViewById(R.id.data_left).setVisibility(dataVisibility);
        findViewById(R.id.data_right).setVisibility(dataVisibility);
        photo.setVisibility(dataVisibility);

        if (!hasPermissions()) {
            showStatus(getString(R.string.status_permissions), "#FBBF24",
                    R.drawable.ic_lock_large, R.string.center_permissions);
        } else if (connection.state() == DroneConnection.State.FAILED) {
            showStatus(getString(R.string.status_register_failed, connection.error()), "#F87171",
                    R.drawable.ic_warning_large, R.string.center_register_failed);
        } else if (connection.state() != DroneConnection.State.REGISTERED) {
            showStatus(getString(R.string.status_registering), "#FBBF24",
                    R.drawable.ic_refresh_large, R.string.center_registering);
        } else if (connected) {
            String model = aircraft.getModel() == null ? "drone" : aircraft.getModel().getDisplayName();
            showStatus(getString(R.string.status_connected, model), "#34D399",
                    R.drawable.ic_refresh_large, R.string.waiting_video);
        } else if (aircraft != null && aircraft.getRemoteController() != null
                && aircraft.getRemoteController().isConnected()) {
            showStatus(getString(R.string.status_only_rc), "#FBBF24",
                    R.drawable.ic_refresh_large, R.string.waiting_video);
        } else {
            showStatus(getString(R.string.status_disconnected), "#9CA3AF",
                    R.drawable.ic_no_signal_large, R.string.center_disconnected);
        }
    }

    /** El tutorial solo aparece cuando la app ya puede detectar el control y el drone. */
    private void updateTutorial() {
        if (connection.state() != DroneConnection.State.REGISTERED) {
            tutorial.hide();
            return;
        }
        Aircraft aircraft = connection.aircraft();
        boolean drone = aircraft != null && aircraft.isConnected();
        boolean control = aircraft != null && aircraft.getRemoteController() != null
                && aircraft.getRemoteController().isConnected();
        // Por si el SDK no avisó del cambio.
        if (drone != connected) {
            refreshConnection();
        }
        String model = drone && aircraft.getModel() != null ? aircraft.getModel().getDisplayName() : "drone";
        tutorial.show(tutorialFlow.update(control, drone, wasFlying, SystemClock.elapsedRealtime()), model);
    }

    private void showStatus(String text, String dotColor, int icon, int centerText) {
        ((TextView) findViewById(R.id.status_text)).setText(text);
        findViewById(R.id.status_dot).setBackgroundTintList(ColorStateList.valueOf(Color.parseColor(dotColor)));
        ((ImageView) findViewById(R.id.center_icon)).setImageResource(icon);
        ((TextView) findViewById(R.id.center_text)).setText(centerText);
    }

    private void takePhoto() {
        if (!video.hasVideo()) {
            return;
        }
        Bitmap frame = video.getBitmap(video.videoWidth(), video.videoHeight());
        if (frame == null) {
            showResult(false);
            return;
        }
        saving = true;
        photo.setEnabled(false);
        photoSaver.save(this, frame, saved -> {
            saving = false;
            showResult(saved);
        });
    }

    private void showResult(boolean saved) {
        messages.show(saved ? R.drawable.ic_check_small : R.drawable.ic_error_small,
                getString(saved ? R.string.photo_saved : R.string.photo_failed));
    }
}
