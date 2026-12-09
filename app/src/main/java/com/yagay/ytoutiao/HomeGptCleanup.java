package com.yagay.ytoutiao;

import android.view.View;
import android.widget.FrameLayout;
import java.lang.reflect.Field;

/** Verified independent AI entrance in both native homepage top-bar implementations. */
final class HomeGptCleanup {
    static final String KEY="home_gpt_entrance";
    static final String OWNER="com.android.bytedance.homepage.searchbar.refactor.container.GptEntranceContainer";
    static final String BAR="com.android.bytedance.homepage.searchbar.refactor.HomePageSearchBar";
    static final String RIGHT="com.android.bytedance.homepage.searchbar.HomePageSearchBarRightPartLayout";
    static final String IMPRESSION="com.bytedance.article.common.impression.ImpressionLinearLayout";
    private HomeGptCleanup(){}
    private static boolean within(View child,View root){
        for(View p=child;p!=null;p=p.getParent() instanceof View v?v:null)if(p==root)return true;
        return false;
    }
    private static Class<?> declared(Object owner,String name){
        if(owner!=null)for(Class<?> c=owner.getClass();c!=null;c=c.getSuperclass())if(c.getName().equals(name))return c;
        return null;
    }
    private static View typed(Object owner,String declared,String type){
        Class<?> c=declared(owner,declared);if(c==null)return null;
        Field f=ReflectiveMembers.uniqueField(c,type);
        Object v=ReflectiveMembers.readField(owner,f);return v instanceof View view?view:null;
    }
    static View refactored(Object owner,View parent){
        View v=typed(owner,OWNER,IMPRESSION);if(v==null)return null;
        if(parent!=null)return v!=parent&&within(v,parent)?v:null;
        for(View p=v.getParent() instanceof View view?view:null;p!=null;p=p.getParent() instanceof View view?view:null)
            if(NativePageCleanup.owner(p,BAR))return v;
        return null;
    }
    static View fromBar(Object bar){
        if(!(bar instanceof View root))return null;
        Class<?> c=declared(bar,BAR);if(c==null)return null;
        Object owner=ReflectiveMembers.readField(bar,ReflectiveMembers.uniqueField(c,OWNER));
        return refactored(owner,root);
    }
    static View legacy(Object owner){
        if(!(owner instanceof View parent)||declared(owner,RIGHT)==null)return null;
        Object raw=ReflectiveMembers.readField(owner,"mGptEntranceView");
        if(!(raw instanceof View v)||v==parent||!within(v,parent))return null;
        Object publish=ReflectiveMembers.readField(owner,"mMediaMakerLayout");
        if(publish instanceof View p&&(within(p,v)||within(v,p)))return null;
        // The APK can place the AI view inside a dedicated FrameLayout. Collapse the wrapper
        // only if it is the sole child and a direct child of the right-part layout.
        if(v.getParent() instanceof FrameLayout frame&&frame!=parent&&frame.getParent()==parent
            &&frame.getChildCount()==1&&frame.getChildAt(0)==v
            &&(!(publish instanceof View p)||!within(p,frame)))return frame;
        return v;
    }
}
