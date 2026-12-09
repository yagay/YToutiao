package com.yagay.ytoutiao;
import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.*;

/** Scoped, reversible, bounded runtime fallback. Never removes children or changes host data. */
final class PageCleanup implements Application.ActivityLifecycleCallbacks {
    private static final String MAIN="com.ss.android.article.news.activity.ArticleMainActivity";
    private final Predicate<String> enabled;
    private final Function<String,String> value;
    private final BiConsumer<String,String> event;
    private final Consumer<String> observed;
    private final NativePageCleanup nativePage;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Map<View,Owned> owned=new WeakHashMap<>();
    private final Map<View,String> seen=new WeakHashMap<>();
    private final Map<View,Boolean> mineRoots=new WeakHashMap<>();
    private WeakReference<Activity> active=new WeakReference<>(null);
    private WeakReference<View> decor=new WeakReference<>(null);
    private boolean installed,queued,busy;
    private long revision;
    private final com.yagay.hook.CommonVisibilityGuard drawGuard;
    private int failures;
    private final ViewTreeObserver.OnGlobalLayoutListener layout=this::schedule;
    private record Owned(String key,int visibility,WeakReference<View> label,String text){}
    PageCleanup(Predicate<String> enabled,Function<String,String> value,BiConsumer<String,String> event,Consumer<String> observed,com.yagay.hook.CommonVisibilityGuard drawGuard,Predicate<View> dedicated){
        this.drawGuard=drawGuard;this.enabled=enabled;this.value=value;this.event=event;this.observed=observed;this.nativePage=new NativePageCleanup(enabled,event,observed,dedicated);
    }
    void observeApplication(Application app){if(!installed){app.registerActivityLifecycleCallbacks(this);installed=true;}}
    void attach(Activity a){
        observeApplication(a.getApplication());
        if(active.get()!=a)activate(a);
    }
    void mineRoot(View root){if(root!=null&&Looper.myLooper()==Looper.getMainLooper()){mineRoots.put(root,true);schedule();}}
    void dynamicMineRoot(String key,View root){if(root!=null&&Looper.myLooper()==Looper.getMainLooper()){nativePage.registerDynamicRoot(key,root);nativeBind(root);}}
    void forgetMineRoot(View root){if(root!=null&&Looper.myLooper()==Looper.getMainLooper()){mineRoots.remove(root);nativePage.forgetDynamicRoots(root);releaseRoot(root);schedule();}}
    private static boolean within(View child,View ancestor){for(View v=child;v!=null;v=v.getParent() instanceof View p?p:null)if(v==ancestor)return true;return false;}
    private View confirmedMineRoot(View decor){
        View chosen=null;
        for(View v:new ArrayList<>(mineRoots.keySet()))if(v!=null&&v.isAttachedToWindow()&&v.isShown()&&within(v,decor)){
            if(chosen!=null&&!within(v,chosen)&&!within(chosen,v))return null;
            if(chosen==null||within(chosen,v))chosen=v;
        }
        return chosen;
    }
    void nativeBind(View view){
        if(view==null||Looper.myLooper()!=Looper.getMainLooper())return;
        // Confirm the fragment owner before touching any native card, even before measurement.
        for(View root:new ArrayList<>(mineRoots.keySet()))if(root!=null&&within(view,root)){
            nativePage.bindMine(view);break;
        }
        schedule();
    }
    void refresh(){if(Looper.myLooper()!=Looper.getMainLooper()){main.post(this::refresh);return;}failures=0;restoreDisabled();schedule();}
    private static boolean supported(Activity a){
        return a!=null&&!a.isFinishing()&&(NativePageCleanup.owner(a,MAIN)||NativePageCleanup.owner(a,NativePageCleanup.SETTINGS));
    }
    private void activate(Activity a){
        if(!supported(a))return;
        View root=a.getWindow().getDecorView();
        if(active.get()==a&&decor.get()==root){schedule();return;}
        detach();
        active=new WeakReference<>(a);decor=new WeakReference<>(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(layout);
        drawGuard.watch(root,v->drain());schedule();
    }
    private void detach(){
        View root=decor.get();
        if(root!=null){drawGuard.unwatch(root);if(root.getViewTreeObserver().isAlive())root.getViewTreeObserver().removeOnGlobalLayoutListener(layout);}
        // A paused or covered Activity may still be drawn during its transition. Keep its owned
        // visibility until a confirmed rebind, switch-off or destruction.
        queued=false;active.clear();decor.clear();failures=0;
    }
    private void schedule(){
        View root=decor.get();if(queued||busy||failures>=3||root==null)return;
        queued=true;
        if(root.isAttachedToWindow())root.postInvalidateOnAnimation();
    }
    private boolean drain(){
        if(!queued||busy||failures>=3)return false;
        queued=false;busy=true;
        long own=revision,nativeRevision=nativePage.revision();
        try{scan();failures=0;}
        catch(RuntimeException|LinkageError e){event.accept("page-cleanup:error",e.getClass().getSimpleName());if(++failures>=3)restoreAll();}
        finally{busy=false;}
        boolean changed=own!=revision||nativeRevision!=nativePage.revision();
        if(changed){event.accept("page-cleanup:pre-draw-layout","owned visibility changed before draw");queued=true;}
        return changed;
    }
    private static String label(View v){
        String text=v instanceof TextView t?PageCleanupRules.normalize(t.getText()):"";
        return text.isEmpty()?PageCleanupRules.normalize(v.getContentDescription()):text;
    }
    private boolean traversable(View v){return v.getVisibility()==View.VISIBLE||owned.containsKey(v)||nativePage.ownsAncestor(v);}
    private List<View> collect(View root){
        ArrayList<View> out=new ArrayList<>();ArrayDeque<View> todo=new ArrayDeque<>();todo.add(root);
        while(!todo.isEmpty()&&out.size()<1800){
            View v=todo.removeFirst();if(!traversable(v))continue;out.add(v);
            if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount()&&todo.size()<1800;i++)todo.addLast(g.getChildAt(i));
        }return out;
    }
    private void scan(){
        Activity a=active.get();View root=decor.get();if(a==null||root==null||a.isFinishing())return;
        if(!enabled.test("enabled")){restoreAll();return;}
        restoreDisabled();
        Set<String> custom=new HashSet<>();for(String line:Rules.lines(value.apply("settings_custom_labels")))if(custom.size()<60&&line.length()<=48)custom.add(line);
        if(nativePage.settings(a,root,custom))return;
        // Settings never fall through to generic Activity-name or clickable-label guesses.
        if(NativePageCleanup.owner(a,NativePageCleanup.SETTINGS))return;
        View scoped=confirmedMineRoot(root);
        if(scoped==null)return;
        root=scoped;List<View> nodes=collect(root);boolean mine=true;
        nativePage.mine(nodes,root);
        Set<View> valid=Collections.newSetFromMap(new IdentityHashMap<>());
        for(View v:nodes){
            String t=label(v);if(t.isEmpty()||t.length()>64)continue;
            String key=mine?PageCleanupRules.mine(t):PageCleanupRules.settings(t,custom);
            if(key==null)continue;
            // Shortcuts are handled by their verified native model and not a second owner.
            if(MineShortcutRules.KEYS.contains(key)&&!insideShortcutSection(v,root))continue;
            if(!insideMine(v,root))continue;
            if(nativePage.ownsAncestor(v)||nativePage.dedicatedAncestor(v))continue;
            // Retain owned rows even after GONE collapses their measured size; reject recycled labels.
            View already=ownedTarget(v,key,t);
            if(already!=null&&enabled.test(key)&&!(PageCleanupRules.selection(key)&&(already.isSelected()||v.isSelected()||already.isActivated()||v.isActivated()))){valid.add(already);if(already.getVisibility()==View.VISIBLE)visibility(already,View.GONE);continue;}
            if(!mine&&isToolbar(v,root))continue;
            // Protect page titles and back/entry controls; only hide bounded clickable rows.
            View target=row(v,root,mine);if(target==null)continue;
            if(PageCleanupRules.selection(key)&&(target.isSelected()||v.isSelected()||target.isActivated()||v.isActivated()))continue;
            if(!key.equals(seen.put(v,key)))observed.accept(key);
            if(!enabled.test(key))continue;
            Owned previous=owned.get(target);
            if(previous!=null){if(previous.key().equals(key)&&previous.label().get()==v&&previous.text().equals(t)){valid.add(target);if(target.getVisibility()==View.VISIBLE)visibility(target,View.GONE);}continue;}
            if(target.getVisibility()!=View.VISIBLE)continue;
            valid.add(target);owned.put(target,new Owned(key,target.getVisibility(),new WeakReference<>(v),t));
            visibility(target,View.GONE);event.accept(key+":hidden","scoped exact-label row");
        }
        for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();if(e.getKey()==null||within(e.getKey(),root)&&!valid.contains(e.getKey())){restore(e.getKey(),e.getValue());it.remove();}}
    }
    private static boolean insideShortcutSection(View v,View root){
        for(View p=v;p!=null&&p!=root;p=p.getParent() instanceof View parent?parent:null)
            if(NativePageCleanup.owner(p,MineShortcutCleanup.BLOCK)||NativePageCleanup.owner(p,MineShortcutCleanup.COIN)||NativePageCleanup.owner(p,MineShortcutCleanup.HOT))return true;
        return false;
    }
    private static boolean insideMine(View v,View root){
        for(View p=v;p!=null&&p!=root;p=p.getParent() instanceof View parent?parent:null){
            String name=p.getClass().getName();if(name.startsWith("com.bytedance.minepage.")||name.startsWith("com.ss.android.profile."))return true;
        }return false;
    }
    private View ownedTarget(View label,String key,String text){
        View current=label;for(int depth=0;depth<5&&current!=null;depth++){
            Owned o=owned.get(current);if(o!=null&&o.key().equals(key)&&o.label().get()==label&&o.text().equals(text))return current;
            current=current.getParent() instanceof View p?p:null;
        }return null;
    }
    private static boolean isToolbar(View v,View root){
        int[] here=new int[2],top=new int[2];v.getLocationOnScreen(here);root.getLocationOnScreen(top);
        return here[1]-top[1]<80*v.getResources().getDisplayMetrics().density;
    }
    private View row(View label,View root,boolean mine){
        View current=label;float density=label.getResources().getDisplayMetrics().density;
        for(int depth=0;depth<5&&current!=null&&current!=root;depth++){
            if(current.getHeight()>220*density||current.getWidth()<=0)return null;
            if(current.isClickable()&&current.isEnabled()&&current.getHeight()>0){
                // A row must not own multiple independently selectable feature labels.
                Set<String> roles=new HashSet<>();
                for(View child:collect(current)){
                    String t=label(child);String k=mine?PageCleanupRules.mine(t):PageCleanupRules.settings(t,Set.of());if(k!=null)roles.add(k);
                    if(roles.size()>1)return null;
                }
                return current;
            }
            current=current.getParent() instanceof View p?p:null;
        }return null;
    }
    private void visibility(View v,int value){if(v!=null&&v.getVisibility()!=value){v.setVisibility(value);revision++;}}
    private void restore(View v,Owned o){if(v!=null&&v.getVisibility()==View.GONE)visibility(v,o.visibility());}
    void relinquishNativeRoot(View root){if(Looper.myLooper()==Looper.getMainLooper())releaseRoot(root);}
    private void releaseRoot(View root){
        if(root==null)return;
        nativePage.releaseRoot(root);
        for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();if(e.getKey()==null||within(e.getKey(),root)){restore(e.getKey(),e.getValue());it.remove();}}
        seen.keySet().removeIf(v->v==null||within(v,root));
    }
    private void restoreDisabled(){nativePage.restoreDisabled();for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();if(!enabled.test(e.getValue().key())){restore(e.getKey(),e.getValue());it.remove();}}}
    private void restoreAll(){nativePage.restoreAll();owned.forEach(this::restore);owned.clear();}
    @Override public void onActivityResumed(Activity a){activate(a);}
    @Override public void onActivityPaused(Activity a){}
    @Override public void onActivityDestroyed(Activity a){if(active.get()==a)detach();if(supported(a)||NativePageCleanup.owner(a,MAIN)||NativePageCleanup.owner(a,NativePageCleanup.SETTINGS)){View root=a.getWindow().peekDecorView();releaseRoot(root);if(root!=null)mineRoots.keySet().removeIf(v->v==null||within(v,root));}}
    @Override public void onActivityCreated(Activity a,Bundle b){if(supported(a))activate(a);}
    @Override public void onActivityStarted(Activity a){if(supported(a))activate(a);}
    @Override public void onActivityStopped(Activity a){if(active.get()==a)detach();}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
}
