package com.yagay.ytoutiao;
import android.os.Looper;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.*;

/** Only the dedicated verified recommendation adapters use this reversible list owner. */
final class ExtraListCleanup {
    private final Predicate<String> enabled;
    private final Consumer<String> observed;
    private final BiConsumer<String,String> event;
    private final Supplier<DynamicHookResolver> resolver;
    private final Map<Object,Binding> bindings=new WeakHashMap<>();
    private record Binding(String key,String owner,String method,List<?> original,boolean hidden){}
    ExtraListCleanup(Predicate<String> enabled,Consumer<String> observed,BiConsumer<String,String> event,Supplier<DynamicHookResolver> resolver){
        this.enabled=enabled;this.observed=observed;this.event=event;this.resolver=resolver;
    }
    List<?> prepare(String key,String owner,String method,Object target,Object data){
        if(Looper.myLooper()!=Looper.getMainLooper()||target==null||!NativePageCleanup.owner(target,owner)||!(data instanceof List<?> list))return null;
        boolean hide=enabled.test(key);
        if(bindings.size()<128||bindings.containsKey(target)){
            if(list.size()<=500)bindings.put(target,new Binding(key,owner,method,new ArrayList<>(list),hide));
            else bindings.remove(target);
        }
        if(list.isEmpty())return null;
        observed.accept(key);
        return hide?new ArrayList<>():null;
    }
    void after(String key,Object target){
        if(Looper.myLooper()!=Looper.getMainLooper()||target==null||!enabled.test(key))return;
        try{
            Method m=ReflectiveMembers.getter(target.getClass(),"getItemCount","int");
            Object n=m==null?null:m.invoke(target);
            if(n instanceof Integer count&&count==0)event.accept(key+":hidden","dedicated adapter reports zero rows");
            else event.accept(key+":list-unconfirmed","native adapter count not zero or unavailable");
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){event.accept(key+":list-error",e.getClass().getSimpleName());}
    }
    void refresh(){
        if(Looper.myLooper()!=Looper.getMainLooper())return;
        for(var entry:new ArrayList<>(bindings.entrySet())){
            Object target=entry.getKey();Binding b=entry.getValue();
            if(target==null||b.hidden()==enabled.test(b.key()))continue;
            try{
                DynamicHookResolver r=resolver.get();if(r==null)continue;
                Method method=r.resolve(new DynamicHookResolver.Contract(b.owner(),b.method(),void.class,new String[]{"java.util.List"}),false,false);
                method.setAccessible(true);method.invoke(target,new ArrayList<>(b.original()));
            }catch(Exception|LinkageError e){event.accept(b.key()+":refresh-error",e.getClass().getSimpleName());}
        }
    }
}
