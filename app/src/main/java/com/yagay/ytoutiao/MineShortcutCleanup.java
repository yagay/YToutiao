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
    static final String HOT=PREFIX+"MineHotBoardBlockView";
    static final String MINE_BEAN="com.bytedance.minepage.model.mine.MineBean";
    static final String BEAN="com.bytedance.minepage.model.mine.MineBean$ItemListBean";
    static final String FRAGMENT="com.bytedance.minepage.v2.fragment.MineTabFragment";
    static final String PROFILE_FRAGMENT="com.bytedance.minepage.page.profile.NewProfileFragment";
    private final Predicate<String> enabled;
    private final Consumer<String> observed;
    private final BiConsumer<String,String> event;
    private final Map<View,Boolean> mineOwners=new WeakHashMap<>();
    private final Map<View,Binding> bindings=new WeakHashMap<>();
    private final Map<View,Integer> owned=new WeakHashMap<>();
    private final Map<Object,HotBinding> hotBindings=new WeakHashMap<>();
    private final Map<View,CoinBinding> coinBindings=new WeakHashMap<>();
    private record CoinBinding(String first,String second,boolean hidden){}
    private final Supplier<DynamicHookResolver> resolver;
    private record HotBinding(Object original,boolean enabled){}
    private record Binding(Object original,boolean argument,Set<String> selection,Map<String,Integer> removed,boolean allRemoved,boolean hideRow){}
    MineShortcutCleanup(Predicate<String> enabled,Consumer<String> observed,BiConsumer<String,String> event,Supplier<DynamicHookResolver> resolver){this.enabled=enabled;this.observed=observed;this.event=event;this.resolver=resolver;}
    private static boolean main(){return Looper.myLooper()==Looper.getMainLooper();}
    private static boolean coin(View v){return NativePageCleanup.owner(v,COIN);}
    private boolean scoped(View v){return Boolean.TRUE.equals(mineOwners.get(v));}
    static boolean confirmedMineFragment(Object fragment){
        if(fragment==null)return false;
        try{
            if(NativePageCleanup.owner(fragment,FRAGMENT))return Boolean.TRUE.equals(fragment.getClass().getMethod("isMineTabMode").invoke(fragment));
            if(NativePageCleanup.owner(fragment,PROFILE_FRAGMENT))return Boolean.TRUE.equals(NativePageCleanup.field(fragment,"isTabMode"))&&Boolean.TRUE.equals(fragment.getClass().getMethod("isSelfStyle").invoke(fragment));
        }catch(Exception|LinkageError ignored){}
        return false;
    }
    static View fragmentRoot(Object fragment){try{Object view=fragment.getClass().getMethod("getView").invoke(fragment);return view instanceof View v?v:null;}catch(Exception|LinkageError e){return null;}}
    void forgetFragment(Object fragment){
        View root=fragmentRoot(fragment);if(root!=null){for(View v:new ArrayList<>(mineOwners.keySet()))if(v!=null&&descendant(v,root)){restoreOwned(v);mineOwners.remove(v);bindings.remove(v);coinBindings.remove(v);}}
        hotBindings.remove(fragment);
    }
    // MineTabFragment is the verified V2 path. Resolve wrapper views by their unique typed field, not X.* names.
    void markFragment(Object fragment){
        if(!main()||!confirmedMineFragment(fragment))return;
        if(NativePageCleanup.owner(fragment,PROFILE_FRAGMENT)){
            Object view=NativePageCleanup.field(fragment,"functionBlockView");if(view instanceof View v&&NativePageCleanup.owner(v,BLOCK))mineOwners.put(v,true);
            return;
        }
        for(String name:List.of("functionBlock","coinAndFunctionBlock","hotBoardBlock")){
            Object wrapper=NativePageCleanup.field(fragment,name);
            if(wrapper==null)continue;
            String type=name.equals("functionBlock")?BLOCK:name.equals("coinAndFunctionBlock")?COIN:HOT;
            Field field=ReflectiveMembers.uniqueField(wrapper.getClass(),type);
            Object view=ReflectiveMembers.readField(wrapper,field);
            if(view instanceof View v)mineOwners.put(v,true);
        }
    }
    private Set<String> selection(){
        Set<String> result=new HashSet<>();for(String key:MineShortcutRules.KEYS)if(enabled.test(key))result.add(key);return Set.copyOf(result);
    }
    Object prepare(Object target,Object model,boolean argument){
        if(!main()||!(target instanceof View v))return model;
        restoreOwned(v);
        bindings.remove(v);
        if(!scoped(v)||model==null||!model.getClass().getName().equals(BEAN))return model;
        Set<String> selected=selection();
        try{
            Field f=ReflectiveMembers.field(model.getClass(),"signposts");
            if(f==null||f.getType()!=List.class||!(f.get(model) instanceof List<?> source))return model;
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
                    List<?> detached=new ArrayList<>(filtered.items());f.set(copy,detached);
                    if(f.get(copy)!=detached)throw new IllegalStateException("section copy rejected");
                }
            }
            bindings.put(v,new Binding(model,argument,selected,filtered.removed(),!filtered.removed().isEmpty()&&filtered.items().isEmpty(),hideRow));
            return copy;
        }catch(Exception|LinkageError e){
            bindings.remove(v);event.accept("mine:shortcut-contract-error",e.getClass().getSimpleName());return model;
        }
    }
    void after(Object target){
        if(!main()||!(target instanceof View v)||!scoped(v))return;
        Binding binding=bindings.get(v);if(binding==null||binding.removed().isEmpty())return;
        if(!reapply(v))return;
        binding.removed().forEach((key,n)->event.accept(key+":hidden","native shortcut section count="+n));
    }
    boolean reapply(View v){
        Binding b=bindings.get(v);
        if(b==null||!scoped(v))return false;
        if(!b.selection().equals(selection()))return false;
        if(b.hideRow()){
            Object row=NativePageCleanup.field(v,"functionRowContainer");
            if(!(row instanceof View r)||!descendant(r,v))return false;
            hide(r);
            Object dots=NativePageCleanup.field(v,"dotIndexLayout");if(dots instanceof View d&&descendant(d,v))hide(d);
            // Coin visibility may change independently after the shortcut section is bound.
            if(Boolean.FALSE.equals(NativePageCleanup.field(v,"isCoinVisible"))||enabled.test("mine_coin"))hide(v);
            else restoreOne(v);
        }else if(b.allRemoved())hide(v);
        return true;
    }
    void rememberHotBoard(Object fragment,Object model){
        if(!main()||fragment==null||model==null||!model.getClass().getName().equals(MINE_BEAN))return;
        markFragment(fragment);
        Object wrapper=NativePageCleanup.field(fragment,"hotBoardBlock");
        Object target=wrapper==null?null:ReflectiveMembers.readField(wrapper,ReflectiveMembers.uniqueField(wrapper.getClass(),HOT));
        if(target instanceof View v&&scoped(v))hotBindings.put(fragment,new HotBinding(model,enabled.test("mine_chatroom")));
    }
    Object hotBoardResult(Object target,Object model,Object result){
        if(!main()||!(target instanceof View v)||!scoped(v)||!Boolean.TRUE.equals(result))return result;
        Object hotZone=NativePageCleanup.field(model,"hotZone"),title=NativePageCleanup.field(hotZone,"text");
        if(!(title instanceof String s)||!"mine_chatroom".equals(MineShortcutRules.role(s,null)))return result;
        observed.accept("mine_chatroom");
        if(!enabled.test("mine_chatroom"))return result;
        // Verified wrapper consumes this Boolean to hide both the content and its outer section.
        event.accept("mine_chatroom:hidden","native hot-board visibility result");
        return false;
    }
    void rememberCoin(Object target,Object first,Object second){
        if(!main()||!(target instanceof View v)||!scoped(v)||!coin(v))return;
        if(first!=null&&!(first instanceof String)||second!=null&&!(second instanceof String))return;
        coinBindings.put(v,new CoinBinding((String)first,(String)second,enabled.test("mine_coin")));
    }
    Object coinGate(Object target,Object result){
        if(!main()||!(target instanceof View v)||!scoped(v)||!coin(v)||!Boolean.FALSE.equals(result))return result;
        observed.accept("mine_coin");
        if(!enabled.test("mine_coin"))return result;
        event.accept("mine_coin:hidden","native shouldHideCoinRow result");
        return true;
    }
    private Method resolved(String owner,String name,Class<?> result,String...params)throws ReflectiveOperationException{
        DynamicHookResolver r=resolver.get();
        if(r==null)throw new NoSuchMethodException(owner+"#"+name);
        Method m=r.resolve(new DynamicHookResolver.Contract(owner,name,result,params),false,false);
        m.setAccessible(true);return m;
    }
    private void restoreOne(View v){
        Integer prior=owned.remove(v);if(prior!=null&&v.getVisibility()==View.GONE)v.setVisibility(prior);
    }
    private static boolean descendant(View child,View root){for(View p=child;p!=null;p=p.getParent() instanceof View q?q:null)if(p==root)return true;return false;}
    private void hide(View v){if(v.getVisibility()==View.VISIBLE){owned.putIfAbsent(v,View.VISIBLE);v.setVisibility(View.GONE);}}
    private void restoreOwned(View block){
        for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();View v=e.getKey();if(v==null||descendant(v,block)){if(v!=null&&v.getVisibility()==View.GONE)v.setVisibility(e.getValue());it.remove();}}
    }
    void refresh(){
        if(!main())return;
        Set<String> selected=selection();
        for(var entry:new ArrayList<>(coinBindings.entrySet())){
            View v=entry.getKey();CoinBinding b=entry.getValue();
            if(v==null||!v.isAttachedToWindow()||!scoped(v)||b.hidden()==enabled.test("mine_coin"))continue;
            try{resolved(COIN,"setCoinData",void.class,"java.lang.String","java.lang.String").invoke(v,b.first(),b.second());}
            catch(Exception|LinkageError e){event.accept("mine:coin-refresh-error",e.getClass().getSimpleName());}
        }
        for(var entry:new ArrayList<>(bindings.entrySet())){
            View v=entry.getKey();Binding b=entry.getValue();
            if(v==null||!v.isAttachedToWindow()||!scoped(v))continue;
            if(b.selection().equals(selected)){reapply(v);continue;}
            // Rebind the last original unfiltered section through the same verified native entry.
            try{
                String name=coin(v)?"setFunctionData":"setData";
                resolved(coin(v)?COIN:BLOCK,name,void.class,BEAN,"boolean").invoke(v,b.original(),b.argument());
            }catch(Exception|LinkageError e){event.accept("mine:shortcut-refresh-error",e.getClass().getSimpleName());}
        }
        for(var entry:new ArrayList<>(hotBindings.entrySet())){
            Object fragment=entry.getKey();HotBinding b=entry.getValue();
            if(fragment==null||b.enabled()==enabled.test("mine_chatroom"))continue;
            try{
                Object root=fragment.getClass().getMethod("getView").invoke(fragment);
                if(!(root instanceof View v)||!v.isAttachedToWindow())continue;
                resolved(FRAGMENT,"updateHotBoardData",void.class,MINE_BEAN).invoke(fragment,b.original());
            }catch(Exception|LinkageError e){event.accept("mine:hotboard-refresh-error",e.getClass().getSimpleName());}
        }
    }
}
