package com.yagay.ytoutiao;

import android.os.Looper;
import android.view.View;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.*;

/** Filter the server-provided carousel card list before native submit, not recycled pager views. */
final class MineCarouselCleanup {
    static final String OWNER="com.bytedance.minepage.v2.marketingcarousel.MarketingCarouselContainerView";
    static final String INFO="com.bytedance.minepage.model.mine.CarouselInfo";
    private final Predicate<String> enabled;
    private final Consumer<String> observed;
    private final BiConsumer<String,String> event;
    private final Supplier<DynamicHookResolver> resolver;
    private final Map<View,Binding> bindings=new WeakHashMap<>();
    private record Binding(List<?> original,Object bean,boolean chatroom,boolean all,int removed,int chatrooms){}
    MineCarouselCleanup(Predicate<String> enabled,Consumer<String> observed,BiConsumer<String,String> event,Supplier<DynamicHookResolver> resolver){
        this.enabled=enabled;this.observed=observed;this.event=event;this.resolver=resolver;
    }
    private static boolean main(){return Looper.myLooper()==Looper.getMainLooper();}
    static boolean isChatroom(Object model){
        if(model==null||!NativePageCleanup.owner(model,INFO))return false;
        Object title=ReflectiveMembers.readField(model,"title");
        return title instanceof CharSequence text&&MineChatroomRules.matches(text);
    }
    List<?> prepare(Object target,Object cards,Object bean){
        if(!main()||!(target instanceof View v)||!NativePageCleanup.owner(v,OWNER))return null;
        bindings.remove(v);
        if(!(cards instanceof List<?> original)||original.size()>500)return null;
        if(bean==null||!NativePageCleanup.owner(bean,MineShortcutCleanup.MINE_BEAN))return null;
        boolean chatroom=enabled.test("mine_chatroom"),all=enabled.test("mine_carousel");
        int matched=0;for(Object model:original)if(isChatroom(model))matched++;
        if(matched>0){observed.accept("mine_chatroom");event.accept("mine:chatroom-carousel-match","cards="+matched);}
        if(!original.isEmpty())observed.accept("mine_carousel");
        List<?> filtered=MineChatroomRules.filter(original,MineCarouselCleanup::isChatroom,chatroom,all);
        bindings.put(v,new Binding(new ArrayList<>(original),bean,chatroom,all,original.size()-filtered.size(),matched));
        return filtered==original?null:filtered;
    }
    void after(Object target){
        if(!main()||!(target instanceof View v))return;
        Binding b=bindings.get(v);if(b==null||b.removed()==0)return;
        // Host setData updates the indicator, pager positions, and hides its whole section when count=0.
        // Verify its actual adapter count before recording a change.
        Object adapter=ReflectiveMembers.readField(v,"adapter");
        try{
            Object n=adapter==null?null:adapter.getClass().getMethod("getRealCount").invoke(adapter);
            if(!(n instanceof Number count))return;
            event.accept("mine:carousel-native-count","remaining="+count.intValue());
            if(b.chatroom()&&b.chatrooms()>0)event.accept("mine_chatroom:hidden","carousel model list filtered count="+b.chatrooms());
            if(b.all()&&count.intValue()==0)event.accept("mine_carousel:hidden","native empty carousel");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){event.accept("mine:carousel-count-error",e.getClass().getSimpleName());}
    }
    void refresh(){
        if(!main())return;
        boolean chatroom=enabled.test("mine_chatroom"),all=enabled.test("mine_carousel");
        for(var entry:new ArrayList<>(bindings.entrySet())){
            View v=entry.getKey();Binding b=entry.getValue();
            if(v==null||!v.isAttachedToWindow()||b.chatroom()==chatroom&&b.all()==all)continue;
            try{
                DynamicHookResolver r=resolver.get();if(r==null)continue;
                Method m=r.resolve(new DynamicHookResolver.Contract(OWNER,"setData",void.class,new String[]{"java.util.List",MineShortcutCleanup.MINE_BEAN}),false,false);
                m.setAccessible(true);m.invoke(v,new ArrayList<>(b.original()),b.bean());
            }catch(Exception|LinkageError e){event.accept("mine:carousel-refresh-error",e.getClass().getSimpleName());}
        }
    }
}
