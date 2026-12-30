package com.mydrone.app;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.TextureView;

import dji.sdk.camera.VideoFeeder;
import dji.sdk.codec.DJICodecManager;

/** Muestra el video en vivo de la cámara respetando su proporción. */
public class LiveVideoView extends TextureView implements TextureView.SurfaceTextureListener {
    private static final long FRAME_TIMEOUT_MS = 1500;

    private volatile DJICodecManager codec;
    private volatile long lastData;
    private long lastFrame;
    private VideoFeeder.VideoFeed feed;
    private int videoWidth;
    private int videoHeight;

    private final VideoFeeder.VideoDataListener dataListener = (buffer, size) -> {
        lastData = SystemClock.elapsedRealtime();
        DJICodecManager current = codec;
        if (current != null) {
            current.sendDataToDecoder(buffer, size);
        }
    };

    public LiveVideoView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setSurfaceTextureListener(this);
    }

    /** Llamar solo con un drone conectado. */
    void start() {
        VideoFeeder.VideoFeed primary = VideoFeeder.getInstance().getPrimaryVideoFeed();
        if (primary == null) {
            return;
        }
        feed = primary;
        if (!primary.getListeners().contains(dataListener)) {
            primary.addVideoDataListener(dataListener);
        }
        createCodec();
    }

    void stop() {
        if (feed != null) {
            feed.removeVideoDataListener(dataListener);
            feed = null;
        }
        lastData = 0;
        releaseCodec();
    }

    boolean hasVideo() {
        return codec != null && lastData != 0
                && SystemClock.elapsedRealtime() - lastData < FRAME_TIMEOUT_MS
                && videoWidth > 0;
    }

    /** Milisegundos desde el último cuadro dibujado. */
    long frameAge() {
        return lastFrame == 0 ? Long.MAX_VALUE : SystemClock.elapsedRealtime() - lastFrame;
    }

    int videoWidth() {
        return videoWidth;
    }

    int videoHeight() {
        return videoHeight;
    }

    private void createCodec() {
        SurfaceTexture texture = getSurfaceTexture();
        if (codec != null || texture == null) {
            return;
        }
        DJICodecManager created = new DJICodecManager(getContext(), texture, getWidth(), getHeight());
        created.setOnVideoSizeChangedListener((width, height) -> post(() -> {
            videoWidth = width;
            videoHeight = height;
            requestLayout();
        }));
        codec = created;
    }

    private void releaseCodec() {
        DJICodecManager current = codec;
        codec = null;
        if (current != null) {
            current.cleanSurface();
            current.destroyCodec();
        }
        videoWidth = 0;
        videoHeight = 0;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        if (videoWidth > 0 && videoHeight > 0) {
            if ((long) width * videoHeight > (long) height * videoWidth) {
                width = height * videoWidth / videoHeight;
            } else {
                height = width * videoHeight / videoWidth;
            }
        }
        setMeasuredDimension(width, height);
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
        if (feed != null) {
            createCodec();
        }
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {
        if (codec != null) {
            codec.onSurfaceSizeChanged(width, height, 0);
        }
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        releaseCodec();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture surface) {
        lastFrame = SystemClock.elapsedRealtime();
    }
}
