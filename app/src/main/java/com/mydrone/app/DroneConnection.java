package com.mydrone.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import dji.common.error.DJIError;
import dji.common.error.DJISDKError;
import dji.sdk.base.BaseComponent;
import dji.sdk.base.BaseProduct;
import dji.sdk.products.Aircraft;
import dji.sdk.sdkmanager.DJISDKManager;
import dji.sdk.sdkmanager.DJISDKInitEvent;

/** Registra la app en DJI y avisa cuando cambia la conexión con el drone. */
final class DroneConnection {
    interface Listener {
        void onConnectionChanged();
    }

    enum State {IDLE, REGISTERING, FAILED, REGISTERED}

    private static final DroneConnection INSTANCE = new DroneConnection();

    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private State state = State.IDLE;
    private String error = "";

    static DroneConnection get() {
        return INSTANCE;
    }

    State state() {
        return state;
    }

    String error() {
        return error;
    }

    void setListener(Listener listener) {
        this.listener = listener;
    }

    /** El drone conectado, o null. */
    Aircraft aircraft() {
        if (state != State.REGISTERED) {
            return null;
        }
        BaseProduct product = DJISDKManager.getInstance().getProduct();
        return product instanceof Aircraft ? (Aircraft) product : null;
    }

    void register(Context context) {
        if (state == State.REGISTERING || state == State.REGISTERED) {
            return;
        }
        state = State.REGISTERING;
        changed();
        DJISDKManager.getInstance().registerApp(context.getApplicationContext(), new DJISDKManager.SDKManagerCallback() {
            @Override
            public void onRegister(DJIError result) {
                main.post(() -> {
                    if (result == DJISDKError.REGISTRATION_SUCCESS) {
                        state = State.REGISTERED;
                        DJISDKManager.getInstance().startConnectionToProduct();
                    } else {
                        state = State.FAILED;
                        error = result.getDescription();
                    }
                    changed();
                });
            }

            @Override
            public void onProductConnect(BaseProduct product) {
                changed();
            }

            @Override
            public void onProductDisconnect() {
                changed();
            }

            @Override
            public void onProductChanged(BaseProduct product) {
                changed();
            }

            @Override
            public void onComponentChange(BaseProduct.ComponentKey key, BaseComponent oldComponent,
                                          BaseComponent newComponent) {
                if (newComponent != null) {
                    newComponent.setComponentListener(connected -> changed());
                }
                changed();
            }

            @Override
            public void onInitProcess(DJISDKInitEvent event, int progress) {
            }

            @Override
            public void onDatabaseDownloadProgress(long current, long total) {
            }
        });
    }

    private void changed() {
        main.post(() -> {
            if (listener != null) {
                listener.onConnectionChanged();
            }
        });
    }
}
