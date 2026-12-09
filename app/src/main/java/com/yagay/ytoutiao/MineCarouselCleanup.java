package com.yagay.ytoutiao;

import android.os.Looper;
import android.view.View;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;

/** Own the entire native marketing carousel. Card titles and server model types are irrelevant. */
final class MineCarouselCleanup {
    static final String OWNER="com.bytedance.minepage.v2.marketingcarousel.MarketingCarouselContainerView";
    static final String ADAPTER="com.bytedance.minepage.v2.marketingcarousel.MarketingCarouselAdapter";
    private final Predicate<String> enabled;
    private final Consumer<String> observed;
    private final BiConsumer<String,String> event;
    private final Supplier<DynamicHookResolver> resolver;
    private final com.yagay.hook.CommonVisibilityGuard guard;
    private final Map<View,Binding> bindings=new WeakHashMap<>();
    private final Map<View,Integer> visibility=new WeakHashMap<>();
    private final Set<View> guarded=Collections.newSetFromMap(new WeakHashMap<>());
    boolean owns(View v){return bindings.containsKey(v)||guarded.contains(v);}
    private record Binding(List<?> original,Object bean,boolean hidden){}
    MineCarouselCleanup(Predicate<String> enabled,Consumer<String> observed,BiConsumer<String,String> event,Supplier<DynamicHookResolver> resolver,com.yagay.hook.CommonVisibilityGuard guard){
        this.guard=guard;this.enabled=enabled;this.observed=observed;this.event=event;this.resolver=resolver;
    }
    private static boolean main(){return Looper.myLooper()==Looper.getMainLooper();}
    private boolean hidden(){return MineChatroomRules.hideCarousel(enabled.test("mine_chatroom"),enabled.test("mine_carousel"));}
    /** Resolve the obfuscated wrapper from the current APK's fragment field and unique signature. */
    static Method wrapperMethod(ClassLoader loader)throws ReflectiveOperationException{
        Class<?> fragment=Class.forName(MineShortcutCleanup.FRAGMENT,false,loader);
        Field f=ReflectiveMembers.field(fragment,"marketingCarouselBlock");
        if(f==null)throw new NoSuchFieldException("MineTabFragment.marketingCarouselBlock");
        Class<?> owner=f.getType();
        if(ReflectiveMembers.uniqueField(owner,OWNER)==null)throw new NoSuchFieldException("carousel container");
        Method match=null;
        for(Method m:owner.getDeclaredMethods()){
            Class<?>[] p=m.getParameterTypes();
            if(Modifier.isStatic(m.getModifiers())||Modifier.isAbstract(m.getModifiers())||m.isBridge()||m.isSynthetic()
                ||m.getReturnType()!=boolean.class||p.length!=2||!p[0].getName().equals(MineShortcutCleanup.MINE_BEAN)||p[1]!=long.class)continue;
            if(match!=null)throw new NoSuchMethodException("ambiguous carousel wrapper binding");
            match=m;
        }
        if(match==null)throw new NoSuchMethodException("carousel wrapper bind(MineBean,long)");
        return match;
    }
    List<?> prepare(Object target,Object cards,Object bean){
        if(!main()||!(target instanceof View v)||!NativePageCleanup.owner(v,OWNER))return null;
        restore(v);bindings.remove(v);
        event.accept("mine:carousel-bind-seen","container setData");
        if(!(cards instanceof List<?> original)||bean==null||!NativePageCleanup.owner(bean,MineShortcutCleanup.MINE_BEAN)){
            event.accept("mine:carousel-model-unresolved","native list or bean unavailable");return null;
        }
        boolean block=hidden();
        if(!original.isEmpty()){
            observed.accept("mine_chatroom");observed.accept("mine_carousel");
            event.accept("mine:chatroom-carousel-match","dynamic section present");
        }
        // Do not change the shared server list; only replace the native binding argument.
        if(original.size()<=500)bindings.put(v,new Binding(new ArrayList<>(original),bean,block));
        if(block&&!original.isEmpty()){
            event.accept("mine:carousel-filtered","entire native list removed");
            return new ArrayList<>();
        }
        return null;
    }
    private static Integer realCount(Object adapter){
        if(adapter==null||!NativePageCleanup.owner(adapter,ADAPTER))return null;
        try{
            Method m=ReflectiveMembers.getter(adapter.getClass(),"getRealCount","int");
            Object n=m==null?null:m.invoke(adapter);
            return n instanceof Integer i&&i>=0?i:null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
    }
    void adapterAfter(Object target){
        if(main())event.accept("mine:carousel-adapter-submit","native adapter submit");
    }
    private void restore(View v){
        guard.unwatch(v);guarded.remove(v);
        Integer old=visibility.remove(v);
        if(old!=null&&v.getVisibility()==View.GONE)v.setVisibility(old);
    }
    private boolean collapse(View v){
        if(v.getVisibility()!=View.GONE){
            visibility.putIfAbsent(v,v.getVisibility());
            v.setVisibility(View.GONE);
        }
        return v.getVisibility()==View.GONE;
    }
    private void evidence(View v){
        Integer count=realCount(ReflectiveMembers.readField(v,"adapter"));
        if(count==null)event.accept("mine:carousel-count-unresolved","native adapter count unavailable");
        else{
            event.accept("mine:carousel-native-inspected","real adapter count inspected");
            if(count!=0)event.accept("mine:carousel-count-mismatch","nonempty adapter; whole container hidden");
        }
        if(v.getVisibility()==View.GONE){
            if(enabled.test("mine_chatroom"))event.accept("mine_chatroom:hidden","entire dynamic carousel container");
            if(enabled.test("mine_carousel"))event.accept("mine_carousel:hidden","entire native carousel container");
            event.accept("mine:carousel-container-hidden","native root GONE");
            if(count!=null&&count==0)event.accept("mine:carousel-chatroom-verified","zero native cards and root GONE");
        }
    }
    void after(Object target){
        if(!main()||!(target instanceof View v)||!NativePageCleanup.owner(v,OWNER))return;
        if(hidden()&&collapse(v)){evidence(v);watch(v);}
    }
    private void watch(View v){guarded.add(v);guard.watch(v,view->{int old=view.getVisibility();if(!hidden())restore(view);else collapse(view);return old!=view.getVisibility();});}
    Object wrapperAfter(Object wrapper,Object original){
        if(!main()||wrapper==null||!hidden())return original;
        Object value=ReflectiveMembers.readField(wrapper,ReflectiveMembers.uniqueField(wrapper.getClass(),OWNER));
        if(!(value instanceof View v))return original;
        // Native wrapper returns false when its list is empty or carousel is disabled.
        // Same result for our deliberately hidden section; never change unrelated wrapper results.
        if(collapse(v)){
            watch(v);
            event.accept("mine:carousel-wrapper-hidden","native wrapper returned no section");
            return false;
        }
        return original;
    }
    void refresh(){
        if(!main())return;
        boolean block=hidden();
        for(var e:new ArrayList<>(bindings.entrySet())){
            View v=e.getKey();Binding b=e.getValue();
            if(v==null||!v.isAttachedToWindow())continue;
            if(b.hidden()!=block){
                try{
                    DynamicHookResolver r=resolver.get();if(r==null)continue;
                    Method m=r.resolve(new DynamicHookResolver.Contract(OWNER,"setData",void.class,new String[]{"java.util.List",MineShortcutCleanup.MINE_BEAN}),false,false);
                    m.setAccessible(true);m.invoke(v,new ArrayList<>(b.original()),b.bean());
                }catch(Exception|LinkageError failure){event.accept("mine:carousel-refresh-error",failure.getClass().getSimpleName());}
            }else if(block){collapse(v);watch(v);}
        }
        if(!block){Set<View> targets=new HashSet<>(guarded);targets.addAll(visibility.keySet());for(View v:targets)if(v!=null)restore(v);}
    }
}
