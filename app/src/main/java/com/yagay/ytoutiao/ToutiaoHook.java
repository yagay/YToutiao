package com.yagay.ytoutiao;

import android.app.Application;
import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;
import io.github.libxposed.api.XposedInterface;
import com.yagay.hook.FailureFuse;
import com.yagay.hook.HookRepairEngine;
import com.yagay.hook.VerifiedResolution;
import org.luckypray.dexkit.DexKitBridge;
import org.luckypray.dexkit.query.FindMethod;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class ToutiaoHook extends XposedModule {
    private static final String TAG="YToutiao";
    private static final String HOST="com.ss.android.article.news";
    private static final String MAIN=HOST+".activity.ArticleMainActivity";
    private static final String SPLASH=HOST+".activity.components.TTMASplashTopViewComponent";
    private static final String DETAIL="com.ss.android.detail.feature.detail2.ad.view.DetailAdLayout";
    private static final String KMP_DETAIL="com.bytedance.ugc.article.detail.kmp.impl.ad.ArticleDetailAdLayoutKmpWrapper";
    private static final String BG="com.ss.android.video.service.BackgroundPlayServiceImpl";
    private SharedPreferences prefs;
    private ContentAdapter adapter;
    private ClassLoader loader;
    private ApplicationInfo appInfo;
    private boolean started;
    private volatile SharedPreferences.OnSharedPreferenceChangeListener listener;
    private ResolutionCache diskCache;
    private final ThreadLocal<Integer> videoFeedDepth=ThreadLocal.withInitial(()->0);
    private volatile String currentTab="";
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Map<String,Method> resolutions=new ConcurrentHashMap<>();
    private final Map<String,AtomicInteger> counts=new ConcurrentHashMap<>();
    private final Map<Object,Boolean> skipped=Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<View,Integer> hiddenViews=Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<TextView,Boolean> selectable=Collections.synchronizedMap(new WeakHashMap<>());
    private final HookRepairEngine engine=new HookRepairEngine(r->main.postDelayed(r,500),s->Log.i(TAG,s));
    private final Set<String> installed=new HashSet<>();
    private boolean flag(String key){return prefs!=null && prefs.getBoolean(key,false);}
    private boolean enabled(String key){return flag("enabled")&&flag(key);}
    private String value(String key){return prefs==null?"":prefs.getString(key,"");}
    private Rules.Config config(){return new Rules.Config(flag("enabled"),flag("feed_ads"),flag("live"),flag("video"),flag("wenda"),flag("keywords_enabled")?value("keywords"):"",flag("authors_enabled")?value("authors"):"",flag("allow_empty"));}
    private void event(String key,String info){
        int n=counts.computeIfAbsent(key,k->new AtomicInteger()).incrementAndGet();
        if(n==1 || (flag("diagnostics")&&(n<=20||n%100==0)))Log.i(TAG,key+" count="+n+" "+info);
    }
    @Override public synchronized void onPackageReady(XposedModuleInterface.PackageReadyParam p){
        if(!HOST.equals(p.getPackageName()) || !p.isFirstPackage() || started || !HOST.equals(Application.getProcessName()))return;
        started=true;loader=p.getClassLoader();appInfo=p.getApplicationInfo();diskCache=new ResolutionCache(appInfo);
        try{prefs=getRemotePreferences(Rules.GROUP);}catch(Exception e){Log.w(TAG,"Remote preferences unavailable",e);return;}
        try{adapter=new ContentAdapter(loader);}catch(Exception|LinkageError e){Log.w(TAG,"Content model unmatched",e);}
        installFeed("com.bytedance.article.feed.data.TTFeedViewModel");
        installFeed("com.bytedance.news.feedbiz.data.CommonFeedViewModel");
        installVideoFeed();installAds();installNavigation();installReading();installPlayback();
        Log.i(TAG,"Ready: "+engine.summary());
        try{listener=(p0,k)->{
            if(k==null||k.equals("enabled")||k.equals("article_ads")||k.equals("read_select"))main.post(this::restoreOwnedViews);
            if("diagnostics".equals(k))Log.i(TAG,engine.summary());
        };prefs.registerOnSharedPreferenceChangeListener(listener);}catch(Exception e){Log.w(TAG,"Preference listener unavailable",e);}
    }
    private record Spec(String owner,String name,Class<?> result,String... params){
        String key(){return owner+"#"+name+Arrays.toString(params);}
        boolean valid(Method m){return m!=null&&m.getDeclaringClass().getName().equals(owner)&&m.getName().equals(name)&&m.getReturnType()==result&&!Modifier.isAbstract(m.getModifiers())&&!m.isBridge()&&Arrays.equals(Arrays.stream(m.getParameterTypes()).map(Class::getName).toArray(String[]::new),params);}
    }
    private Method exactMethod(Spec s)throws ReflectiveOperationException{
        Class<?> c=Class.forName(s.owner(),false,loader);Method found=null;
        for(Method m:c.getDeclaredMethods())if(s.valid(m)){if(found!=null)throw new NoSuchMethodException("ambiguous "+s.key());found=m;}
        if(found==null)throw new NoSuchMethodException(s.key());return found;
    }
    private Method resolve(Spec spec,boolean force)throws ReflectiveOperationException{
        return VerifiedResolution.resolve(force,()->{
            Method m=resolutions.get(spec.key());if(m!=null)return m;
            if(diskCache!=null&&diskCache.contains(spec.key()))try{return exactMethod(spec);}catch(ReflectiveOperationException|LinkageError ignored){}
            return null;
        },()->{resolutions.remove(spec.key());if(diskCache!=null)diskCache.remove(spec.key());},m->{resolutions.put(spec.key(),m);if(diskCache!=null)diskCache.put(spec.key());},()->{
            Class<?> c=Class.forName(spec.owner(),false,loader);
            List<Method> exact=new ArrayList<>();
            for(Method m:c.getDeclaredMethods())if(spec.valid(m))exact.add(m);
            if(exact.size()==1)return exact.get(0);
            // DexKit scans only a named owner/method and exact types; never guesses a renamed method by shape alone.
            if(exact.size()>1)throw new NoSuchMethodException("ambiguous "+spec.key());
            try{
                System.loadLibrary("dexkit");
                List<Method> results=new ArrayList<>();
                ArrayList<String> paths=new ArrayList<>();paths.add(appInfo.sourceDir);
                if(appInfo.splitSourceDirs!=null)Collections.addAll(paths,appInfo.splitSourceDirs);
                for(String path:paths)try(DexKitBridge bridge=DexKitBridge.create(path)){
                    var found=bridge.findMethod(FindMethod.create().matcher(MethodMatcher.create().declaredClass(spec.owner()).name(spec.name()).returnType(spec.result().getName()).paramTypes(spec.params())));
                    for(var data:found){Method m=data.getMethodInstance(loader);if(spec.valid(m))results.add(m);}
                }
                if(results.size()==1)return results.get(0);
            }catch(Exception|LinkageError ex){Log.w(TAG,"DexKit resolution unavailable "+spec.key(),ex);}
            throw new NoSuchMethodException(spec.key());
        },spec::valid).value();
    }
    private interface Before{Object[] run(XposedInterface.Chain c)throws Throwable;}
    private interface After{Object run(XposedInterface.Chain c,Object original)throws Throwable;}
    private void register(String id,Spec s,Before before,After after){
        if(!installed.add(s.key()))return;
        try{
            engine.install(id,(failed,repairing)->{
                Method m=resolve(s,repairing);FailureFuse fuse=new FailureFuse(3);
                var handle=hook(m).intercept(c->{
                    Object[] args=null;
                    if(!fuse.open()&&before!=null)try{args=before.run(c);fuse.success();}catch(Exception|LinkageError e){if(fuse.failure())failed.run();event(id+":error",e.getClass().getSimpleName());}
                    Object original=args==null?c.proceed():c.proceed(args);
                    if(!fuse.open()&&after!=null)try{Object next=after.run(c,original);fuse.success();return next;}catch(Exception|LinkageError e){if(fuse.failure())failed.run();event(id+":error",e.getClass().getSimpleName());}
                    return original;
                });
                Log.i(TAG,"Matched "+id+" "+m.toGenericString());return handle::unhook;
            },flag("auto_repair"));
        }catch(Exception|LinkageError e){installed.remove(s.key());Log.w(TAG,"Unmatched "+id,e);}
    }
    private void installFeed(String owner){
        register("feed:"+owner,new Spec(owner,"onArticleListReceived",void.class,"java.util.List","boolean","com.bytedance.android.xfeed.query.ResponseEntity"),c->{
            Rules.Config cfg=config();if(adapter==null||!cfg.enabled()||!(c.getArg(0) instanceof List<?> list))return null;
            List<?> result=Rules.filtered(list,o->shouldDrop(cfg,o),cfg.allowEmpty());
            event("feed:seen","size="+list.size());
            if(result==list)return null;
            Object[] args=c.getArgs().toArray();args[0]=result;event("feed:removed","count="+(list.size()-result.size()));return args;
        },null);
    }
    private boolean shouldDrop(Rules.Config cfg,Object value){
        Rules.Item i=adapter.adapt(value);
        return cfg.matches(i)||i.recognized()&&i.types().stream().anyMatch(this::flag);
    }
    private void installVideoFeed(){
        Spec presenter=new Spec("com.bytedance.smallvideo.feed.presenter.TiktokFeedPresenter","b2",void.class,"boolean","com.bytedance.smallvideo.depend.feed.IFeedResponse");
        try{
            resolve(presenter,false);
            if(installed.add(presenter.key())){
                engine.install("video:feed-scope",(failed,repairing)->{
                    var handle=hook(resolve(presenter,repairing)).intercept(c->{
                        int depth=videoFeedDepth.get();videoFeedDepth.set(depth+1);
                        try{return c.proceed();}finally{if(depth==0)videoFeedDepth.remove();else videoFeedDepth.set(depth);}
                    });return handle::unhook;
                },false);
            }
            register("video:feed-list",new Spec("X.Kn3","getData",List.class),null,(c,r)->{
                Rules.Config cfg=config();
                if(videoFeedDepth.get()==0||!cfg.enabled()||adapter==null||!(r instanceof List<?> list))return r;
                List<?> result=Rules.filtered(list,o->shouldDrop(cfg,o),cfg.allowEmpty());
                if(result!=list)event("video:feed-removed","count="+(list.size()-result.size()));
                return result;
            });
        }catch(Exception|LinkageError ex){Log.w(TAG,"Short video feed unavailable",ex);}
    }
    private void installAds(){
        register("splash",new Spec(SPLASH,"tryShowSplashTopView",void.class,"boolean"),null,(c,r)->{
            if(!enabled("splash_ads"))return r;
            Object target=c.getThisObject();
            // After official show path, skip only an observed active ad on the main thread.
            main.post(()->{try{
                if(!enabled("splash_ads")||target==null||skipped.containsKey(target))return;
                if(adapter==null||!(adapter.bool(target,"isSplashAdShow")||adapter.bool(target,"isTopViewAdShowing")))return;
                skipped.put(target,Boolean.TRUE);target.getClass().getMethod("skipAd").invoke(target);event("splash:hide","native container hide only");
            }catch(Exception|LinkageError e){event("splash:skip-error",e.getClass().getSimpleName());}});
            return r;
        });
        String ad="com.bytedance.news.ad.api.domain.detail.IDetailAd";
        register("detail:traditional",new Spec(DETAIL,"bindDetailAd",void.class,ad,"int"),null,this::detail);
        register("detail:traditional2",new Spec(DETAIL,"bindDetailAd",void.class,ad,"boolean","X.Ltt"),null,this::detail);
        register("detail:kmp",new Spec(KMP_DETAIL,"innerBindAdInfo",void.class,ad,"X.LtS","X.LhT"),null,this::detail);
        register("detail:visibility",new Spec(DETAIL,"controlVisibility",void.class,"int"),null,this::detail);
        register("search:word-ad",new Spec("com.android.bytedance.respaces.ad.search_word.SearchWordAdServiceImpl","cacheSearchWordInfo",void.class,"com.bytedance.android.ttdocker.cellref.CellRef"),null,(c,r)->{event("search:ad-observed","native cache");return r;});
        // Search/video ad factory return contracts not verified; observe, do not return null.
        try{
            Class<?> type=Class.forName("com.bytedance.news.ad.api.domain.shortvideo.IShortVideoAd",false,loader);
            register("video:ad-observe",new Spec("com.bytedance.news.ad.shortvideo.services.ShortVideoAdServiceImpl","constructShortVideoAd",type,"org.json.JSONObject"),null,(c,r)->{if(r!=null)event("video:ad-observed","factory");return r;});
        }catch(Exception|LinkageError e){Log.w(TAG,"Video ad contract missing",e);}
    }
    private Object detail(XposedInterface.Chain c,Object result){
        if(Looper.myLooper()!=Looper.getMainLooper())return result;
        Object target=c.getThisObject();Object obj=target instanceof View?target:adapter==null?null:adapter.read(target,"getDetailAdLayoutView");
        if(obj instanceof View v && enabled("article_ads")){hiddenViews.putIfAbsent(v,v.getVisibility());v.setVisibility(View.GONE);event("detail:hidden","container");}
        return result;
    }
    private void restoreOwnedViews(){
        if(!enabled("article_ads")){synchronized(hiddenViews){hiddenViews.forEach((v,old)->{if(v.getVisibility()==View.GONE)v.setVisibility(old);});hiddenViews.clear();}}
        if(!enabled("read_select")){synchronized(selectable){selectable.forEach((v,old)->{if(v.isTextSelectable())v.setTextIsSelectable(old);});selectable.clear();}}
    }
    private void installNavigation(){
        register("tabs",new Spec("com.ss.android.article.base.feature.main.presenter.interactors.tabs.container.TabProviderContainer","updateTabs",void.class,"java.util.List","java.util.List","com.ss.android.article.base.feature.personalize.model.event.PersonalizeTabLoadedEvent"),c->{
            if(adapter==null||!(c.getArg(0) instanceof List<?> a)||!(c.getArg(1) instanceof List<?> b))return null;
            // Preserve the old ID list; the native method uses it for removal bookkeeping.
            if(b.isEmpty()||b.stream().anyMatch(o->!(o instanceof String)))return null;
            Set<String> blocked=Rules.lines(value("tabs"));ArrayList<Object> next=new ArrayList<>();
            for(Object o:b){String id=(String)o;if(flag("diagnostics"))event("tabs:observed",id);
                if(!enabled("tabs_enabled")||!blocked.contains(id)||id.equals(currentTab)||Set.of("home","recommend","main","mine","__all__").contains(id))next.add(o);}
            if(next.isEmpty()||next.size()==b.size())return null;
            Object[] args=c.getArgs().toArray();args[1]=next;event("tabs:removed","count="+(b.size()-next.size()));return args;
        },null);
        register("tabs:current",new Spec(MAIN,"getCurrentTabId",String.class),null,(c,r)->{if(r instanceof String s)currentTab=s;return r;});
        register("channels",new Spec("com.ss.android.article.base.feature.main.service.CategoryManagerService","filterInValidCategory",void.class,"java.util.LinkedHashMap"),null,(c,r)->{
            if(!(c.getArg(0) instanceof LinkedHashMap<?,?> map)||map.isEmpty())return r;
            Set<String> keys=Rules.lines(value("channels"));Set<Object> remove=new HashSet<>();
            for(Object k:map.keySet())if(k instanceof String s){if(flag("diagnostics"))event("channel:observed",s);if(keys.contains(s)&&!Set.of("__all__","recommend","home","main").contains(s))remove.add(k);}
            if(enabled("channels_enabled")&&!remove.isEmpty()&&remove.size()<map.size()){map.keySet().removeAll(remove);event("channel:removed","count="+remove.size());}return r;
        });
        register("tabs:observe",new Spec(MAIN,"getMainTabList",List.class),null,(c,r)->{
            if(flag("diagnostics")&&r instanceof List<?> list)for(Object o:list){String s=tag(o);if(!s.isEmpty())event("tabs:observed",s);}
            return r;
        });
    }
    private String tag(Object o){if(o instanceof String s)return s;return adapter==null?"":adapter.str(o,"getTabTag");}
    private void installReading(){
        for(String owner:List.of("com.bytedance.ugc.article.detail.container.ArticleDetailActivity","com.bytedance.ugc.article.detail.kmp.impl.activity.ArticleDetailKmpActivity"))
        register("reading:select:"+owner,new Spec(owner,"onWindowFocusChanged",void.class,"boolean"),null,(c,r)->{
            if(!enabled("read_select")||!Boolean.TRUE.equals(c.getArg(0))||!(c.getThisObject() instanceof Activity a))return r;
            ArrayDeque<View> queue=new ArrayDeque<>();queue.add(a.getWindow().getDecorView());int visited=0;
            while(!queue.isEmpty()&&visited++<500){
                View v=queue.removeFirst();
                if(v instanceof TextView t&&v.getId()!=View.NO_ID){
                    String name="";try{name=a.getResources().getResourceEntryName(v.getId());}catch(Exception ignored){}
                    if(Set.of("article_content","article_body","article_text","content_text").contains(name)&&!t.isTextSelectable()){selectable.putIfAbsent(t,false);t.setTextIsSelectable(true);event("reading:selectable","native text");}
                }
                if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount()&&queue.size()<500;i++)queue.add(g.getChildAt(i));
            }return r;
        });
    }
    private void installPlayback(){
        // Observe native background state; do not forge service state or enable an unverified paid capability.
        register("background:state",new Spec(BG,"isBackgroundPlayNow",boolean.class),null,(c,r)->{if(flag("diagnostics"))event("background:state",String.valueOf(r));return r;});
        register("background:switch",new Spec(BG,"onSwitchChange",void.class,"boolean","android.content.Context","boolean"),null,(c,r)->{event("background:switch","native state changed");return r;});
        String controller="com.ixigua.feature.video.player.background.BackgroundPlayController";
        for(String name:List.of("onAppBackground","onAppForeground","onContinueInBackground","onPauseInBackground","onCancelBackgroundPlay"))register("background:"+name,new Spec(controller,name,void.class),null,(c,r)->{if(flag("diagnostics"))event("background:"+name,"native lifecycle");return r;});
        String meta="com.android.bytedance.player.background.MetaBackgroundPlayImpl";
        register("background:focus-gain",new Spec(meta,"onAudioFocusGain",void.class,"androidx.lifecycle.Lifecycle"),null,(c,r)->{if(flag("diagnostics"))event("background:focus-gain","native");return r;});
        register("background:focus-loss",new Spec(meta,"onAudioFocusLoss",void.class,"com.bytedance.metasdk.api.IMetaPlayItem","androidx.lifecycle.Lifecycle"),null,(c,r)->{if(flag("diagnostics"))event("background:focus-loss","native");return r;});
        // The host interface is abstract. Concrete player implementations must be separately identified.
    }
}
