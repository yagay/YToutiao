package com.yagay.ytoutiao;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;

/** Own the current APK's complete HotBoardBlock container, including its dividers.
 * Discover its obfuscated owner from MineTabFragment.hotBoardBlock, never from a saved X.* name.
 */
final class MineChatroomCleanup {
    private final Predicate<String> enabled;
    private final Consumer<String> observed;
    private final BiConsumer<String,String> event;
    private final Map<View,Entry> cards=new WeakHashMap<>();
    private static final class Entry {
        final java.lang.ref.WeakReference<View> content;
        boolean matches; Integer baseline;
        Entry(View content,boolean matches){this.content=new java.lang.ref.WeakReference<>(content);this.matches=matches;}
    }
    MineChatroomCleanup(Predicate<String> enabled,Consumer<String> observed,BiConsumer<String,String> event){
        this.enabled=enabled;this.observed=observed;this.event=event;
    }
    static Method bindingMethod(ClassLoader loader)throws ReflectiveOperationException{
        Class<?> fragment=Class.forName(MineShortcutCleanup.FRAGMENT,false,loader);
        Field field=ReflectiveMembers.field(fragment,"hotBoardBlock");
        if(field==null)throw new NoSuchFieldException("MineTabFragment.hotBoardBlock");
        Class<?> wrapper=field.getType();
        if(ReflectiveMembers.uniqueField(wrapper,MineShortcutCleanup.HOT)==null||
           ReflectiveMembers.uniqueField(wrapper,LinearLayout.class.getName())==null)
            throw new NoSuchFieldException("hot-board content or outer container");
        Method selected=null;
        for(Method m:wrapper.getDeclaredMethods()){
            if(Modifier.isStatic(m.getModifiers())||Modifier.isAbstract(m.getModifiers())||m.isBridge()||m.isSynthetic()||
               m.getReturnType()!=void.class||m.getParameterCount()!=1||
               !m.getParameterTypes()[0].getName().equals(MineShortcutCleanup.MINE_BEAN))continue;
            if(selected!=null)throw new NoSuchMethodException("ambiguous HotBoardBlock binding");
            selected=m;
        }
        if(selected==null)throw new NoSuchMethodException("HotBoardBlock.bind(MineBean)");
        return selected;
    }
    private static boolean main(){return Looper.myLooper()==Looper.getMainLooper();}
    private static boolean descendant(View child,View root){
        for(View p=child;p!=null;p=p.getParent() instanceof View v?v:null)if(p==root)return true;
        return false;
    }
    private static View fieldView(Object wrapper,String type){
        if(wrapper==null)return null;
        Object v=ReflectiveMembers.readField(wrapper,ReflectiveMembers.uniqueField(wrapper.getClass(),type));
        return v instanceof View view?view:null;
    }
    private static View outer(Object wrapper){
        View content=fieldView(wrapper,MineShortcutCleanup.HOT),outer=fieldView(wrapper,LinearLayout.class.getName());
        return content!=null&&outer!=null&&content!=outer&&descendant(content,outer)?outer:null;
    }
    private static boolean nativeTitle(View content){
        Object v=NativePageCleanup.field(content,"titleView");
        return v instanceof TextView t&&MineChatroomRules.matches(t.getText());
    }
    private static boolean modelTitle(Object bean){
        Object zone=NativePageCleanup.field(bean,"hotZone");
        Object title=NativePageCleanup.field(zone,"text");
        return title instanceof CharSequence text&&MineChatroomRules.matches(text);
    }
    void beforeBind(Object wrapper){
        if(!main())return;
        View outer=outer(wrapper);
        if(outer!=null){Entry old=cards.remove(outer);if(old!=null)restore(outer,old);}
    }
    void afterBind(Object wrapper,Object bean){
        if(!main())return;
        View root=outer(wrapper),content=fieldView(wrapper,MineShortcutCleanup.HOT);
        if(root==null||content==null){event.accept("mine:chatroom-unresolved","native outer container unavailable");return;}
        boolean match=modelTitle(bean)||nativeTitle(content);
        if(!match)return;
        observed.accept("mine_chatroom");
        Entry entry=new Entry(content,true);cards.put(root,entry);apply(root,entry);
    }
    private void apply(View root,Entry entry){
        View content=entry.content.get();
        if(content==null||!descendant(content,root)||!entry.matches||!enabled.test("mine_chatroom")){
            restore(root,entry);return;
        }
        if(root.getVisibility()!=View.GONE){
            if(entry.baseline==null)entry.baseline=root.getVisibility();
            root.setVisibility(View.GONE);
            event.accept("mine_chatroom:hidden","complete native HotBoardBlock container");
            event.accept("mine:chatroom-hotboard-hidden","native hotboard");
        }
    }
    private static void restore(View root,Entry entry){
        if(entry.baseline!=null&&root.getVisibility()==View.GONE)root.setVisibility(entry.baseline);
        entry.baseline=null;
    }
    void refresh(){
        if(!main())return;
        for(var item:new ArrayList<>(cards.entrySet())){
            View root=item.getKey();Entry entry=item.getValue();
            if(root==null)continue;
            if(!enabled.test("mine_chatroom"))restore(root,entry);
            else if(root.isAttachedToWindow())apply(root,entry);
        }
    }
    // Used by confirmed Mine-page view scan only when the outer wrapper was not captured.
    boolean owns(View content){
        for(var entry:cards.entrySet())if(entry.getValue().content.get()==content)return true;
        return false;
    }
}
