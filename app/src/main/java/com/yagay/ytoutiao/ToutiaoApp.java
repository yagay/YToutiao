package com.yagay.ytoutiao;
import android.app.Application;
import android.content.SharedPreferences;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;

public final class ToutiaoApp extends Application {
    static volatile XposedService service;
    private static final java.util.concurrent.CopyOnWriteArraySet<Runnable> observers=new java.util.concurrent.CopyOnWriteArraySet<>();
    private static final android.os.Handler main=new android.os.Handler(android.os.Looper.getMainLooper());
    static void observe(Runnable observer){observers.add(observer);}
    static void removeObserver(Runnable observer){observers.remove(observer);}
    private static void changed(){main.post(()->{for(Runnable observer:observers)observer.run();});}
    @Override public void onCreate(){
        super.onCreate();
        XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener(){
            @Override public void onServiceBind(XposedService s){service=s;changed();}
            @Override public void onServiceDied(XposedService s){if(service==s){service=null;changed();}}
        });
    }
    static SharedPreferences prefs(){XposedService s=service;return s==null?null:s.getRemotePreferences(Rules.GROUP);}
}
