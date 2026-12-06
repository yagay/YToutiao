package com.yagay.ytoutiao;
import android.app.Application;
import android.content.SharedPreferences;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class ToutiaoApp extends Application {
    static volatile XposedService service;
    @Override public void onCreate(){
        super.onCreate();
        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener(){
            @Override public void onServiceBind(XposedService s){service=s;}
            @Override public void onServiceDied(XposedService s){if(service==s)service=null;}
        });
    }
    static SharedPreferences prefs(){XposedService s=service;return s==null?null:s.getRemotePreferences(Rules.GROUP);}
}
