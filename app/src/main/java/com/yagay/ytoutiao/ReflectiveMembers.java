package com.yagay.ytoutiao;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Host-neutral reflection cache. Negative matches are cached, ambiguous type matches are rejected. */
final class ReflectiveMembers {
    private record FieldKey(Class<?> owner,String name,String type){}
    private record MethodKey(Class<?> owner,String name,String type){}
    private static final Map<FieldKey,Optional<Field>> FIELDS=new ConcurrentHashMap<>();
    private static final Map<MethodKey,Optional<Method>> METHODS=new ConcurrentHashMap<>();
    static Field field(Class<?> owner,String name){
        return FIELDS.computeIfAbsent(new FieldKey(owner,name,""),k->{
            for(Class<?> c=k.owner();c!=null;c=c.getSuperclass())try{
                Field f=c.getDeclaredField(k.name());
                if(Modifier.isStatic(f.getModifiers()))return Optional.empty();
                f.setAccessible(true);return Optional.of(f);
            }catch(NoSuchFieldException ignored){}catch(RuntimeException|LinkageError e){return Optional.empty();}
            return Optional.empty();
        }).orElse(null);
    }
    static Field uniqueField(Class<?> owner,String type){
        return FIELDS.computeIfAbsent(new FieldKey(owner,"",type),k->{
            try{
                Field found=null;
                for(Field f:k.owner().getDeclaredFields())if(!Modifier.isStatic(f.getModifiers())&&f.getType().getName().equals(k.type())){
                    if(found!=null)return Optional.empty();found=f;
                }
                if(found!=null)found.setAccessible(true);return Optional.ofNullable(found);
            }catch(RuntimeException|LinkageError e){return Optional.empty();}
        }).orElse(null);
    }
    static Method getter(Class<?> owner,String name,String type){
        return METHODS.computeIfAbsent(new MethodKey(owner,name,type),k->{
            try{
                Method m=k.owner().getMethod(k.name());
                if(Modifier.isStatic(m.getModifiers())||m.isBridge()||m.isSynthetic()||m.getReturnType()==void.class||!k.type().isEmpty()&&!k.type().equals(m.getReturnType().getName()))return Optional.empty();
                m.setAccessible(true);return Optional.of(m);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError e){return Optional.empty();}
        }).orElse(null);
    }
    static Object readField(Object target,Field f){
        if(target==null||f==null||!f.getDeclaringClass().isInstance(target))return null;
        try{return f.get(target);}catch(ReflectiveOperationException|RuntimeException|LinkageError e){return null;}
    }
    static Object readField(Object target,String name){return target==null?null:readField(target,field(target.getClass(),name));}
}
