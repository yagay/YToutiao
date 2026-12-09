package com.yagay.ytoutiao;
import android.os.Looper;
import android.view.View;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.*;

/** Filter a detached copy at the host's section-binding boundary. No mutation of shared server models. */
final class MineShortcutCleanup {
    static final String PREFIX="com.bytedance.minepage.page.profile.view.";
    static final String BLOCK=PREFIX+"MineFunctionBlockView",COIN=PREFIX+"MineCoinAndFunctionBlockView";
    static final String BEAN="com.bytedance.minepage.model.mine.MineBean$ItemListBean";
    static final String FRAGMENT="com.bytedance.minepage.v2.fragment.MineTabFragment";
    private final Predicate<String> enabled;
    private final Consumer<String> observed;
    private final BiConsumer<String,String> event;
    private final Map<View,Boolean> mineOwners=new WeakHashMap<>();
    private final Map<View,Binding> bindings=new WeakHashMap<>();
    private final Map<View,Integer> owned=new WeakHashMap<>();
    private record Binding(Object original,boolean argument,Set<String> selection,Map<String,Integer> removed,boolean hideRow){}
    MineShortcutCleanup(Predicate<String> enabled,Consumer<String> observed,BiConsumer<String,String> event){this.enabled=enabled;this.observed=observed;this.event=event;}
    private static boolean main(){return Looper.myLooper()==Looper.getMainLooper();}
    private static boolean coin(View v){return NativePageCleanup.owner(v,COIN);}
    private boolean scoped(View v){return Boolean.TRUE.equals(mineOwners.get(v))||Boolean.TRUE.equals(NativePageCleanup.field(v,"isSelfStyle"));}
    // MineTabFragment is the verified V2 path. Resolve wrapper views by their unique typed field, not X.* names.
    void markFragment(Object fragment){
        if(!main()||fragment==null||!NativePageCleanup.owner(fragment,FRAGMENT))return;
        boolean self=false;
        try{Method m=fragment.getClass().getMethod("isMineTabMode");self=Boolean.TRUE.equals(m.invoke(fragment));}
        catch(Exception|LinkageError ignored){self=Boolean.TRUE.equals(NativePageCleanup.field(fragment,"isTabMode"));}
        if(!self)return;
        for(String name:List.of("functionBlock","coinAndFunctionBlock")){
            Object wrapper=NativePageCleanup.field(fragment,name);
            if(wrapper==null)continue;
            String type=name.equals("functionBlock")?BLOCK:COIN;
            Field field=ReflectiveMembers.uniqueField(wrapper.getClass(),type);
            Object view=ReflectiveMembers.readField(wrapper,field);
            if(view instanceof View v)mineOwners.put(v,true);
        }
    }
    private Set<String> selection(){
        Set<String> result=new HashSet<>();for(String key:MineShortcutRules.KEYS)if(enabled.test(key))result.add(key);return Set.copyOf(result);
    }
    Object prepare(Object target,Object model,boolean argument){
        if(!main()||!(target instanceof View v)||model==null||!model.getClass().getName().equals(BEAN))return model;
        restoreOwned(v);
        if(!scoped(v)){bindings.remove(v);return model;}
        Set<String> selected=selection();
        try{
            Field f=ReflectiveMembers.field(model.getClass(),"signposts");
            if(f==null||!(f.get(model) instanceof List<?> source))return model;
            MineShortcutRules.Result filtered=MineShortcutRules.filter(source,item->{
                String key=NativePageCleanup.itemRole(item);if(key!=null)observed.accept(key);return key;
            },selected::contains);
            boolean hideRow=false;
            Object copy=model;
            if(!filtered.removed().isEmpty()){
                // Coin + shortcut hybrid: all-selected must not remove an independently visible coin row.
                // For any coin state, preserve the coin block; hide just the native function row and indicator.
                if(coin(v)&&filtered.items().isEmpty())hideRow=true;
                else{
                    Constructor<?> ctor=model.getClass().getDeclaredConstructor(model.getClass());ctor.setAccessible(true);
                    copy=ctor.newInstance(model);
                    f.set(copy,new ArrayList<>(filtered.items()));
                }
            }
            bindings.put(v,new Binding(model,argument,selected,filtered.removed(),hideRow));
            return copy;
        }catch(Exception|LinkageError e){
            bindings.remove(v);event.accept("mine:shortcut-contract-error",e.getClass().getSimpleName());return model;
        }
    }
    void after(Object target){
        if(!main()||!(target instanceof View v)||!scoped(v))return;
        Binding binding=bindings.get(v);if(binding==null||binding.removed().isEmpty())return;
        if(binding.hideRow()){
            Object row=NativePageCleanup.field(v,"functionRowContainer");
            if(!(row instanceof View r)||!descendant(r,v))return;
            hide(r);
            Object dots=NativePageCleanup.field(v,"dotIndexLayout");if(dots instanceof View d&&descendant(d,v))hide(d);
            // Entire hybrid can collapse only if the native coin state explicitly says not visible.
            if(Boolean.FALSE.equals(NativePageCleanup.field(v,"isCoinVisible")))hide(v);
        }
        binding.removed().forEach((key,n)->event.accept(key+":hidden","native shortcut section count="+n));
    }
    private static boolean descendant(View child,View root){for(View p=child;p!=null;p=p.getParent() instanceof View q?q:null)if(p==root)return true;return false;}
    private void hide(View v){if(v.getVisibility()==View.VISIBLE){owned.putIfAbsent(v,View.VISIBLE);v.setVisibility(View.GONE);}}
    private void restoreOwned(View block){
        for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();View v=e.getKey();if(v==null||descendant(v,block)){if(v!=null&&v.getVisibility()==View.GONE)v.setVisibility(e.getValue());it.remove();}}
    }
    void refresh(){
        if(!main())return;
        Set<String> selected=selection();
        for(var entry:new ArrayList<>(bindings.entrySet())){
            View v=entry.getKey();Binding b=entry.getValue();
            if(v==null||!v.isAttachedToWindow()||!scoped(v))continue;
            if(b.selection().equals(selected)){if(b.hideRow())after(v);continue;}
            // Rebind the last original unfiltered section through the same verified native entry.
            try{
                String name=coin(v)?"setFunctionData":"setData";
                Class<?> owner=v.getClass();Method m=null;
                for(Class<?> c=owner;c!=null&&m==null;c=c.getSuperclass())try{m=c.getDeclaredMethod(name,b.original().getClass(),boolean.class);}catch(NoSuchMethodException ignored){}
                if(m==null||m.getReturnType()!=void.class)continue;
                m.setAccessible(true);m.invoke(v,b.original(),b.argument());
            }catch(Exception|LinkageError e){event.accept("mine:shortcut-refresh-error",e.getClass().getSimpleName());}
        }
    }
}
