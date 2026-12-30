package com.mydrone.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.RectF;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.objectdetector.ObjectDetector;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Busca personas y carros en un cuadro, en el propio teléfono. Usar siempre desde el mismo hilo. */
final class ObjectFinder {
    private static final int BINS = 4;

    private final ObjectDetector detector;

    ObjectFinder(Context context) {
        detector = ObjectDetector.createFromOptions(context, ObjectDetector.ObjectDetectorOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath("efficientdet_lite0.tflite").build())
                .setRunningMode(RunningMode.IMAGE)
                .setScoreThreshold(0.4f)
                .setMaxResults(15)
                .setCategoryAllowlist(Arrays.asList("person", "car", "truck", "bus"))
                .build());
    }

    List<Detection> find(Bitmap frame) {
        List<Detection> result = new ArrayList<>();
        for (com.google.mediapipe.tasks.components.containers.Detection found
                : detector.detect(new BitmapImageBuilder(frame).build()).detections()) {
            boolean person = "person".equals(found.categories().get(0).categoryName());
            RectF box = found.boundingBox();
            float left = Math.max(0, box.left / frame.getWidth());
            float top = Math.max(0, box.top / frame.getHeight());
            float right = Math.min(1, box.right / frame.getWidth());
            float bottom = Math.min(1, box.bottom / frame.getHeight());
            if (right > left && bottom > top) {
                result.add(new Detection(person, left, top, right, bottom,
                        colors(frame, left, top, right, bottom)));
            }
        }
        return result;
    }

    /** Colores del centro de la caja, para incluir poco fondo. */
    private static float[] colors(Bitmap frame, float left, float top, float right, float bottom) {
        float[] histogram = new float[BINS * BINS * BINS];
        int total = 0;
        for (int i = 0; i < 12; i++) {
            for (int j = 0; j < 12; j++) {
                float x = left + (right - left) * (0.2f + 0.6f * i / 11);
                float y = top + (bottom - top) * (0.2f + 0.6f * j / 11);
                int color = frame.getPixel(Math.min(frame.getWidth() - 1, (int) (x * frame.getWidth())),
                        Math.min(frame.getHeight() - 1, (int) (y * frame.getHeight())));
                int red = ((color >> 16) & 0xFF) * BINS / 256;
                int green = ((color >> 8) & 0xFF) * BINS / 256;
                int blue = (color & 0xFF) * BINS / 256;
                histogram[(red * BINS + green) * BINS + blue]++;
                total++;
            }
        }
        for (int i = 0; i < histogram.length; i++) {
            histogram[i] /= total;
        }
        return histogram;
    }

    void close() {
        detector.close();
    }
}
