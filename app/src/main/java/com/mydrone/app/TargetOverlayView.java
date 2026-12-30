package com.mydrone.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** Recuadros numerados sobre el video; se toca uno para elegirlo. */
public class TargetOverlayView extends View {
    private static final class Box {
        final int id;
        final RectF area;
        final boolean selected;

        Box(int id, RectF area, boolean selected) {
            this.id = id;
            this.area = area;
            this.selected = selected;
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final List<Box> boxes = new ArrayList<>();
    private IntConsumer onSelect;
    private int pressed = -1;

    public TargetOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
    }

    void setOnSelect(IntConsumer listener) {
        onSelect = listener;
    }

    /** video es la vista del video; selectedId, -1 si no hay elegido. */
    void show(List<TargetTracker.Track> tracks, int selectedId, View video) {
        boxes.clear();
        for (TargetTracker.Track track : tracks) {
            Detection d = track.detection;
            RectF area = new RectF(video.getLeft() + d.left * video.getWidth(),
                    video.getTop() + d.top * video.getHeight(),
                    video.getLeft() + d.right * video.getWidth(),
                    video.getTop() + d.bottom * video.getHeight());
            boxes.add(new Box(track.id, area, track.id == selectedId));
        }
        invalidate();
    }

    void clear() {
        boxes.clear();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        for (Box box : boxes) {
            int color = Color.parseColor(box.selected ? "#34D399" : "#FFFFFF");
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth((box.selected ? 3 : 1.5f) * dp);
            canvas.drawRoundRect(box.area, 6 * dp, 6 * dp, paint);

            paint.setStyle(Paint.Style.FILL);
            float radius = 11 * dp;
            float x = box.area.left + radius;
            float y = Math.max(radius, box.area.top);
            canvas.drawCircle(x, y, radius, paint);
            paint.setColor(Color.parseColor("#0B1220"));
            paint.setTextSize(12 * dp);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setFakeBoldText(true);
            canvas.drawText(String.valueOf(box.id), x, y + 4 * dp, paint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            pressed = boxAt(event.getX(), event.getY());
            return pressed >= 0;
        }
        if (event.getAction() == MotionEvent.ACTION_UP && pressed >= 0 && onSelect != null) {
            onSelect.accept(pressed);
            performClick();
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    /** La caja más pequeña que contiene el toque, con un margen para las muy chicas. */
    private int boxAt(float x, float y) {
        int found = -1;
        float smallest = Float.MAX_VALUE;
        for (Box box : boxes) {
            RectF area = new RectF(box.area);
            area.inset(-16 * dp, -16 * dp);
            float size = box.area.width() * box.area.height();
            if (area.contains(x, y) && size < smallest) {
                smallest = size;
                found = box.id;
            }
        }
        return found;
    }
}
