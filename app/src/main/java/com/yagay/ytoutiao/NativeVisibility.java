package com.yagay.ytoutiao;
import android.os.Looper;
import android.view.View;
import java.util.*;
import java.util.function.*;

/** Reversible ownership for verified host-native cleanup containers; main thread only. */
final class NativeVisibility {
    private final Predicate<String> enabled;
    private final Consumer<String> observed;
    private final BiConsumer<String,String> event;
    private final Map<View,Entry> views=new WeakHashMap<>();
    private final Set<View> dynamicViews=Collections.newSetFromMap(new WeakHashMap<>());
    private final View.OnLayoutChangeListener dynamicLayout;
    private static final class Entry{
        final String key;Integer baseline;
        Entry(String key){this.key=key;}
    }
    NativeVisibility(Predicate<String> enabled,Consumer<String> observed,BiConsumer<String,String> event){this.enabled=enabled;this.observed=observed;this.event=event;
        dynamicLayout=(v,l,t,r,b,ol,ot,or,ob)->{Entry e=views.get(v);if(e!=null&&v.isAttachedToWindow()&&this.enabled.test(e.key)&&v.getVisibility()!=View.GONE)apply(v,e);};
    }
    void beforeBind(View v){if(v==null||Looper.myLooper()!=Looper.getMainLooper())return;Entry e=views.get(v);if(e!=null)restore(v,e);}
    void bind(String key,View v){
        if(v==null||Looper.myLooper()!=Looper.getMainLooper())return;
        Entry entry=views.get(v);
        if(entry==null||!entry.key.equals(key)){
            if(entry!=null)restore(v,entry);
            entry=new Entry(key);views.put(v,entry);
        }
        if(v.getVisibility()==View.VISIBLE)observed.accept(key);
        apply(v,entry);
    }
    void bindDynamic(String key,View v){
        if(v==null||Looper.myLooper()!=Looper.getMainLooper())return;
        if(dynamicViews.add(v))v.addOnLayoutChangeListener(dynamicLayout);
        bind(key,v);
    }
    private void apply(View v,Entry e){
        if(!enabled.test(e.key)){restore(v,e);return;}
        if(v.getVisibility()!=View.GONE){
            if(e.baseline==null)e.baseline=v.getVisibility();v.setVisibility(View.GONE);
            event.accept(e.key.equals("article_ads")?"detail:hidden":e.key+":hidden","native container");
        }
    }
    private static void restore(View v,Entry e){
        if(e.baseline!=null&&v.getVisibility()==View.GONE)v.setVisibility(e.baseline);
        e.baseline=null;
    }
    void refresh(){
        if(Looper.myLooper()!=Looper.getMainLooper())return;
        for(var item:new ArrayList<>(views.entrySet())){
            View v=item.getKey();Entry e=item.getValue();if(v==null)continue;
            if(!enabled.test(e.key))restore(v,e);
            else if(v.isAttachedToWindow())apply(v,e);
        }
    }
}
