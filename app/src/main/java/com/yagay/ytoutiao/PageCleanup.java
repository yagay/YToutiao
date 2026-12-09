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
    private int scanGeneration;
    private WeakReference<View> pendingDraw=new WeakReference<>(null);
    private final ViewTreeObserver.OnPreDrawListener preDraw=()->{drain();return true;};
    private int failures;
    private final ViewTreeObserver.OnGlobalLayoutListener layout=this::schedule;
    private record Owned(String key,int visibility,WeakReference<View> label,String text){}
    PageCleanup(Predicate<String> enabled,Function<String,String> value,BiConsumer<String,String> event,Consumer<String> observed){
        this.enabled=enabled;this.value=value;this.event=event;this.observed=observed;this.nativePage=new NativePageCleanup(enabled,event,observed);
    }
    void observeApplication(Application app){if(!installed){app.registerActivityLifecycleCallbacks(this);installed=true;}}
    void attach(Activity a){
        observeApplication(a.getApplication());
        if(active.get()!=a)activate(a);
    }
    void mineRoot(View root){if(root!=null&&Looper.myLooper()==Looper.getMainLooper()){mineRoots.put(root,true);schedule();}}
    void dynamicMineRoot(String key,View root){if(root!=null&&Looper.myLooper()==Looper.getMainLooper()){nativePage.registerDynamicRoot(key,root);schedule();}}
    void forgetMineRoot(View root){if(root!=null&&Looper.myLooper()==Looper.getMainLooper()){mineRoots.remove(root);nativePage.forgetDynamicRoots(root);schedule();}}
    private static boolean within(View child,View ancestor){for(View v=child;v!=null;v=v.getParent() instanceof View p?p:null)if(v==ancestor)return true;return false;}
    private View confirmedMineRoot(View decor){
        View chosen=null;android.graphics.Rect visible=new android.graphics.Rect();
        for(View v:new ArrayList<>(mineRoots.keySet()))if(v!=null&&v.isAttachedToWindow()&&v.isShown()&&within(v,decor)&&v.getGlobalVisibleRect(visible)&&!visible.isEmpty()){
            if(chosen!=null&&!within(v,chosen)&&!within(chosen,v))return null;
            if(chosen==null||within(chosen,v))chosen=v;
        }
        return chosen;
    }
    void refresh(){if(Looper.myLooper()!=Looper.getMainLooper()){main.post(this::refresh);return;}failures=0;restoreDisabled();schedule();}
    private void activate(Activity a){
        detach();if(a==null||a.isFinishing())return;
        String name=a.getClass().getName();
        if(!NativePageCleanup.owner(a,MAIN)&&!NativePageCleanup.owner(a,NativePageCleanup.SETTINGS))return;
        View root=a.getWindow().getDecorView();active=new WeakReference<>(a);decor=new WeakReference<>(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(layout);schedule();
    }
    private void detach(){
        View root=decor.get();if(root!=null&&root.getViewTreeObserver().isAlive())root.getViewTreeObserver().removeOnGlobalLayoutListener(layout);
        cancelScheduled();restoreAll();seen.clear();active.clear();decor.clear();failures=0;
    }
    private void cancelScheduled(){
        queued=false;scanGeneration++;
        View root=pendingDraw.get();pendingDraw.clear();
        if(root!=null&&root.getViewTreeObserver().isAlive())root.getViewTreeObserver().removeOnPreDrawListener(preDraw);
    }
    private void schedule(){
        View root=decor.get();if(queued||busy||failures>=3||root==null)return;
        queued=true;int token=++scanGeneration;
        // One-shot pre-draw pass after a native bind or layout change, not a per-frame hook.
        if(root.getViewTreeObserver().isAlive()){
            pendingDraw=new WeakReference<>(root);root.getViewTreeObserver().addOnPreDrawListener(preDraw);
        }
        main.postDelayed(()->{if(queued&&token==scanGeneration)drain();},120);
    }
    private void drain(){
        if(!queued)return;cancelScheduled();
        if(busy||failures>=3)return;
        busy=true;try{scan();failures=0;}
        catch(RuntimeException|LinkageError e){event.accept("page-cleanup:error",e.getClass().getSimpleName());if(++failures>=3)restoreAll();}
        finally{busy=false;}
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
        Activity a=active.get();View root=decor.get();if(a==null||root==null||a.isFinishing()){restoreAll();return;}
        if(!enabled.test("enabled")){restoreAll();return;}
        restoreDisabled();
        Set<String> custom=new HashSet<>();for(String line:Rules.lines(value.apply("settings_custom_labels")))if(custom.size()<60&&line.length()<=48)custom.add(line);
        if(nativePage.settings(a,root,custom)){owned.forEach(PageCleanup::restore);owned.clear();return;}
        // Settings never fall through to generic Activity-name or clickable-label guesses.
        if(NativePageCleanup.owner(a,NativePageCleanup.SETTINGS)){restoreAll();return;}
        View scoped=confirmedMineRoot(root);
        if(scoped==null){restoreAll();return;}
        root=scoped;List<View> nodes=collect(root);boolean mine=true;
        nativePage.mine(nodes);
        Set<View> valid=Collections.newSetFromMap(new IdentityHashMap<>());
        for(View v:nodes){
            String t=label(v);if(t.isEmpty()||t.length()>64)continue;
            String key=mine?PageCleanupRules.mine(t):PageCleanupRules.settings(t,custom);
            if(key==null)continue;
            // Shortcuts are handled by their verified native model and not a second owner.
            if(MineShortcutRules.KEYS.contains(key)&&!insideShortcutSection(v,root))continue;
            if(!insideMine(v,root))continue;
            if(nativePage.ownsAncestor(v))continue;
            // Retain owned rows even after GONE collapses their measured size; reject recycled labels.
            View already=ownedTarget(v,key,t);
            if(already!=null&&enabled.test(key)&&!(PageCleanupRules.selection(key)&&(already.isSelected()||v.isSelected()||already.isActivated()||v.isActivated()))){valid.add(already);if(already.getVisibility()==View.VISIBLE)already.setVisibility(View.GONE);continue;}
            if(!mine&&isToolbar(v,root))continue;
            // Protect page titles and back/entry controls; only hide bounded clickable rows.
            View target=row(v,root,mine);if(target==null)continue;
            if(PageCleanupRules.selection(key)&&(target.isSelected()||v.isSelected()||target.isActivated()||v.isActivated()))continue;
            if(!key.equals(seen.put(v,key)))observed.accept(key);
            if(!enabled.test(key))continue;
            Owned previous=owned.get(target);
            if(previous!=null){if(previous.key().equals(key)&&previous.label().get()==v&&previous.text().equals(t)){valid.add(target);if(target.getVisibility()==View.VISIBLE)target.setVisibility(View.GONE);}continue;}
            if(target.getVisibility()!=View.VISIBLE)continue;
            valid.add(target);owned.put(target,new Owned(key,target.getVisibility(),new WeakReference<>(v),t));
            target.setVisibility(View.GONE);event.accept(key+":hidden","scoped exact-label row");
        }
        for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();if(!valid.contains(e.getKey())){restore(e.getKey(),e.getValue());it.remove();}}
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
    private static void restore(View v,Owned o){if(v!=null&&v.getVisibility()==View.GONE)v.setVisibility(o.visibility());}
    private void restoreDisabled(){nativePage.restoreDisabled();for(var it=owned.entrySet().iterator();it.hasNext();){var e=it.next();if(!enabled.test(e.getValue().key())){restore(e.getKey(),e.getValue());it.remove();}}}
    private void restoreAll(){nativePage.restoreAll();owned.forEach(PageCleanup::restore);owned.clear();}
    @Override public void onActivityResumed(Activity a){activate(a);}
    @Override public void onActivityPaused(Activity a){if(active.get()==a)detach();}
    @Override public void onActivityDestroyed(Activity a){if(active.get()==a)detach();}
    @Override public void onActivityCreated(Activity a,Bundle b){}
    @Override public void onActivityStarted(Activity a){}
    @Override public void onActivityStopped(Activity a){}
    @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
}
