package com.yagay.ytoutiao;
import android.content.pm.ApplicationInfo;
import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.Predicate;

/** One bounded query implementation for ordinary, search and media semantic hooks. */
final class DexQueries {
    static List<Method> find(ApplicationInfo info,ClassLoader loader,MethodMatcher matcher,Predicate<Method> valid)throws Exception{
        System.loadLibrary("dexkit");
        List<String> paths=new ArrayList<>();paths.add(info.sourceDir);if(info.splitSourceDirs!=null)Collections.addAll(paths,info.splitSourceDirs);
        List<Method> matches=new ArrayList<>();
        for(String path:paths)try(DexKitBridge bridge=DexKitBridge.create(path)){
            var result=bridge.findMethod(FindMethod.create().matcher(matcher));
            for(var data:result){
                Method m=data.getMethodInstance(loader);
                if(valid.test(m)){matches.add(m);if(matches.size()>128)throw new NoSuchMethodException("too many semantic matches");}
            }
        }
        return List.copyOf(matches);
    }
}
