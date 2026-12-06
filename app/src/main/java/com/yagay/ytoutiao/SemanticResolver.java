package com.yagay.ytoutiao;
import android.content.pm.ApplicationInfo;
import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import java.lang.reflect.*;
import java.util.*;

final class SemanticResolver {
    private static boolean valid(Method m){
        return m!=null&&m.getReturnType()==boolean.class&&!Modifier.isAbstract(m.getModifiers())&&!Modifier.isStatic(m.getModifiers())&&!m.isBridge()&&m.getParameterCount()==1&&!m.getParameterTypes()[0].isPrimitive();
    }
    private static boolean mediaShape(Class<?> owner,ClassLoader loader){
        try{
            Class<?> callback=Class.forName("android.support.v4.media.session.MediaSessionCompat$Callback",false,loader);
            Class<?> helper=Class.forName("com.android.bytedance.player.background.mediasession.MediaSessionHelper",false,loader);
            if(owner.getSuperclass()!=callback)return false;
            owner.getDeclaredConstructor(helper);
            for(String name:List.of("onPlay","onPause","onSkipToNext","onSkipToPrevious","onSeekTo")){
                Method m=owner.getDeclaredMethod(name,name.equals("onSeekTo")?new Class<?>[]{long.class}:new Class<?>[0]);
                if(m.getReturnType()!=void.class||Modifier.isAbstract(m.getModifiers())||Modifier.isStatic(m.getModifiers()))return false;
            }
            return true;
        }catch(ReflectiveOperationException|LinkageError e){return false;}
    }
    static Class<?> mediaOwner(ApplicationInfo info,ClassLoader loader,ResolutionCache cache,boolean force)throws Exception{
        String key="semantic:media-callback:v1";
        if(!force&&cache!=null){
            String cached=cache.get(key);
            if(cached!=null)try{
                Class<?> c=Class.forName(cached,false,loader);if(mediaShape(c,loader))return c;
            }catch(ReflectiveOperationException|LinkageError ignored){}
        }
        if(cache!=null)cache.remove(key);
        System.loadLibrary("dexkit");
        ArrayList<String> paths=new ArrayList<>();paths.add(info.sourceDir);
        if(info.splitSourceDirs!=null)Collections.addAll(paths,info.splitSourceDirs);
        LinkedHashSet<Class<?>> owners=new LinkedHashSet<>();
        for(String path:paths)try(DexKitBridge bridge=DexKitBridge.create(path)){
            var result=bridge.findMethod(FindMethod.create().matcher(MethodMatcher.create()
                .name("onSeekTo").returnType("void").paramTypes("long").usingStrings(".dragprogress")));
            for(var data:result){
                Method m=data.getMethodInstance(loader);
                if(mediaShape(m.getDeclaringClass(),loader))owners.add(m.getDeclaringClass());
            }
        }
        if(owners.size()!=1)throw new NoSuchMethodException("media callback candidates="+owners.size());
        Class<?> owner=owners.iterator().next();if(cache!=null)cache.put(key,owner.getName());return owner;
    }
    static Method searchGate(ApplicationInfo info,ClassLoader loader,String marker,ResolutionCache cache,boolean force)throws Exception{
        String key="semantic:search-gate:v1:"+marker;
        if(!force&&cache!=null){
            String value=cache.get(key);
            if(value!=null)try{
                String[] a=value.split("#",-1);
                if(a.length==3){
                    Class<?> owner=Class.forName(a[0],false,loader),param=Class.forName(a[2],false,loader);
                    Method m=owner.getDeclaredMethod(a[1],param);
                    if(valid(m))return m;
                }
            }catch(ReflectiveOperationException|LinkageError ignored){}
        }
        if(cache!=null)cache.remove(key);
        System.loadLibrary("dexkit");
        ArrayList<String> paths=new ArrayList<>();paths.add(info.sourceDir);
        if(info.splitSourceDirs!=null)Collections.addAll(paths,info.splitSourceDirs);
        List<Method> matches=new ArrayList<>();
        for(String path:paths)try(DexKitBridge bridge=DexKitBridge.create(path)){
            var result=bridge.findMethod(FindMethod.create().matcher(MethodMatcher.create()
                .returnType("boolean").usingStrings(marker,"isComponentEnable: mSearchAdConfig is null")));
            for(var data:result){Method m=data.getMethodInstance(loader);if(valid(m))matches.add(m);}
        }
        if(matches.size()!=1)throw new NoSuchMethodException(marker+" candidates="+matches.size());
        Method m=matches.get(0);
        if(cache!=null)cache.put(key,m.getDeclaringClass().getName()+"#"+m.getName()+"#"+m.getParameterTypes()[0].getName());
        return m;
    }
}
