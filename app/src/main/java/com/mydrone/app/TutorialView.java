package com.mydrone.app;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

/** Pantallas de inicio que explican cómo conectar el control y el drone. */
final class TutorialView {
    private static final String GREEN = "#43936C";
    private static final String BLUE = "#2563EB";
    private static final String GRAY = "#374151";

    private final Activity activity;
    private TutorialFlow.Screen shown;

    TutorialView(Activity activity) {
        this.activity = activity;
    }

    void hide() {
        activity.findViewById(R.id.tutorial).setVisibility(View.GONE);
        shown = null;
    }

    void show(TutorialFlow.Screen screen, String model) {
        if (screen == TutorialFlow.Screen.DONE) {
            hide();
            return;
        }
        if (screen == shown) {
            return;
        }
        shown = screen;
        activity.findViewById(R.id.tutorial).setVisibility(View.VISIBLE);

        boolean remoteArt = screen == TutorialFlow.Screen.NO_CONTROL || screen == TutorialFlow.Screen.CONTROL_FOUND;
        ((ImageView) activity.findViewById(R.id.tutorial_art))
                .setImageResource(remoteArt ? R.drawable.art_remote : R.drawable.art_drone);
        visible(R.id.tutorial_power, remoteArt);
        visible(R.id.tutorial_phone, remoteArt);
        visible(R.id.tutorial_button_hint, !remoteArt);

        boolean controlDone = screen != TutorialFlow.Screen.NO_CONTROL;
        boolean droneDone = screen == TutorialFlow.Screen.DRONE_FOUND;
        step(R.id.tutorial_badge1, R.id.tutorial_name1, "1", R.string.tutorial_control, controlDone, true);
        step(R.id.tutorial_badge2, R.id.tutorial_name2, "2", R.string.tutorial_drone, droneDone, controlDone);

        boolean instructions = screen == TutorialFlow.Screen.NO_CONTROL || screen == TutorialFlow.Screen.NO_DRONE;
        visible(R.id.tutorial_instructions, instructions);
        visible(R.id.tutorial_success, !instructions);

        switch (screen) {
            case NO_CONTROL:
                instructions(R.string.tutorial_control_title, R.string.tutorial_control_1,
                        R.string.tutorial_control_2, R.string.tutorial_control_3, R.string.tutorial_control_4);
                status(activity.getString(R.string.tutorial_searching), "#FBBF24");
                break;
            case NO_DRONE:
                instructions(R.string.tutorial_drone_title, R.string.tutorial_drone_1,
                        R.string.tutorial_drone_2, R.string.tutorial_drone_3, R.string.tutorial_drone_4);
                status(activity.getString(R.string.status_only_rc), "#FBBF24");
                break;
            case CONTROL_FOUND:
                success(R.string.tutorial_control_found, R.string.tutorial_control_next);
                status(activity.getString(R.string.tutorial_control_connected), "#34D399");
                break;
            default:
                success(R.string.tutorial_ready, R.string.tutorial_opening);
                status(activity.getString(R.string.status_connected, model), "#34D399");
                break;
        }
    }

    private void step(int badgeId, int nameId, String number, int name, boolean done, boolean active) {
        TextView badge = activity.findViewById(badgeId);
        badge.setText(done ? "✓" : number);
        badge.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor(done ? GREEN : active ? BLUE : GRAY)));
        TextView label = activity.findViewById(nameId);
        label.setText(name);
        label.setTextColor(Color.parseColor(done || active ? "#FFFFFF" : "#9CA3AF"));
    }

    private void instructions(int title, int... steps) {
        text(R.id.tutorial_title, title);
        int[] ids = {R.id.tutorial_step1, R.id.tutorial_step2, R.id.tutorial_step3, R.id.tutorial_step4};
        for (int i = 0; i < ids.length; i++) {
            text(ids[i], steps[i]);
        }
    }

    private void success(int title, int message) {
        text(R.id.tutorial_success_title, title);
        text(R.id.tutorial_success_text, message);
    }

    private void status(String text, String color) {
        ((TextView) activity.findViewById(R.id.tutorial_status)).setText(text);
        activity.findViewById(R.id.tutorial_dot)
                .setBackgroundTintList(ColorStateList.valueOf(Color.parseColor(color)));
    }

    private void text(int id, int value) {
        ((TextView) activity.findViewById(id)).setText(value);
    }

    private void visible(int id, boolean visible) {
        activity.findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }
}
