package com.yagay.ytoutiao;
import android.content.pm.ApplicationInfo;
import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import java.lang.reflect.*;
import java.util.*;

final class SemanticResolver {
    static Method searchGate(ApplicationInfo info,ClassLoader loader,String marker)throws Exception{
        System.loadLibrary("dexkit");
        ArrayList<String> paths=new ArrayList<>();paths.add(info.sourceDir);
        if(info.splitSourceDirs!=null)Collections.addAll(paths,info.splitSourceDirs);
        List<Method> matches=new ArrayList<>();
        for(String path:paths)try(DexKitBridge bridge=DexKitBridge.create(path)){
            var result=bridge.findMethod(FindMethod.create().matcher(MethodMatcher.create()
                .returnType("boolean").usingStrings(marker,"isComponentEnable: mSearchAdConfig is null")));
            for(var data:result){
                Method m=data.getMethodInstance(loader);
                if(m.getReturnType()!=boolean.class||Modifier.isAbstract(m.getModifiers())||Modifier.isStatic(m.getModifiers())||m.getParameterCount()!=1||m.getParameterTypes()[0].isPrimitive())continue;
                matches.add(m);
            }
        }
        if(matches.size()!=1)throw new NoSuchMethodException(marker+" candidates="+matches.size());
        return matches.get(0);
    }
}
