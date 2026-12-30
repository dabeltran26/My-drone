package com.mydrone.app;

import android.view.View;
import android.widget.TextView;

/** Aviso breve encima de los botones. */
final class MessagePill {
    private static final long VISIBLE_MS = 3000;

    private final TextView view;
    private final Runnable hide;

    MessagePill(TextView view) {
        this.view = view;
        this.hide = () -> view.setVisibility(View.GONE);
    }

    void show(int icon, String text) {
        view.removeCallbacks(hide);
        view.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        view.setText(text);
        view.setVisibility(View.VISIBLE);
        view.postDelayed(hide, VISIBLE_MS);
    }
}
