package com.yagay.ytoutiao;

import android.view.View;
import android.widget.FrameLayout;
import java.lang.reflect.Field;

/** The native homepage reward entry is separate from SearchBoxContainer and promotion popups. */
final class HomeLuckyCatCleanup {
    static final String OWNER="com.android.bytedance.homepage.searchbar.refactor.container.LuckyCatContainer";
    static final String BAR="com.android.bytedance.homepage.searchbar.refactor.HomePageSearchBar";
    static final String KEY="home_promotion";
    private HomeLuckyCatCleanup(){}
    private static boolean within(View child,View parent){
        if(parent==null)return false;
        for(View p=child;p!=null;p=p.getParent() instanceof View v?v:null)if(p==parent)return true;
        return false;
    }
    static View root(Object owner,View verifiedParent){
        if(!NativePageCleanup.owner(owner,OWNER))return null;
        Class<?> type=owner.getClass();
        while(type!=null&&!type.getName().equals(OWNER))type=type.getSuperclass();
        if(type==null)return null;
        // APK init(View) resolves this one FrameLayout and passes it to ISearchBarLuckyCatV2.
        // Never use a hardcoded obfuscated field name, the entire search bar, or title text.
        Field field=ReflectiveMembers.uniqueField(type,FrameLayout.class.getName());
        Object raw=ReflectiveMembers.readField(owner,field);
        if(!(raw instanceof FrameLayout frame))return null;
        if(verifiedParent!=null)return frame!=verifiedParent&&within(frame,verifiedParent)?frame:null;
        for(View p=frame;p!=null;p=p.getParent() instanceof View v?v:null)
            if(p!=frame&&NativePageCleanup.owner(p,BAR))return frame;
        return null;
    }
    static View fromBar(Object bar){
        if(!(bar instanceof View view)||!NativePageCleanup.owner(bar,BAR))return null;
        Class<?> type=bar.getClass();
        while(type!=null&&!type.getName().equals(BAR))type=type.getSuperclass();
        if(type==null)return null;
        Object owner=ReflectiveMembers.readField(bar,ReflectiveMembers.uniqueField(type,OWNER));
        return root(owner,view);
    }
}
