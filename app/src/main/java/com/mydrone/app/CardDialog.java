package com.mydrone.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;

/** Ventana blanca de confirmación o alerta del diseño. */
final class CardDialog {
    static final int GREEN = Color.parseColor("#059669");
    static final int BLUE = Color.parseColor("#2563EB");
    static final int ORANGE = Color.parseColor("#D97706");
    static final int RED = Color.parseColor("#DC2626");

    private final Dialog dialog;

    CardDialog(Activity activity, int icon, int color, String title, String message, int dismissText) {
        dialog = new Dialog(activity, R.style.CardDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_card);
        dialog.setCanceledOnTouchOutside(false);
        ImageView image = dialog.findViewById(R.id.dialog_icon);
        image.setImageResource(icon);
        image.setBackgroundTintList(ColorStateList.valueOf(color));
        ((TextView) dialog.findViewById(R.id.dialog_title)).setText(title);
        ((TextView) dialog.findViewById(R.id.dialog_message)).setText(message);
        TextView dismiss = dialog.findViewById(R.id.dialog_dismiss);
        dismiss.setText(dismissText);
        dismiss.setOnClickListener(v -> dialog.dismiss());
        dialog.findViewById(R.id.dialog_accept).setVisibility(View.GONE);
    }

    CardDialog accept(int text, int color, Runnable action) {
        TextView accept = dialog.findViewById(R.id.dialog_accept);
        accept.setText(text);
        accept.setBackgroundTintList(ColorStateList.valueOf(color));
        accept.setVisibility(View.VISIBLE);
        accept.setOnClickListener(v -> {
            dialog.dismiss();
            action.run();
        });
        return this;
    }

    CardDialog chip(int text, String background, String foreground) {
        TextView chip = dialog.findViewById(R.id.dialog_chip);
        chip.setText(text);
        chip.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor(background)));
        chip.setTextColor(Color.parseColor(foreground));
        chip.setVisibility(View.VISIBLE);
        return this;
    }

    CardDialog show() {
        // Sin foco al abrir para que no reaparezcan las barras del sistema.
        Window window = dialog.getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        dialog.show();
        window.getDecorView().setSystemUiVisibility(MainActivity.IMMERSIVE);
        window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        return this;
    }

    void dismiss() {
        dialog.dismiss();
    }
}
