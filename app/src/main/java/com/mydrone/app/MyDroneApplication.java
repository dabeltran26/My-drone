package com.mydrone.app;

import android.app.Application;
import android.content.Context;

import androidx.multidex.MultiDex;

public class MyDroneApplication extends Application {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        MultiDex.install(this);
        // El SDK de DJI exige esta llamada antes de usar cualquiera de sus clases.
        com.cySdkyc.clx.Helper.install(this);
    }
}
