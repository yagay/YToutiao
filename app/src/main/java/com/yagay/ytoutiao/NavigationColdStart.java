package com.yagay.ytoutiao;

import android.view.View;
import java.lang.reflect.*;
import java.util.*;

/** Cold bind and index-model consistency for the native 17.6.9 tab provider. */
final class NavigationColdStart {
    static final String PROVIDER="com.ss.android.article.base.feature.main.presenter.interactors.tabs.container.TabProviderContainer";
    static final String BASE="com.ss.android.article.base.feature.main.presenter.interactors.tabs.container.base.TabBaseFrameContainer";
    static final String PARAM="com.ss.android.article.base.feature.main.presenter.interactors.tabs.TabsParam";
    static final String INDICATOR="com.ss.android.article.base.feature.main.presenter.interactors.tabs.indicator.MainTabIndicator";
    static final String HOST="com.ss.android.article.common.view.SSTabHost";
    static final String SERVICE="com.android.bytedance.homepage.service.tab.TabCommonServiceImpl";
    static final String MODEL="com.toutiao.kmp.tab.model.TabDataModel";
    private NavigationColdStart(){}
    static Method unique(Class<?> owner,Class<?>... params)throws NoSuchMethodException{
        Method found=null;
        for(Method m:owner.getDeclaredMethods()){
            if(m.getReturnType()!=void.class||Modifier.isStatic(m.getModifiers())||Modifier.isAbstract(m.getModifiers())||m.isBridge()||m.isSynthetic()||!Arrays.equals(params,m.getParameterTypes()))continue;
            if(found!=null)throw new NoSuchMethodException("ambiguous native tab binding");
            found=m;
        }
        if(found==null)throw new NoSuchMethodException("native tab binding missing");
        found.setAccessible(true);return found;
    }
    static List<String> ids(Object raw){
        if(!(raw instanceof List<?> list)||list.size()>64)return null;
        List<String> result=new ArrayList<>(list.size());
        for(Object v:list){if(!(v instanceof String id)||id.isBlank()||result.contains(id))return null;result.add(id);}
        return result;
    }
    static Object param(Object provider){
        for(Class<?> c=provider.getClass();c!=null;c=c.getSuperclass())if(c.getName().equals(BASE))
            return ReflectiveMembers.readField(provider,ReflectiveMembers.uniqueField(c,PARAM));
        return null;
    }
    static Object host(Object param){return param==null?null:ReflectiveMembers.readField(param,ReflectiveMembers.uniqueField(param.getClass(),HOST));}
    static List<String> bound(Object host)throws ReflectiveOperationException{
        if(host==null)return null;
        Method m=ReflectiveMembers.getter(host.getClass(),"getTabList","java.util.List");
        return m==null?null:ids(m.invoke(host));
    }
    static String selected(Object host,String fallback){
        if(host!=null){
            try{Method m=ReflectiveMembers.getter(host.getClass(),"getCurrentTabTag","java.lang.String");
                Object v=m==null?null:m.invoke(host);if(v instanceof String s&&!s.isEmpty())return s;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            Object restored=ReflectiveMembers.readField(host,"curTabTagFromRestoration");
            if(restored instanceof String s&&!s.isEmpty())return s;
        }
        return fallback;
    }
    static boolean canResize(Object array,int original,int next){
        if(array==null||!array.getClass().isArray()||next<=0||next>original)return false;
        int count=Array.getLength(array);if(count!=original&&count!=next)return false;
        for(int i=0;i<count;i++)if(Array.get(array,i)!=null)return false;
        return true;
    }
    static boolean resizeEmpty(Object param,int original,int next)throws ReflectiveOperationException{
        if(param==null)return false;
        Field f=ReflectiveMembers.uniqueField(param.getClass(),"[L"+INDICATOR+";");
        if(f==null)return false;
        Object array=f.get(param);if(!canResize(array,original,next))return false;
        if(Array.getLength(array)!=next)f.set(param,Array.newInstance(array.getClass().getComponentType(),next));
        return true;
    }
    static boolean verified(List<String> expected,List<String> actual){return expected!=null&&!expected.isEmpty()&&expected.equals(actual);}
}
