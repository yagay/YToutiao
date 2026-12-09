package com.yagay.ytoutiao;

import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import java.lang.reflect.*;
import java.util.function.BiConsumer;

/** Capture only verified fragment-owned native dynamic roots, never guess from text or X.* names. */
final class MineDynamicRegions {
    private MineDynamicRegions(){}
    private static final java.util.Map<Object,java.lang.ref.WeakReference<View>> MARKETING_ROOTS=new java.util.WeakHashMap<>();
    static final String TASK_PRESENTER="com.bytedance.minepage.page.profile.presenter.PostTaskPresenter";
    static final String TASK_LAYOUT="com.bytedance.minepage.page.profile.view.NewPostTaskLayout";
    static final String GAME_LYNX="com.bytedance.toutiao.cross_platform.lizard.lynx.core.container.LizardLynxView";
    private static View typedView(Object object,String type){
        if(object==null)return null;
        Object v=ReflectiveMembers.readField(object,ReflectiveMembers.uniqueField(object.getClass(),type));
        return v instanceof View view?view:null;
    }
    private static boolean within(View child,View root){
        for(View p=child;p!=null;p=p.getParent() instanceof View v?v:null)if(p==root)return true;
        return false;
    }
    private static void emit(View root,View target,String role,BiConsumer<String,View> sink){
        if(target!=null&&target!=root&&within(target,root))sink.accept(role,target);
    }
    static void capture(Object fragment,BiConsumer<String,View> sink){
        if(!MineShortcutCleanup.confirmedMineFragment(fragment)||!NativePageCleanup.owner(fragment,MineShortcutCleanup.FRAGMENT))return;
        View root=MineShortcutCleanup.fragmentRoot(fragment);
        if(root==null)return;
        for(String name:new String[]{"gameBlock1","gameBlock2"}){
            Object wrapper=ReflectiveMembers.readField(fragment,name);
            if(wrapper==null||ReflectiveMembers.uniqueField(wrapper.getClass(),GAME_LYNX)==null)continue;
            View outer=typedView(wrapper,LinearLayout.class.getName());
            View inner=typedView(wrapper,FrameLayout.class.getName());
            if(outer!=null&&inner!=null&&within(inner,outer))emit(root,outer,"mine_games",sink);
        }
        Object marketing=ReflectiveMembers.readField(fragment,"marketingZoneBlock");
        if(marketing==null)return;
        MARKETING_ROOTS.put(marketing,new java.lang.ref.WeakReference<>(root));
        captureMarketing(marketing,sink);
    }
    static void captureMarketing(Object marketing,BiConsumer<String,View> sink){
        if(marketing==null)return;
        var ref=MARKETING_ROOTS.get(marketing);View root=ref==null?null:ref.get();
        if(root==null)return;
        // MarketingZone also owns mall, AI and audio: NEVER collapse the shared FrameLayout.
        Object presenter=ReflectiveMembers.readField(marketing,ReflectiveMembers.uniqueField(marketing.getClass(),TASK_PRESENTER));
        emit(root,typedView(presenter,FrameLayout.class.getName()),"mine_tasks",sink);
        // The second task presenter is obfuscated; identify by its unique native NewPostTaskLayout field.
        Object selected=null;
        for(Field field:marketing.getClass().getDeclaredFields()){
            if(Modifier.isStatic(field.getModifiers())||!field.getType().getName().startsWith("X."))continue;
            Class<?> type=field.getType();
            if(ReflectiveMembers.uniqueField(type,TASK_LAYOUT)==null||ReflectiveMembers.uniqueField(type,FrameLayout.class.getName())==null)continue;
            if(selected!=null)return;
            selected=ReflectiveMembers.readField(marketing,ReflectiveMembers.field(marketing.getClass(),field.getName()));
        }
        emit(root,typedView(selected,FrameLayout.class.getName()),"mine_tasks",sink);
    }
}
