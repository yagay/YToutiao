package com.yagay.ytoutiao;

import android.os.Looper;
import android.view.View;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.*;

/** Filter the server-provided carousel card list before native submit, not recycled pager views. */
final class MineCarouselCleanup {
    static final String OWNER="com.bytedance.minepage.v2.marketingcarousel.MarketingCarouselContainerView";
    static final String ADAPTER="com.bytedance.minepage.v2.marketingcarousel.MarketingCarouselAdapter";
    static final String ITEM="com.bytedance.minepage.v2.marketingcarousel.MarketingCarouselItem";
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
        // Native card binding uses getTitle(); prefer exactly that accessor.
        Method getter=ReflectiveMembers.getter(model.getClass(),"getTitle","java.lang.String");
        if(getter!=null)try{
            Object title=getter.invoke(model);
            if(title instanceof CharSequence text)return MineChatroomRules.matches(text);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        Object title=ReflectiveMembers.readField(model,"title");
        return title instanceof CharSequence text&&MineChatroomRules.matches(text);
    }
    List<?> prepare(Object target,Object cards,Object bean){
        if(!main()||!(target instanceof View v)||!NativePageCleanup.owner(v,OWNER))return null;
        bindings.remove(v);
        event.accept("mine:carousel-bind-seen","container setData");
        if(!(cards instanceof List<?> original)||original.size()>500||bean==null||!NativePageCleanup.owner(bean,MineShortcutCleanup.MINE_BEAN)){
            event.accept("mine:carousel-model-unresolved","invalid native list or bean");return null;
        }
        boolean chatroom=enabled.test("mine_chatroom"),all=enabled.test("mine_carousel");
        int matched=0;for(Object model:original)if(isChatroom(model))matched++;
        if(matched>0){observed.accept("mine_chatroom");event.accept("mine:chatroom-carousel-match","cards="+matched);}
        if(!original.isEmpty())observed.accept("mine_carousel");
        List<?> filtered=MineChatroomRules.filter(original,MineCarouselCleanup::isChatroom,chatroom,all);
        bindings.put(v,new Binding(new ArrayList<>(original),bean,chatroom,all,original.size()-filtered.size(),matched));
        if(filtered!=original)event.accept("mine:carousel-filtered","native list reduced");
        return filtered==original?null:filtered;
    }
    /** The APK declares a unique List in MarketingCarouselAdapter. Each list item has one
     * typed CarouselInfo field. Never infer successful removal from a non-null count alone. */
    private record NativeState(int count,int chatrooms){}
    private static NativeState actual(Object adapter)throws ReflectiveOperationException{
        if(adapter==null||!NativePageCleanup.owner(adapter,ADAPTER))return null;
        Class<?> owner=adapter.getClass();
        while(owner!=null&&!owner.getName().equals(ADAPTER))owner=owner.getSuperclass();
        if(owner==null)return null;
        Object raw=ReflectiveMembers.readField(adapter,ReflectiveMembers.uniqueField(owner,"java.util.List"));
        Method getter=ReflectiveMembers.getter(owner,"getRealCount","int");
        if(!(raw instanceof List<?> items)||items.size()>500||getter==null)return null;
        Object result=getter.invoke(adapter);
        if(!(result instanceof Number n)||n.intValue()!=items.size())return null;
        int rooms=0;
        for(Object item:items){
            if(item==null||!NativePageCleanup.owner(item,ITEM))return null;
            Class<?> type=item.getClass();while(type!=null&&!type.getName().equals(ITEM))type=type.getSuperclass();
            if(type==null)return null;
            Object model=ReflectiveMembers.readField(item,ReflectiveMembers.uniqueField(type,INFO));
            if(model==null||!NativePageCleanup.owner(model,INFO))return null;
            if(isChatroom(model))rooms++;
        }
        return new NativeState(n.intValue(),rooms);
    }
    void adapterAfter(Object target){
        if(!main())return;
        event.accept("mine:carousel-adapter-submit","native adapter submit");
        try{
            NativeState s=actual(target);
            if(s!=null&&s.chatrooms()>0)event.accept("mine:carousel-adapter-chatroom","adapter still contains chatroom");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
    }
    void after(Object target){
        if(!main()||!(target instanceof View v))return;
        Binding b=bindings.get(v);if(b==null)return;
        Object adapter=ReflectiveMembers.readField(v,"adapter");
        try{
            NativeState s=actual(adapter);
            if(s==null){event.accept("mine:carousel-count-unresolved","adapter contents unavailable");return;}
            event.accept("mine:carousel-native-inspected","actual adapter list and count verified");
            if(s.chatrooms()>0)event.accept("mine:carousel-remaining-chatroom","actual adapter contains chatroom");
            if(b.removed()==0)return;
            int expected=b.original().size()-b.removed();
            if(!MineChatroomRules.confirmRemoval(expected,s.count(),s.chatrooms(),b.chatroom(),b.all(),v.getVisibility()==View.GONE)){
                event.accept("mine:carousel-count-mismatch","native removal unconfirmed");return;
            }
            if(b.chatroom()&&b.chatrooms()>0)event.accept("mine_chatroom:hidden","verified carousel adapter removal");
            if(b.chatroom()&&b.chatrooms()>0)event.accept("mine:carousel-chatroom-verified","chatroom absent from adapter after filtering");
            if(b.all()&&s.count()==0)event.accept("mine_carousel:hidden","verified empty hidden carousel");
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
