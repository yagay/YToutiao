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
import com.yagay.hook.SharedHookDispatch;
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
    private volatile SharedPreferences prefs;
    private volatile com.yagay.hook.CommonEarlyConfig earlyConfig;
    private volatile String processName="";
    private boolean runtimeInitialised;
    private volatile int preferenceAttempts;
    private final java.util.concurrent.atomic.AtomicBoolean retryQueued=new java.util.concurrent.atomic.AtomicBoolean();
    private ContentAdapter adapter;
    private ClassLoader loader;
    private ApplicationInfo appInfo;
    private boolean started;
    private volatile SharedPreferences.OnSharedPreferenceChangeListener listener;
    private ResolutionCache diskCache;
    private final ThreadLocal<ArrayDeque<Object>> videoFeedScope=new ThreadLocal<>();
    private final Set<Method> responseGetters=new HashSet<>();
    private final Set<Method> attemptedResponseGetters=new HashSet<>();
    private volatile String currentTab="";
    private final ScanInventory scanInventory=new ScanInventory();
    private final Set<String> popupIds=Collections.synchronizedSet(new LinkedHashSet<>());
    private final Set<String> popupManagerOwners=ConcurrentHashMap.newKeySet();
    private final com.yagay.hook.CommonVisibilityGuard drawGuard=new com.yagay.hook.CommonVisibilityGuard();
    private final PageCleanup pageCleanup=new PageCleanup(this::enabled,this::value,this::event,key->scanInventory.observed(key),drawGuard,this::dedicatedMine);
    private final ScanTransport scanTransport=new ScanTransport(scanInventory,key->Rules.lines(value(key)));
    private volatile boolean scanningHostAttached;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final WebEnhancements webTools=new WebEnhancements(this::enabled,this::value,this::event,n->scanInventory.observed("search_web_ads",n));
    private final CommentSelection commentSelection=new CommentSelection(this::enabled,this::event);
    private DynamicHookResolver methodResolver;
    private final Map<String,AtomicInteger> counts=new ConcurrentHashMap<>();
    private final Diagnostics diagnostics=new Diagnostics();
    private volatile DiagnosticStore diagnosticStore;
    private volatile String diagnosticEpoch="initial";
    private volatile boolean detailedDiagnostics;
    private final Map<Object,Boolean> skipped=Collections.synchronizedMap(new WeakHashMap<>());
    private final ExtraListCleanup extraLists=new ExtraListCleanup(this::enabled,key->scanInventory.observed(key),this::event,()->this.methodResolver);
    private final NativeVisibility nativeVisibility=new NativeVisibility(this::enabled,key->scanInventory.observed(key),this::event,drawGuard);
    private final Set<String> installed=ConcurrentHashMap.newKeySet();
    private final java.util.concurrent.ExecutorService resolverWorker=java.util.concurrent.Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"YToutiao-resolver");t.setDaemon(true);return t;
    });
    private final HookRepairEngine engine=new HookRepairEngine(r->main.postDelayed(()->resolverWorker.execute(r),500),s->{Log.i(TAG,s);diagnostics.repair(s);});
    private final java.util.concurrent.atomic.AtomicBoolean semanticStarted=new java.util.concurrent.atomic.AtomicBoolean();
    private final java.util.concurrent.atomic.AtomicBoolean mediaStarted=new java.util.concurrent.atomic.AtomicBoolean();
    private volatile Rules.Snapshot filterSnapshot;
    private record Route(String id,Before before,After after,FailureFuse fuse,Runnable failed){}
    private static final Object[] BLOCK_VOID=new Object[0],BLOCK_FALSE=new Object[0];
    private final SharedHookDispatch<Method,Route,XposedInterface.Chain> dispatch=
        new SharedHookDispatch<>((method,call)->{
            var lease=com.yagay.common.sdk.plugin.YProcessHookLease.acquire(method,"ytoutiao");
            try {
                var handle=hook(method).intercept(call::invoke);
                return ()->{handle.unhook();lease.close();};
            } catch(RuntimeException | LinkageError failure){lease.close();throw failure;}
        },this::dispatchRoutes);
    private Object dispatchRoutes(List<Route> routes,XposedInterface.Chain c)throws Throwable{
        Object[] args=null;boolean conflict=false;Route changedRoute=null;
        boolean timed=detailedDiagnostics;
        for(Route route:routes){
            if(route.fuse().open()||route.before()==null)continue;
            diagnostics.begin(route.id());long start=timed?System.nanoTime():0;
            try{
                Object[] changed=route.before().run(c);
                if(changed==BLOCK_VOID||changed==BLOCK_FALSE){
                    route.fuse().success();
                    diagnostics.finish(route.id(),timed?System.nanoTime()-start:0,false,timed);
                    return changed==BLOCK_FALSE?Boolean.FALSE:null;
                }
                if(changed!=null){if(args!=null)conflict=true;else{args=changed;changedRoute=route;}}
                if(route.after()==null)route.fuse().success();
                diagnostics.finish(route.id(),timed?System.nanoTime()-start:0,false,timed);
            }catch(Exception|LinkageError e){routeFailure(route,e);}
        }
        Object result=(args==null||conflict)?c.proceed():c.proceed(args);
        if(changedRoute!=null&&!conflict&&DiagnosticCatalog.features(changedRoute.id()).size()==1)
            diagnostics.effect(DiagnosticCatalog.features(changedRoute.id()).get(0),"arguments passed to original",1);
        for(Route route:routes){
            if(route.fuse().open()||route.after()==null)continue;
            diagnostics.begin(route.id());long start=timed?System.nanoTime():0;
            try{
                Object old=result;result=route.after().run(c,result);route.fuse().success();
                boolean changed=old!=result&&(!(old instanceof Boolean||old instanceof Number||old instanceof String)||!Objects.equals(old,result));
                diagnostics.finish(route.id(),timed?System.nanoTime()-start:0,changed,timed);
            }catch(Exception|LinkageError e){routeFailure(route,e);}
        }
        if(conflict)event("dispatch:conflict","kept original args");
        return result;
    }
    private void routeFailure(Route route,Throwable e){
        boolean isolated=route.fuse().failure();diagnostics.error(route.id(),e,isolated);
        if(isolated){route.failed().run();DiagnosticStore store=diagnosticStore;if(store!=null)store.checkpoint();}
        event(route.id()+":error",e.getClass().getSimpleName());
    }
    private boolean flag(String key){
        var config=earlyConfig;return config!=null&&config.flag(key,Rules.defaultFlag(key));
    }
    private boolean enabled(String key){var config=earlyConfig;return config!=null&&Rules.effectiveFlag(key,config.flag("enabled",false),config.flag(key,Rules.defaultFlag(key)),config.flag("ads_master",true));}
    private String value(String key){var config=earlyConfig;return config==null?"":config.text(key,Rules.defaultText(key));}
    private com.yagay.hook.CommonEarlyConfig readConfig(SharedPreferences source){
        // Prefer an atomic remote snapshot. Older service implementations may not implement getAll.
        try{Map<String,?> all=source.getAll();if(all!=null&&(all.containsKey("enabled")||!source.getBoolean("enabled",false)))return new com.yagay.hook.CommonEarlyConfig(all);}
        catch(UnsupportedOperationException|AbstractMethodError ignored){}
        Map<String,Object> values=new HashMap<>();
        for(String key:Rules.FLAGS)values.put(key,source.getBoolean(key,Rules.defaultFlag(key)));
        for(String key:Rules.TEXT_KEYS)values.put(key,source.getString(key,Rules.defaultText(key)));
        values.put("diagnostic_epoch",source.getString("diagnostic_epoch","initial"));
        return new com.yagay.hook.CommonEarlyConfig(values);
    }
    private Rules.Config config(){return new Rules.Config(flag("enabled"),flag("feed_ads")&&flag("ads_master"),flag("live"),flag("video"),flag("wenda"),flag("keywords_enabled")?value("keywords"):"",flag("authors_enabled")?value("authors"):"",flag("allow_empty"));}
    private Rules.Snapshot snapshot(){
        Rules.Snapshot current=filterSnapshot;if(current!=null)return current;
        synchronized(this){
            if(filterSnapshot!=null)return filterSnapshot;
            Rules.Config cfg=config();Set<String> kinds=new HashSet<>();
            for(String k:Rules.CONTENT_TYPES)if(flag(k)&&(!Rules.AD_FLAGS.contains(k)||flag("ads_master")))kinds.add(k);
            filterSnapshot=new Rules.Snapshot(cfg,Set.copyOf(kinds),flag("author_ids_enabled")?Rules.lines(value("author_ids")):Set.of(),Rules.folded(cfg.keywords()),Rules.folded(cfg.authors()));
            return filterSnapshot;
        }
    }
    private void event(String key,String info){
        int n=counts.computeIfAbsent(key,k->new AtomicInteger()).incrementAndGet();
        diagnostics.event(key,info,n);
        if(n==1 || (detailedDiagnostics&&(n<=20||n%100==0)))Log.i(TAG,key+" count="+n+" "+info);
    }
    private void startupLog(String stage,Throwable failure){
        String message="0.22.11-nav-first-frame · "+stage;
        if(failure==null)Log.i(TAG,message);else Log.w(TAG,message,failure);
        try{if(failure==null)log(Log.INFO,TAG,message);else log(Log.ERROR,TAG,message,failure);}
        catch(RuntimeException|LinkageError ignored){}
    }
    @Override public void onModuleLoaded(XposedModuleInterface.ModuleLoadedParam p){
        processName=p.getProcessName();
        if(HOST.equals(processName))startupLog("module-loaded",null);
    }
    @Override public synchronized void onPackageReady(XposedModuleInterface.PackageReadyParam p){
        if(!HOST.equals(p.getPackageName())||started)return;
        String process=processName.isEmpty()?Application.getProcessName():processName;
        if(!HOST.equals(process)){startupLog("package-ready ignored: non-main or unknown process",null);return;}
        started=true;loader=p.getClassLoader();appInfo=p.getApplicationInfo();
        startupLog("package-ready · first="+p.isFirstPackage(),null);
        connectPreferences();
        try{
            diskCache=new ResolutionCache(appInfo);
            methodResolver=new DynamicHookResolver(loader,appInfo,diskCache,this::event);
        }catch(RuntimeException|LinkageError e){startupLog("resolver initialization failed",e);return;}
        // Record bootstrap before optional configuration or individual feature groups.
        stage("diagnostic-store",()->{
            diagnosticStore=new DiagnosticStore(appInfo,()->{
                String report=diagnosticSnapshot();
                scanTransport.offerEvidence(report);
                return report;
            });
            diagnosticStore.start();
        });
        stage("application-context",this::installApplicationContext);
        stage("content-model",()->{
            try{adapter=new ContentAdapter(loader);}
            catch(Exception|LinkageError e){diagnostics.missing("feed:content-model",e);startupLog("content-model unavailable",e);}
        });
        stage("navigation",this::installNavigation);
        stage("scan-context",this::installScanContext);
        stage("article-feed",()->installFeed("com.bytedance.article.feed.data.TTFeedViewModel"));
        stage("common-feed",()->installFeed("com.bytedance.news.feedbiz.data.CommonFeedViewModel"));
        stage("video-feed",this::installVideoFeed);
        stage("ads",this::installAds);
        stage("search-ads",this::installSearchAds);
        stage("mine",this::installMine);
        stage("extra-cleanup",this::installExtraCleanup);
        stage("web",this::installWebEnhancements);
        stage("comments",this::installCommentSelection);
        stage("related",this::installRelated);
        stage("playback",this::installPlayback);
        stage("player-tools",this::installPlayerTools);
        stage("native-playback",this::installNativePlaybackEnhancements);
        runtimeInitialised=true;
        stage("semantic-routes",this::scheduleSemanticRoutes);
        startupLog("registration finished · "+engine.summary()+dispatch.summary(),null);
        DiagnosticStore store=diagnosticStore;if(store!=null)store.checkpoint();
    }
    private void stage(String name,Runnable action){
        try{action.run();}
        catch(RuntimeException|LinkageError e){startupLog("stage failed: "+name,e);event("bootstrap:stage-error",name+" "+e.getClass().getSimpleName());}
    }
    private void installApplicationContext(){
        // The process/package check has already confined this hook to the official host main process.
        // This one-shot context capture is independent of any obfuscated Activity lifecycle method.
        try{
            Method attach=Application.class.getDeclaredMethod("attach",android.content.Context.class);
            final java.util.concurrent.atomic.AtomicReference<Runnable> release=new java.util.concurrent.atomic.AtomicReference<>();
            var handle=hook(attach).intercept(c->{
                Object result=c.proceed();
                if(c.getThisObject() instanceof Application app&&HOST.equals(app.getPackageName())){
                    try{attachApplication(app);}catch(RuntimeException|LinkageError e){startupLog("application attach failed",e);}
                    Runnable unhook=release.getAndSet(null);if(unhook!=null)unhook.run();
                }
                return result;
            });
            release.set(handle::unhook);
        }catch(Exception|LinkageError e){startupLog("application attach unavailable; Activity fallback retained",e);}
    }
    private void attachApplication(Application app){
        if(!scanningHostAttached){scanTransport.attach(app);scanningHostAttached=true;}
        pageCleanup.observeApplication(app);
        if(prefs==null&&preferenceAttempts<6)connectPreferences();
        startupLog("application attached",null);
        DiagnosticStore store=diagnosticStore;if(store!=null)store.checkpoint();
    }
    private void queuePreferenceRetry(){
        if(preferenceAttempts>=6||!retryQueued.compareAndSet(false,true))return;
        main.postDelayed(()->{
            if(retryQueued.compareAndSet(true,false))connectPreferences();
        },Math.min(10000L,500L*(1L<<Math.min(preferenceAttempts,5))));
    }
    private synchronized void connectPreferences(){
        preferenceAttempts++;
        try{
            SharedPreferences next=getRemotePreferences(Rules.GROUP);
            if(next==null)throw new IllegalStateException("null remote preferences");
            // Read the current configuration before accepting the preference connection.
            var prepared=readConfig(next);
            boolean active=prepared.flag("enabled",false);
            String epoch=prepared.text("diagnostic_epoch","initial");
            boolean detailed=prepared.flag("diagnostics",false);
            SharedPreferences old=prefs;
            if(old!=null&&listener!=null)try{old.unregisterOnSharedPreferenceChangeListener(listener);}catch(RuntimeException|LinkageError ignored){}
            prefs=next;earlyConfig=prepared;filterSnapshot=null;if(!runtimeInitialised)diagnosticEpoch=epoch;detailedDiagnostics=detailed;
            listener=(source,k)->{
                if(source!=prefs)return;
                try{synchronized(this){if(source!=prefs)return;earlyConfig=readConfig(source);filterSnapshot=null;}onPreferenceChanged(k);}
                catch(RuntimeException|LinkageError e){startupLog("configuration listener failed",e);queuePreferenceRetry();}
            };
            next.registerOnSharedPreferenceChangeListener(listener);
            preferenceAttempts=0;retryQueued.set(false);
            startupLog("remote preferences connected · master="+active,null);
            if(runtimeInitialised)onPreferenceChanged(null);
        }catch(RuntimeException|LinkageError e){
            prefs=null;filterSnapshot=null;
            if(preferenceAttempts>=6){earlyConfig=null;if(runtimeInitialised)main.post(()->onPreferenceChanged(null));}
            startupLog("remote preferences unavailable · attempt="+preferenceAttempts,e);
            queuePreferenceRetry();
        }
    }
    private void onPreferenceChanged(String k){
        synchronized(this){filterSnapshot=null;}
        detailedDiagnostics=flag("diagnostics");
        String nextEpoch=value("diagnostic_epoch");
        if(nextEpoch.isEmpty())nextEpoch="initial";
        DiagnosticStore store=diagnosticStore;
        if(!Objects.equals(nextEpoch,diagnosticEpoch)){
            diagnosticEpoch=nextEpoch;counts.clear();popupIds.clear();diagnostics.clear();if(store!=null)store.clearPrevious();
        }
        if(store!=null)store.checkpoint();
        if(k==null||Set.of("enabled","search_ads","system_media","diagnostics").contains(k))scheduleSemanticRoutes();
        if(k==null||k.equals("enabled")||k.startsWith("mine_")||k.startsWith("settings_"))main.post(()->{mineShortcuts.refresh();mineChatroom.refresh();mineCarousel.refresh();pageCleanup.refresh();});
        if(k==null||ExtraCleanupCatalog.KEYS.contains(k)||k.equals("enabled")||k.equals("ads_master")||k.equals("article_ads")||k.startsWith("mine_")||k.equals("article_related")||k.equals("video_related_ads")||k.equals("video_related_live")||k.equals("read_select")||k.equals("read_comment_select"))main.post(this::restoreOwnedViews);
        if("diagnostics".equals(k))startupLog(engine.summary()+dispatch.summary(),null);
        if(k==null||Set.of("enabled","ads_master","read_select","read_comment_select","search_web_ads","search_web_select","search_selectors").contains(k))main.post(()->{webTools.refreshOwned();commentSelection.restoreDisabled();});
    }
    private void installScanContext(){
        // Only capture the official main Activity context, without global Application hooks or hidden APIs.
        register("scan:settings-context",new Spec(NativePageCleanup.SETTINGS,"onResume",void.class),null,(c,r)->{if(c.getThisObject() instanceof Activity a)pageCleanup.attach(a);return r;});
        register("scan:context",new Spec(MAIN,"doOnResume",void.class),null,(c,r)->{
            if(c.getThisObject() instanceof Activity a){attachScan(a);pageCleanup.attach(a);}return r;
        });
    }
    private void attachScan(Activity a){if(!scanningHostAttached){scanTransport.attach(a);scanningHostAttached=true;}if(prefs==null&&preferenceAttempts<6)queuePreferenceRetry();}
    private void scanModel(Object value,Rules.Item item){
        if(value!=null)scanInventory.model(value.getClass().getName(),item);
    }
    private void scanInactive(List<?> list){
        // Bound passive discovery to a small sample per native batch while filtering is off.
        if(adapter==null)return;
        int n=0;for(Object value:list){if(n++>=24)break;try{scanModel(value,adapter.adapt(value));}catch(RuntimeException|LinkageError ignored){}}
    }
    private String diagnosticSnapshot(){
        // Never perform remote preference IPC while holding the evidence ledger monitor.
        String epoch=diagnosticEpoch;Map<String,Boolean> configuration=new HashMap<>();
        for(String key:Rules.FLAGS)configuration.put(key,flag(key));
        var registry=engine.snapshots();String registrationSummary=engine.summary(),physicalSummary=dispatch.summary();
        diagnostics.syncRegistry(registry);
        StringBuilder trace=new StringBuilder("\n[chatroom-trace]\n");
        for(var entry:RuntimeEvidence.CHATROOM_EVENTS.entrySet()){
            AtomicInteger n=counts.get(entry.getValue());
            trace.append(entry.getKey()).append('=').append(n==null?0:Math.max(0,n.get())).append('\n');
        }
        trace.append("\n[popup-ids]\n");
        synchronized(popupIds){for(String id:popupIds)trace.append(id).append('\n');}
        return diagnostics.report(key->Boolean.TRUE.equals(configuration.get(key)),epoch,registrationSummary,physicalSummary)+scanInventory.diagnosticReport()+trace;
    }
    private record Spec(String owner,String name,Class<?> result,String... params){
        DynamicHookResolver.Contract contract(){return new DynamicHookResolver.Contract(owner,name,result,params);}
        String key(){return contract().key();}
    }
    private interface Before{Object[] run(XposedInterface.Chain c)throws Throwable;}
    private interface After{Object run(XposedInterface.Chain c,Object original)throws Throwable;}
    private void register(String id,Spec s,Before before,After after){
        if(!installed.add(id))return;
        diagnostics.declared(id,s.key());
        try{
            // Fast reflection/cache on setup. Expensive DEX fallback stays on the resolver worker.
            methodResolver.resolve(s.contract(),false,false);
            attachRoute(id,s,before,after,false);
        }catch(ReflectiveOperationException|LinkageError e){
            if(methodResolver.semanticAvailable(s.contract())){
                resolverWorker.execute(()->{
                    try{attachRoute(id,s,before,after,true);}
                    catch(RuntimeException|LinkageError failure){installed.remove(id);diagnostics.missing(id,failure);Log.w(TAG,"Unmatched "+id,failure);}
                });
            }else{installed.remove(id);diagnostics.missing(id,e);Log.w(TAG,"Unmatched "+id,e);}
        }catch(RuntimeException e){installed.remove(id);diagnostics.missing(id,e);Log.w(TAG,"Unmatched "+id,e);}
    }
    private void attachRoute(String id,Spec s,Before before,After after,boolean allowDex){
        engine.install(id,(failed,repairing)->{
            Method m=methodResolver.resolve(s.contract(),repairing,allowDex||repairing);
            var handle=dispatch.subscribe(m,0,new Route(id,before,after,new FailureFuse(3),failed));
            diagnostics.registered(id,m.toGenericString(),repairing);
            Log.i(TAG,"Matched "+id+" "+m.toGenericString());return handle::unhook;
        },flag("auto_repair"));
    }
    private void installFeed(String owner){
        register("feed:"+owner,new Spec(owner,"onArticleListReceived",void.class,"java.util.List","boolean","com.bytedance.android.xfeed.query.ResponseEntity"),c->{
            Rules.Snapshot cfg=snapshot();if(adapter==null||!(c.getArg(0) instanceof List<?> list))return null;
            if(!cfg.active()){scanInactive(list);return null;}
            List<?> result=filterWithEvidence(list,cfg);
            event("feed:seen","size="+list.size());
            if(result==list)return null;
            Object[] args=c.getArgs().toArray();args[0]=result;event("feed:removed","count="+(list.size()-result.size()));return args;
        },null);
    }
    private List<?> filterWithEvidence(List<?> list,Rules.Snapshot cfg){
        Map<String,Long> matches=new HashMap<>();
        List<?> result=Rules.filtered(list,o->{
            try{
                Rules.Item item=adapter.adapt(o);scanModel(o,item);if(!cfg.matches(item))return false;
                for(String feature:cfg.matchKeys(item))matches.merge(feature,1L,Long::sum);
                return true;
            }catch(RuntimeException|LinkageError e){event("feed:model-error",e.getClass().getSimpleName());return false;}
        },cfg.config().allowEmpty());
        for(var entry:matches.entrySet()){
            diagnostics.observe(entry.getKey(),"positive content rule match",entry.getValue());
            if(result!=list)diagnostics.effect(entry.getKey(),"filtered output prepared",entry.getValue());
        }
        if(!matches.isEmpty()&&result==list)diagnostics.observe("allow_empty","all-filtered page preserved",1);
        if(result!=list&&result.isEmpty())diagnostics.effect("allow_empty","empty filtered output prepared",1);
        return result;
    }
    private Method videoPresenter()throws ReflectiveOperationException{
        Class<?> owner=Class.forName("com.bytedance.smallvideo.feed.presenter.TiktokFeedPresenter",false,loader);
        Class<?> response=Class.forName("com.bytedance.smallvideo.depend.feed.IFeedResponse",false,loader);
        ArrayList<Method> methods=new ArrayList<>();
        for(Method m:owner.getDeclaredMethods()){
            if(m.getReturnType()==void.class&&!Modifier.isStatic(m.getModifiers())&&!Modifier.isAbstract(m.getModifiers())&&!m.isBridge()&&!m.isSynthetic()
                &&Arrays.equals(m.getParameterTypes(),new Class<?>[]{boolean.class,response}))methods.add(m);
        }
        if(methods.size()!=1)throw new NoSuchMethodException("video presenter candidates="+methods.size());
        return methods.get(0);
    }
    private void installVideoFeed(){
        diagnostics.declared("video:feed-scope","unique TiktokFeedPresenter void(boolean,IFeedResponse)");
        try{
            Class<?> response=Class.forName("com.bytedance.smallvideo.depend.feed.IFeedResponse",false,loader);
            Method contract=response.getMethod("getData");
            if(contract.getReturnType()!=List.class||contract.getParameterCount()!=0)throw new NoSuchMethodException("IFeedResponse.getData");
            engine.install("video:feed-scope",(failed,repairing)->{
                Method presenter=videoPresenter();
                var handle=hook(presenter).intercept(c->{
                    diagnostics.begin("video:feed-scope");diagnostics.finish("video:feed-scope",0,false,false);
                    Object item=c.getArg(1);
                    if(adapter==null||item==null||!response.isInstance(item))return c.proceed();
                    if(!ensureResponseGetter(item,response))return c.proceed();
                    ArrayDeque<Object> stack=videoFeedScope.get();
                    if(stack==null){stack=new ArrayDeque<>();videoFeedScope.set(stack);}
                    stack.push(item);
                    try{return c.proceed();}finally{stack.pop();if(stack.isEmpty())videoFeedScope.remove();}
                });
                diagnostics.registered("video:feed-scope",presenter.toGenericString(),repairing);
                event("video:presenter-registered",presenter.getName());return handle::unhook;
            },false);
        }catch(Exception|LinkageError ex){diagnostics.missing("video:feed-scope",ex);Log.w(TAG,"Short video feed unavailable",ex);}
    }
    private synchronized boolean ensureResponseGetter(Object response,Class<?> contract){
        String id="video:response:"+response.getClass().getName();
        try{
            Method m=response.getClass().getMethod("getData");
            if(m.getReturnType()!=List.class||m.getParameterCount()!=0||Modifier.isAbstract(m.getModifiers())
                ||Modifier.isStatic(m.getModifiers())||m.isBridge()||!contract.isAssignableFrom(response.getClass()))return false;
            if(responseGetters.contains(m))return true;
            if(attemptedResponseGetters.size()>=16||!attemptedResponseGetters.add(m))return false;
            final String routeId="video:response:"+m.getDeclaringClass().getName();
            diagnostics.declared(routeId,m.toGenericString());
            engine.install(routeId,(failed,repairing)->{
                var lease=dispatch.subscribe(m,0,new Route(routeId,null,(c,r)->{
                    ArrayDeque<Object> stack=videoFeedScope.get();
                    if(stack==null||stack.isEmpty()||stack.peek()!=c.getThisObject()||!(r instanceof List<?> list)||adapter==null)return r;
                    Rules.Snapshot cfg=snapshot();if(!cfg.active()){scanInactive(list);return r;}
                    List<?> result=filterWithEvidence(list,cfg);
                    if(result!=list)event("video:feed-removed","count="+(list.size()-result.size()));
                    return result;
                },new FailureFuse(3),failed));
                diagnostics.registered(routeId,m.toGenericString(),repairing);responseGetters.add(m);return lease::unhook;
            },false);
            if(!responseGetters.contains(m))return false;
            event("video:response-registered",m.getDeclaringClass().getName());return true;
        }catch(Exception|LinkageError ex){diagnostics.missing(id,ex);event("video:response-unmatched",ex.getClass().getSimpleName());return false;}
    }
    private void scheduleSemanticRoutes(){
        if(semanticStarted.compareAndSet(false,true)){
            resolverWorker.execute(()->{
                registerSemanticGate("search:banner","BannerSearchComponent","search_ads");
                registerSemanticGate("search:topbar","TopBarSearchComponent","search_ads");
            });
        }
        if((enabled("system_media")||flag("diagnostics"))&&mediaStarted.compareAndSet(false,true))
            resolverWorker.execute(this::installMediaCallbacks);
    }
    private void installSearchAds(){
        String mgr="com.bytedance.video.shortvideo.ShortVideoSettingsManager";
        nativeGate("ads:feed-autoplay",mgr,"isFeedAdEnablePlayInCell","ad_autoplay",false);
        nativeGate("search:autoplay",mgr,"isSearchFeedAutoPlayEnable","search_autoplay",false);
    }
    private void registerSemanticGate(String id,String marker,String flagKey){
        diagnostics.declared(id,"DexKit boolean one-parameter + "+marker);
        try{
            engine.install(id,(failed,repairing)->{
                Method m=SemanticResolver.searchGate(appInfo,loader,marker,diskCache,repairing);
                var handle=dispatch.subscribe(m,0,new Route(id,null,(c,original)->{
                    if(Boolean.TRUE.equals(original)){scanInventory.observed(flagKey);if(enabled(flagKey)){event(id+":blocked","native eligibility");return false;}}
                    return original;
                },new FailureFuse(3),failed));
                diagnostics.registered(id,m.toGenericString(),repairing);event(id+":registered",m.getDeclaringClass().getName()+"#"+m.getName());return handle::unhook;
            },flag("auto_repair"));
        }catch(Exception|LinkageError e){diagnostics.missing(id,e);Log.w(TAG,"Semantic gate unmatched "+id,e);}
    }
    private void installMine(){
        installMineFunctionAdapter();
        register("mine_games:fragment-bind",new Spec(MineShortcutCleanup.FRAGMENT,"setGameData",void.class,MineShortcutCleanup.MINE_BEAN),
            null,(c,r)->{markMineFragment(c.getThisObject());return r;});
        installDynamicMarketingBind();
        String p=MineShortcutCleanup.PREFIX,model="com.bytedance.minepage.model.mine.";
        // These native bind methods exist in the supplied APK. All card visibility is owned
        // by the confirmed Mine fragment scan, not by unrelated profile or reused card instances.
        watchMine("mine_mall",p+"MineMallContainerView","setData",model+"MineBean");
        watchMine("mine_mall",p+"MineMallContainerView","setEcomAreaData","java.lang.String");
        watchMine("mine_mall",p+"MinePageMallLoopDisplayView","setData",model+"MineBean$ItemListBean");
        watchMine("mine_mall","com.bytedance.live_ecommerce.tab.story.LiveStoryContainerView","bindContainerData","com.bytedance.live_ecommerce.tab.story.MyTabLiveInfo");
        watchMine("mine_mall","com.bytedance.live_ecommerce.tab.story.LiveStoryContainerView","showContainer");
        watchMine("mine_coin",p+"MinePageLuckyCatContainerView","updateData","java.lang.String","java.lang.String");
        watchMine("mine_banner",p+"MinePageBannerView","setData","com.ss.android.profile.model.NewProfileInfoModel");
        watchMine("mine_banner",p+"MinePageBannerView","updateBanner");
        watchMine("mine_banner",p+"operation.MinePageAutoBanner","setData","com.ss.android.profile.model.NewProfileInfoModel");
        register("mine:carousel-data",new Spec(MineCarouselCleanup.OWNER,"setData",void.class,"java.util.List",MineShortcutCleanup.MINE_BEAN),
            c->{if(c.getThisObject() instanceof View v)pageCleanup.relinquishNativeRoot(v);
                List<?> filtered=mineCarousel.prepare(c.getThisObject(),c.getArg(0),c.getArg(1));
                if(filtered==null)return null;Object[] args=c.getArgs().toArray();args[0]=filtered;return args;},
            (c,r)->{mineCarousel.after(c.getThisObject());pageCleanup.refresh();return r;});
        register("mine:carousel-adapter",new Spec(MineCarouselCleanup.ADAPTER,"submit",void.class,"java.util.List",MineShortcutCleanup.MINE_BEAN),
            null,(c,r)->{mineCarousel.adapterAfter(c.getThisObject());return r;});
        installCarouselWrapper();
        watchMine("mine_ai",p+"MineAiContainerView","setData",model+"MarketingZoneModel");
        watchMine("mine_ai",p+"MineAiContainerView","showAiContainerView");
        watchMine("mine_audio",p+"AudioProfileCardView","setData",model+"MarketingZoneModel");
        watchMine("mine_live",p+"MinePageLiveView","setData","com.ss.android.profile.model.NewProfileInfoModel","kotlin.jvm.functions.Function0");
        String brand="com.bytedance.minepage.v2.brand_ad.MineTabTopBrandAdView";
        watchMine("mine_brand",brand,"bindView",DynamicHookResolver.Contract.HOST_REF,DynamicHookResolver.Contract.HOST_REF,"com.bytedance.minepage.v2.brand_ad.MineTabTopBrandEventCallback","kotlin.jvm.functions.Function0","com.ss.android.profile.view.ProfileHeaderViewPager","android.view.ViewGroup");
        watchMine("mine_brand",brand,"onVisible","java.lang.String");
        watchMine("mine_brand",brand,"expandWithAnim","java.lang.String");
        // The current APK declares the typed short-drama banner setter, not a setData method.
        watchMine("mine_playlet",p+"MinePageTopContainerView","setPlayletAlbumBanner",p+"PlayletAlbumMinePageBanner");
        watchMine("mine_coin",p+"MineCoinAndFunctionBlockView","bindLynxData","java.lang.String","java.lang.String");
        register("mine:profile-bind",new Spec(p+"MinePageProfileBlockView","setProfileData",void.class,"com.ss.android.profile.model.NewProfileInfoModel","boolean","boolean"),null,(c,r)->{if(c.getThisObject() instanceof View v)pageCleanup.nativeBind(v);return r;});
        for(String bar:List.of(NativePageCleanup.BAR,NativePageCleanup.INNER_BAR))
            register("mine:bar-bind:"+bar,new Spec(bar,"setData",void.class,"com.ss.android.profile.model.NewProfileInfoModel"),null,(c,r)->{if(c.getThisObject() instanceof View v)pageCleanup.nativeBind(v);return r;});
    }
    private void watchMine(String key,String owner,String name,String...params){
        register(key+":bind:"+owner+"#"+name+Arrays.toString(params),new Spec(owner,name,void.class,params),null,(c,r)->{if(c.getThisObject() instanceof View v)pageCleanup.nativeBind(v);else pageCleanup.refresh();return r;});
    }
    private boolean dedicatedMine(View v){return mineCarousel.owns(v)||mineChatroom.owns(v);}
    private void markMineFragment(Object fragment){
        mineShortcuts.markFragment(fragment);
        if(MineShortcutCleanup.confirmedMineFragment(fragment)){
            pageCleanup.mineRoot(MineShortcutCleanup.fragmentRoot(fragment));
            MineDynamicRegions.capture(fragment,pageCleanup::dynamicMineRoot);
        }
    }
    private final MineCarouselCleanup mineCarousel=new MineCarouselCleanup(this::enabled,key->scanInventory.observed(key),this::event,()->methodResolver,drawGuard);
    private final MineChatroomCleanup mineChatroom=new MineChatroomCleanup(this::enabled,key->scanInventory.observed(key),this::event,drawGuard);
    private final MineShortcutCleanup mineShortcuts=new MineShortcutCleanup(this::enabled,key->scanInventory.observed(key),this::event,()->methodResolver);
    private void installMineFunctionAdapter(){
        String fragment=MineShortcutCleanup.FRAGMENT;
        for(String owner:List.of(fragment,MineShortcutCleanup.PROFILE_FRAGMENT)){
            register("mine:scope:"+owner,new Spec(owner,"setFunctionData",void.class,MineShortcutCleanup.MINE_BEAN,"boolean","boolean","boolean"),
                c->{markMineFragment(c.getThisObject());return null;},(c,r)->{markMineFragment(c.getThisObject());return r;});
            register("mine:view-created:"+owner,new Spec(owner,"onViewCreated",void.class,"android.view.View","android.os.Bundle"),c->{markMineFragment(c.getThisObject());return null;},(c,r)->{markMineFragment(c.getThisObject());return r;});
            for(String callback:List.of("initView","onSetAsPrimaryPage"))register("mine:scope:"+owner+"#"+callback,new Spec(owner,callback,void.class),c->{markMineFragment(c.getThisObject());return null;},(c,r)->{markMineFragment(c.getThisObject());return r;});
            register("mine:resume:"+owner,new Spec(owner,"onResume",void.class),null,(c,r)->{markMineFragment(c.getThisObject());mineShortcuts.refresh();return r;});
            register("mine:destroy:"+owner,new Spec(owner,"onDestroyView",void.class),c->{Object f=c.getThisObject();pageCleanup.forgetMineRoot(MineShortcutCleanup.fragmentRoot(f));mineShortcuts.forgetFragment(f);return null;},null);
        }
        for(String owner:List.of(MineShortcutCleanup.BLOCK,MineShortcutCleanup.COIN)){
            String method=owner.equals(MineShortcutCleanup.COIN)?"setFunctionData":"setData";
            register("mine:shortcut-section:"+owner,new Spec(owner,method,void.class,MineShortcutCleanup.BEAN,"boolean"),c->{
                Object model=c.getArg(0);Object next=mineShortcuts.prepare(c.getThisObject(),model,Boolean.TRUE.equals(c.getArg(1)));
                if(model==next)return null;Object[] args=c.getArgs().toArray();args[0]=next;return args;
            },(c,r)->{mineShortcuts.after(c.getThisObject());return r;});
        }
        installMineChatroom();
        register("mine:chatroom-content",new Spec(MineShortcutCleanup.HOT,"setData",boolean.class,MineShortcutCleanup.MINE_BEAN),null,(c,r)->{pageCleanup.refresh();return r;});
        register("mine:chatroom-tab-enter",new Spec(MineShortcutCleanup.HOT,"onMineTabEnter",void.class),null,(c,r)->{mineChatroom.refresh();pageCleanup.refresh();return r;});
        for(String owner:List.of(MineShortcutCleanup.BLOCK,MineShortcutCleanup.COIN)){
            register("mine:shortcut-enter:"+owner,new Spec(owner,"onMineTabEnter",void.class),null,(c,r)->{mineShortcuts.refresh();return r;});
        }
        register("mine_coin:native-gate",new Spec(MineShortcutCleanup.COIN,"shouldHideCoinRow",boolean.class,"java.lang.String","java.lang.String"),null,(c,r)->mineShortcuts.coinGate(c.getThisObject(),r));
        register("mine:shortcut-coin-refresh",new Spec(MineShortcutCleanup.COIN,"setCoinData",void.class,"java.lang.String","java.lang.String"),
            c->{mineShortcuts.rememberCoin(c.getThisObject(),c.getArg(0),c.getArg(1));return null;},(c,r)->{if(c.getThisObject() instanceof View v)mineShortcuts.reapply(v);pageCleanup.refresh();return r;});
    }
    private void installDynamicMarketingBind(){
        final String id="mine_tasks:marketing-bind";
        try{
            Class<?> fragment=Class.forName(MineShortcutCleanup.FRAGMENT,false,loader);
            Field field=ReflectiveMembers.field(fragment,"marketingZoneBlock");
            if(field==null||ReflectiveMembers.uniqueField(field.getType(),MineDynamicRegions.TASK_PRESENTER)==null)
                throw new NoSuchFieldException("marketing task presenter");
            Method selected=null;
            for(Method m:field.getType().getDeclaredMethods()){
                Class<?>[] p=m.getParameterTypes();
                if(Modifier.isStatic(m.getModifiers())||Modifier.isAbstract(m.getModifiers())||m.isBridge()||m.isSynthetic()||
                   m.getReturnType()!=void.class||p.length!=3||!p[0].getName().equals(MineShortcutCleanup.MINE_BEAN)||p[1]!=boolean.class||p[2]!=boolean.class)continue;
                if(selected!=null)throw new NoSuchMethodException("ambiguous marketing bind");
                selected=m;
            }
            if(selected==null)throw new NoSuchMethodException("marketing bind(MineBean,boolean,boolean)");
            register(id,new Spec(selected.getDeclaringClass().getName(),selected.getName(),void.class,MineShortcutCleanup.MINE_BEAN,"boolean","boolean"),
                null,(c,r)->{MineDynamicRegions.captureMarketing(c.getThisObject(),pageCleanup::dynamicMineRoot);pageCleanup.refresh();return r;});
        }catch(Exception|LinkageError e){diagnostics.declared(id,"MineTabFragment.marketingZoneBlock -> task presenter and unique binding");diagnostics.missing(id,e);}
    }
    private void installCarouselWrapper(){
        final String id="mine:carousel-wrapper";
        try{
            Method method=MineCarouselCleanup.wrapperMethod(loader);
            register(id,new Spec(method.getDeclaringClass().getName(),method.getName(),boolean.class,MineShortcutCleanup.MINE_BEAN,"long"),
                null,(c,r)->mineCarousel.wrapperAfter(c.getThisObject(),r));
        }catch(Exception|LinkageError e){
            diagnostics.declared(id,"MineTabFragment.marketingCarouselBlock -> unique boolean(MineBean,long)");
            diagnostics.missing(id,e);event("mine:carousel-wrapper-unmatched",e.getClass().getSimpleName());
        }
    }
    private void installMineChatroom(){
        final String id="mine:chatroom-wrapper";
        try{
            Method method=MineChatroomCleanup.bindingMethod(loader);
            register(id,new Spec(method.getDeclaringClass().getName(),method.getName(),void.class,MineShortcutCleanup.MINE_BEAN),
                c->{pageCleanup.relinquishNativeRoot(MineChatroomCleanup.contentView(c.getThisObject()));mineChatroom.beforeBind(c.getThisObject());return null;},
                (c,r)->{mineChatroom.afterBind(c.getThisObject(),c.getArg(0));return r;});
        }catch(Exception|LinkageError e){
            diagnostics.declared(id,"MineTabFragment.hotBoardBlock -> unique void(MineBean), typed content and outer layout");
            diagnostics.missing(id,e);event("mine:chatroom-wrapper-unmatched",e.getClass().getSimpleName());
        }
    }
    private void mine(String key,String owner,String method,String...args){
        register(key+":"+owner+"#"+method,new Spec(owner,method,void.class,args),c->{if(c.getThisObject() instanceof View v)nativeVisibility.beforeBind(v);return null;},(c,r)->{
            if(c.getThisObject() instanceof View v)mineVisibility(key,v);return r;
        });
    }
    private void mineVisibility(String key,View v){nativeVisibility.bind(key,v);}
    private void installAds(){
        register("splash",new Spec(SPLASH,"tryShowSplashTopView",void.class,"boolean"),null,(c,r)->{
            Object target=c.getThisObject();
            // After official show path, skip only an observed active ad on the main thread.
            Runnable hide=()->{try{
                if(target==null)return;
                if(adapter==null||!(adapter.bool(target,"isSplashAdShow")||adapter.bool(target,"isTopViewAdShowing"))){skipped.remove(target);return;}
                scanInventory.observed("splash_ads");
                if(!enabled("splash_ads")||skipped.containsKey(target))return;
                skipped.put(target,Boolean.TRUE);target.getClass().getMethod("skipAd").invoke(target);event("splash:hide","native container hide only");
            }catch(Exception|LinkageError e){skipped.remove(target);event("splash:skip-error",e.getClass().getSimpleName());}};
            if(Looper.myLooper()==Looper.getMainLooper())hide.run();else main.post(hide);
            return r;
        });
        String ad="com.bytedance.news.ad.api.domain.detail.IDetailAd";
        register("detail:traditional",new Spec(DETAIL,"bindDetailAd",void.class,ad,"int"),this::beforeNativeView,this::detail);
        register("detail:traditional2",new Spec(DETAIL,"bindDetailAd",void.class,ad,"boolean",DynamicHookResolver.Contract.HOST_REF),this::beforeNativeView,this::detail);
        register("detail:kmp",new Spec(KMP_DETAIL,"innerBindAdInfo",void.class,ad,DynamicHookResolver.Contract.HOST_REF,DynamicHookResolver.Contract.HOST_REF),this::beforeNativeView,this::detail);
        register("detail:article-wrapper",new Spec("com.bytedance.ugc.article.detail.component.extender.ad.ArticleDetailAdLayout","innerBindAdInfo",void.class,ad,DynamicHookResolver.Contract.HOST_REF,"com.ss.android.detail.feature.detail2.model.DetailParams"),this::beforeNativeView,this::detail);
        register("detail:visibility",new Spec(DETAIL,"controlVisibility",void.class,"int"),this::beforeNativeView,this::detail);
        register("search:word-ad",new Spec("com.android.bytedance.respaces.ad.search_word.SearchWordAdServiceImpl","cacheSearchWordInfo",void.class,"com.bytedance.android.ttdocker.cellref.CellRef"),null,(c,r)->{scanInventory.observed("search_ads");event("search:ad-observed","native cache");return r;});
        // Search/video ad factory return contracts not verified; observe, do not return null.
        try{
            Class<?> type=Class.forName("com.bytedance.news.ad.api.domain.shortvideo.IShortVideoAd",false,loader);
            register("video:ad-observe",new Spec("com.bytedance.news.ad.shortvideo.services.ShortVideoAdServiceImpl","constructShortVideoAd",type,"org.json.JSONObject"),null,(c,r)->{if(r!=null){scanInventory.observed("video_ads");event("video:ad-observed","factory");}return r;});
        }catch(Exception|LinkageError e){Log.w(TAG,"Video ad contract missing",e);}
    }
    private Object[] beforeNativeView(XposedInterface.Chain c){if(c.getThisObject() instanceof View v)nativeVisibility.beforeBind(v);return null;}
    private Object detail(XposedInterface.Chain c,Object result){
        if(Looper.myLooper()!=Looper.getMainLooper())return result;
        Object target=c.getThisObject();Object obj=target instanceof View?target:null;
        if(obj instanceof View v)nativeVisibility.bind("article_ads",v);
        return result;
    }
    private void restoreOwnedViews(){
        nativeVisibility.refresh();extraLists.refresh();

    }
    private final ThreadLocal<String> nativeAddingTab=new ThreadLocal<>();
    private volatile boolean nativeTabModelReady;
    private void installColdNavigation(){
        final String modelRoute="tabs:bind-model-by-id",addRoute="tabs:bind-item-scope",coldRoute="tabs:cold-bind";
        try{
            Class<?> provider=Class.forName(NavigationColdStart.PROVIDER,false,loader);
            Class<?> service=Class.forName(NavigationColdStart.SERVICE,false,loader);
            Class<?> model=Class.forName(NavigationColdStart.MODEL,false,loader);
            Method byIndex=service.getDeclaredMethod("getTabByIndex",int.class),byId=service.getDeclaredMethod("getTabByTabId",String.class);
            if(byIndex.getReturnType()!=model||byId.getReturnType()!=model)throw new NoSuchMethodException("tab model signature");
            Method bind=NavigationColdStart.unique(provider,List.class,View.class);
            Method add=NavigationColdStart.unique(provider,int.class,String.class,View.class);
            // The original add method requests a model by POSITION. Resolve the same model by
            // its supplied ID in this narrow scope, not by the compressed visible position.
            diagnostics.declared(modelRoute,byIndex.toGenericString());
            var modelHandle=hook(byIndex).intercept(c->{
                String id=nativeAddingTab.get();
                if(id==null)return c.proceed();
                try{
                    Object result=byId.invoke(c.getThisObject(),id);
                    if(model.isInstance(result)){diagnostics.begin(modelRoute);diagnostics.finish(modelRoute,0,false,false);return result;}
                    event("tabs:model-unresolved","native ID lookup returned no model");
                }catch(ReflectiveOperationException|RuntimeException|LinkageError e){event("tabs:model-error",e.getClass().getSimpleName());}
                return c.proceed();
            });
            diagnostics.registered(modelRoute,byIndex.toGenericString(),false);
            diagnostics.declared(addRoute,add.toGenericString());
            try{
                hook(add).intercept(c->{
                    if(!enabled("tabs_enabled")||!(c.getArg(1) instanceof String id)||id.isEmpty())return c.proceed();
                    String previous=nativeAddingTab.get();nativeAddingTab.set(id);
                    try{return c.proceed();}finally{if(previous==null)nativeAddingTab.remove();else nativeAddingTab.set(previous);}
                });
            }catch(RuntimeException|LinkageError e){modelHandle.unhook();throw e;}
            diagnostics.registered(addRoute,add.toGenericString(),false);
            nativeTabModelReady=true;
            diagnostics.declared(coldRoute,bind.toGenericString());
            hook(bind).intercept(c->{
                List<String> next=null;
                try{
                    diagnostics.begin(coldRoute);diagnostics.finish(coldRoute,0,false,false);
                    List<String> ids=NavigationColdStart.ids(c.getArg(0));
                    if(ids!=null&&!ids.isEmpty()){
                        scanTabs(ids);
                        if(enabled("tabs_enabled")){
                            Object param=NavigationColdStart.param(c.getThisObject()),host=NavigationColdStart.host(param);
                            List<String> old=NavigationColdStart.bound(host);
                            String selected=NavigationColdStart.selected(host,currentTab);
                            List<String> filtered=NavigationRules.tabs(ids,Rules.lines(value("tabs")),selected);
                            // Never resize a populated indicator array or mutate native cached data.
                            if(!filtered.equals(ids)&&old!=null&&old.isEmpty()&&NavigationColdStart.resizeEmpty(param,ids.size(),filtered.size())){
                                next=filtered;event("tabs:cold-filtered","count="+(ids.size()-filtered.size()));
                            }else if(!filtered.equals(ids))event("tabs:cold-unresolved","native initial host not empty or indicator contract changed");
                        }
                    }
                }catch(Exception|LinkageError e){event("tabs:cold-error",e.getClass().getSimpleName());}
                if(next==null)return c.proceed();
                Object[] args=c.getArgs().toArray();args[0]=next;
                Object result=c.proceed(args);
                try{
                    Object host=NavigationColdStart.host(NavigationColdStart.param(c.getThisObject()));
                    if(NavigationColdStart.verified(next,NavigationColdStart.bound(host))){
                        diagnostics.effect("tabs_enabled","initial native tab list verified",1);
                        event("tabs:cold-verified","native host IDs match filtered initial list");
                        syncNativeTabCount(next.size());
                    }else event("tabs:cold-mismatch","initial native host IDs differ");
                }catch(Exception|LinkageError e){event("tabs:cold-verify-error",e.getClass().getSimpleName());}
                return result;
            });
            diagnostics.registered(coldRoute,bind.toGenericString(),false);
        }catch(Exception|LinkageError e){diagnostics.declared(coldRoute,"unique TabProviderContainer void(List,View), typed native indicator array and scoped model lookup");diagnostics.missing(coldRoute,e);event("tabs:cold-contract-error",e.getClass().getSimpleName());}
    }
    private void syncNativeTabCount(int count){
        if(count<1||count>64)return;
        try{
            Class<?> type=Class.forName("com.android.bytedance.homepage.service.tab.TabCommonHost",false,loader);
            Object instance=type.getField("INSTANCE").get(null);
            Method m=type.getMethod("setTabCount",int.class);
            if(m.getReturnType()==void.class&&type.isInstance(instance))m.invoke(instance,count);
        }catch(Exception|LinkageError e){event("tabs:count-sync-error",e.getClass().getSimpleName());}
    }
    private void installNavigation(){
        installColdNavigation();
        register("tabs",new Spec("com.ss.android.article.base.feature.main.presenter.interactors.tabs.container.TabProviderContainer","updateTabs",void.class,"java.util.List","java.util.List","com.ss.android.article.base.feature.personalize.model.event.PersonalizeTabLoadedEvent"),c->{
            if(!(c.getArg(0) instanceof List<?> a)||!(c.getArg(1) instanceof List<?> b))return null;
            // Preserve the old ID list; the native method uses it for removal bookkeeping.
            if(b.isEmpty()||b.stream().anyMatch(o->!(o instanceof String)))return null;
            ArrayList<String> ids=new ArrayList<>();for(Object o:b){String id=(String)o;ids.add(id);observeId("tabs",id);}
            scanTabs(ids);
            if(!enabled("tabs_enabled"))return null;
            List<String> next=NavigationRules.tabs(ids,Rules.lines(value("tabs")),currentTab);
            if(next.equals(ids))return null;
            Object[] args=c.getArgs().toArray();args[1]=next;event("tabs:removed","count="+(b.size()-next.size()));return args;
        },(c,r)->{if(enabled("tabs_enabled")&&nativeTabModelReady)try{
            List<String> ids=NavigationColdStart.bound(NavigationColdStart.host(NavigationColdStart.param(c.getThisObject())));
            if(ids!=null&&!ids.isEmpty())syncNativeTabCount(ids.size());
        }catch(Exception|LinkageError e){event("tabs:count-sync-error",e.getClass().getSimpleName());}return r;});
        register("tabs:current",new Spec(MAIN,"getCurrentTabId",String.class),null,(c,r)->{if(c.getThisObject() instanceof Activity a)attachScan(a);if(r instanceof String s)currentTab=s;return r;});
        try{
            Class<?> tab=Class.forName("com.ss.android.article.base.feature.main.presenter.interactors.tabs.provider.refactor.ITabItem",false,loader);
            register("tabs:title",new Spec("com.ss.android.article.base.feature.main.presenter.interactors.tabs.container.TabProviderContainer","getTabItem",tab,"java.lang.String"),null,(c,r)->{
                if(c.getArg(0) instanceof String id&&tab.isInstance(r))scanInventory.title("tabs",id,safeLabel(r,"getTitle"));return r;
            });
        }catch(Exception|LinkageError e){event("tabs:title-unavailable",e.getClass().getSimpleName());}
        register("channels",new Spec("com.ss.android.article.base.feature.main.service.CategoryManagerService","filterInValidCategory",void.class,"java.util.LinkedHashMap"),null,(c,r)->{
            if(!(c.getArg(0) instanceof LinkedHashMap<?,?> map)||map.isEmpty())return r;
            if(map.keySet().stream().anyMatch(k->!(k instanceof String)))return r;
            for(Object k:map.keySet())observeId("channel",(String)k);
            scanChannels(map);
            if(enabled("channels_enabled")||enabled("channel_sort"))applyChannels(map);
            return r;
        });
        register("tabs:observe",new Spec(MAIN,"getMainTabList",List.class),null,(c,r)->{
            if(c.getThisObject() instanceof Activity a)attachScan(a);
            if(r instanceof List<?> list)for(Object o:list){String s=tag(o);if(!s.isEmpty()){observeId("tabs",s);scanInventory.title("tabs",s,safeLabel(o,"getTitle"));}}
            return r;
        });
    }
    private String safeLabel(Object model,String method){
        if(model==null)return "";
        try{Method m=model.getClass().getMethod(method);if(m.getParameterCount()!=0||m.getReturnType()!=String.class)return "";m.setAccessible(true);Object value=m.invoke(model);return value instanceof String s?s:"";}
        catch(Exception|LinkageError e){return "";}
    }
    private void scanTabs(List<String> ids){
        if(ids.isEmpty())return;
        List<ScanInventory.Entry> list=new ArrayList<>();String first=ids.get(0);
        for(String id:ids)list.add(new ScanInventory.Entry(id,"",NavigationRules.protectedId(id,first,currentTab),false));
        scanInventory.list("tabs",list,Rules.lines(value("tabs")));
        scanInventory.observed("tabs_enabled");
    }
    private void scanChannels(LinkedHashMap<?,?> map){
        if(map.isEmpty())return;
        List<ScanInventory.Entry> list=new ArrayList<>();String first=(String)map.keySet().iterator().next();
        for(var e:map.entrySet()){
            String id=(String)e.getKey();Object model=e.getValue();
            String label=model!=null&&model.getClass().getName().equals("com.android.bytedance.homepage.category.CategoryItem")?safeLabel(model,"getDisplayName"):"";
            list.add(new ScanInventory.Entry(id,label,NavigationRules.protectedId(id,first,""),false));
        }
        scanInventory.list("channels",list,Rules.lines(value("channels")));
        scanInventory.observed("channels_enabled");scanInventory.observed("channel_sort");
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private void applyChannels(LinkedHashMap<?,?> raw){
        LinkedHashMap map=raw;LinkedHashMap<String,Object> before=new LinkedHashMap<>(map);
        LinkedHashMap<String,Object> next=NavigationRules.channels(before,enabled("channels_enabled")?Rules.lines(value("channels")):Set.of(),enabled("channel_sort")?new ArrayList<>(Rules.lines(value("channel_order"))):List.of());
        if(new ArrayList<>(before.keySet()).equals(new ArrayList<>(next.keySet())))return;
        try{map.clear();map.putAll(next);}
        catch(RuntimeException ex){try{map.clear();map.putAll(before);}catch(RuntimeException restore){ex.addSuppressed(restore);}throw ex;}
        int removed=before.size()-next.size();if(removed>0)diagnostics.effect("channels_enabled","native map entries removed",removed);
        List<String> keptOrder=new ArrayList<>();for(String key:before.keySet())if(next.containsKey(key))keptOrder.add(key);
        if(enabled("channel_sort")&&!keptOrder.equals(new ArrayList<>(next.keySet())))
            diagnostics.effect("channel_sort","native map order changed",1);
        event("channel:updated","removed="+removed);
    }
    private final Set<String> loggedIds=ConcurrentHashMap.newKeySet();
    private void observeId(String group,String id){
        if(!flag("diagnostics")||id==null||!id.matches("[A-Za-z0-9_.:-]{1,120}"))return;
        if(loggedIds.size()<512&&loggedIds.add(group+":"+id))Log.i(TAG,"NAV_ID "+group+" "+id);
    }
    private String tag(Object o){if(o instanceof String s)return s;return adapter==null?"":adapter.str(o,"getTabTag");}
    // All routes are exact APK-native contracts. The only early returns are explicitly scoped
    // void presentation/insert methods or Boolean eligibility methods, never arbitrary host calls.
    private void suppress(String key,String owner,String name,Class<?> result,String...params){
        if(result!=void.class&&result!=boolean.class)throw new IllegalArgumentException("unsupported suppression result");
        register(key+":suppress:"+owner+"#"+name+Arrays.toString(params),new Spec(owner,name,result,params),c->{
            scanInventory.observed(key);if(!enabled(key))return null;
            event(key+":hidden","native presentation/eligibility suppressed");
            return result==boolean.class?BLOCK_FALSE:BLOCK_VOID;
        },null);
    }
    private View extraRoot(Object owner,String field){
        if(owner instanceof View v&&field.isEmpty())return v;
        Object result=field.equals("@unique-view")&&owner!=null?ReflectiveMembers.readField(owner,ReflectiveMembers.uniqueField(owner.getClass(),"android.view.View")):ReflectiveMembers.readField(owner,field);
        return result instanceof View v?v:null;
    }
    private void extraView(String key,String owner,String method,String field,String...params){
        register(key+":view:"+owner+"#"+method+Arrays.toString(params),new Spec(owner,method,void.class,params),
            c->{nativeVisibility.beforeBind(extraRoot(c.getThisObject(),field));return null;},
            (c,r)->{View v=extraRoot(c.getThisObject(),field);if(v!=null)nativeVisibility.bindDynamic(key,v);return r;});
    }
    private void extraList(String key,String owner,String method){
        register(key+":list:"+owner+"#"+method,new Spec(owner,method,void.class,"java.util.List"),c->{
            List<?> next=extraLists.prepare(key,owner,method,c.getThisObject(),c.getArg(0));
            if(next==null)return null;Object[] args=c.getArgs().toArray();args[0]=next;return args;
        },(c,r)->{extraLists.after(key,c.getThisObject());return r;});
    }
    private String popupKey(Object request){
        if(request==null)return null;
        String known=ExtraCleanupCatalog.popupRole(request.getClass());
        if(known!=null)return known;
        if(!NativePageCleanup.owner(request,ExtraCleanupCatalog.LYNX_REQUEST))return null;
        try{
            Method getter=ReflectiveMembers.getter(request.getClass(),"getComponentId","java.lang.String");
            Object result=getter==null?null:getter.invoke(request);
            if(!(result instanceof String id)||!ExtraCleanupCatalog.validPopupId(id))return null;
            if(flag("diagnostics"))synchronized(popupIds){if(popupIds.size()<48)popupIds.add(id);}
            scanInventory.observed("home_lynx_popup");
            return ExtraCleanupCatalog.popupSelected(id,Rules.lines(value("home_popup_ids")))?"home_lynx_popup":null;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){event("extra:popup-id-error",e.getClass().getSimpleName());return null;}
    }
    private void installPopupQueue(){
        try{
            String manager="com.bytedance.component.silk.road.subwindow.GlobalMutexSubWindowManager";
            Class<?> iface=Class.forName("com.bytedance.component.silk.road.subwindow.manager.IMutexSubWindowManager",false,loader);
            Class<?> request=Class.forName("com.bytedance.component.silk.road.subwindow.SubWindowRqst",false,loader);
            for(String name:List.of("getUnitedMutexSubWindowManager","getLastUnitedMutexSubWindowManager")){
                String[] params=name.startsWith("getUnited")?new String[]{"android.app.Activity"}:new String[0];
                register("extra:popup-manager:"+name,new Spec(manager,name,iface,params),null,(c,r)->{
                    if(r==null||!iface.isInstance(r))return r;
                    Class<?> owner=r.getClass();
                    if(popupManagerOwners.size()>=8||!popupManagerOwners.add(owner.getName()))return r;
                    for(String method:List.of("enqueueRqst","enqueueRqstTop")){
                        Method m=owner.getMethod(method,request);
                        if(m.getReturnType()!=boolean.class||Modifier.isAbstract(m.getModifiers())||Modifier.isStatic(m.getModifiers()))continue;
                        register("extra:popup-queue:"+m.getDeclaringClass().getName()+"#"+method,
                            new Spec(m.getDeclaringClass().getName(),method,boolean.class,request.getName()),chain->{
                                String key=popupKey(chain.getArg(0));
                                if(key==null)return null;
                                scanInventory.observed(key);if(!enabled(key))return null;
                                event(key+":hidden","specific native request denied before enqueue");
                                return BLOCK_FALSE;
                            },null);
                    }return r;
                });
            }
        }catch(Exception|LinkageError e){event("extra:popup-manager-error",e.getClass().getSimpleName());}
    }
    private void installExtraRegionWrappers(){
        extraRegion("video_related","com.ixigua.longvideo.feature.detail.block.longrelated.LongRelatedAdapter","setData",boolean.class,
            new String[]{"com.ixigua.longvideo.entity.Album","com.ixigua.longvideo.entity.Episode","com.ixigua.longvideo.entity.Block"},true);
        extraRegion("search_guide","com.android.bytedance.search.multicontainer.ui.tab.guidesearch.GuideSearchAdapter","replaceData",void.class,
            new String[]{"com.android.bytedance.search.multicontainer.model.GuideSearchModel"},false);
    }
    private static Field regionRoot(Class<?> owner,boolean parent){
        Class<?> type=parent?owner.getSuperclass():owner;
        // Long-video root is the base block's sole View; search guide owns a dedicated RecyclerView.
        return type==null?null:ReflectiveMembers.uniqueField(type,parent?"android.view.View":"androidx.recyclerview.widget.RecyclerView");
    }
    private static boolean extraRegionShape(Method m,Class<?> result,String[] params,String adapter,boolean parent){
        if(m==null||m.getReturnType()!=result||Modifier.isStatic(m.getModifiers())||Modifier.isAbstract(m.getModifiers())||m.isBridge()||m.isSynthetic()||
           !Arrays.equals(Arrays.stream(m.getParameterTypes()).map(Class::getName).toArray(String[]::new),params))return false;
        return ReflectiveMembers.uniqueField(m.getDeclaringClass(),adapter)!=null&&regionRoot(m.getDeclaringClass(),parent)!=null;
    }
    private void extraRegion(String key,String adapter,String setter,Class<?> result,String[] params,boolean parent){
        String id=key+":native-region",cacheKey="extra-region:v1:"+key;
        diagnostics.declared(id,"dedicated adapter invoke and typed region fields");
        try{
            Method selected=null;String cached=diskCache==null?null:diskCache.get(cacheKey);
            if(cached!=null)try{
                String[] parts=cached.split("#",2);if(parts.length==2){
                    Class<?> owner=Class.forName(parts[0],false,loader);
                    for(Method m:owner.getDeclaredMethods())if(m.getName().equals(parts[1])&&extraRegionShape(m,result,params,adapter,parent)){selected=m;break;}
                }
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            if(selected==null){
                String target="L"+adapter.replace('.','/')+";->"+setter+"(Ljava/util/List;)V";
                var matcher=org.luckypray.dexkit.query.matchers.MethodMatcher.create().returnType(result.getName()).paramTypes(params).addInvoke(target);
                List<Method> methods=DexQueries.find(appInfo,loader,matcher,m->extraRegionShape(m,result,params,adapter,parent));
                if(methods.size()!=1)throw new NoSuchMethodException("native region candidates="+methods.size());
                selected=methods.get(0);if(diskCache!=null)diskCache.put(cacheKey,selected.getDeclaringClass().getName()+"#"+selected.getName());
            }
            Field root=regionRoot(selected.getDeclaringClass(),parent);
            register(id,new Spec(selected.getDeclaringClass().getName(),selected.getName(),result,params),
                c->{Object v=ReflectiveMembers.readField(c.getThisObject(),root);if(v instanceof View view)nativeVisibility.beforeBind(view);return null;},
                (c,r)->{Object v=ReflectiveMembers.readField(c.getThisObject(),root);if(v instanceof View view)nativeVisibility.bindDynamic(key,view);return r;});
        }catch(Exception|LinkageError e){diagnostics.missing(id,e);event(key+":native-region-error",e.getClass().getSimpleName());}
    }
    private void homeRewardRoot(View view){
        if(view==null||Looper.myLooper()!=Looper.getMainLooper())return;
        scanInventory.observed(HomeLuckyCatCleanup.KEY);
        nativeVisibility.bindDynamic(HomeLuckyCatCleanup.KEY,view);
        if(enabled(HomeLuckyCatCleanup.KEY)&&view.getVisibility()==View.GONE)
            event("home_promotion:luckycat-collapsed","dedicated homepage reward root GONE");
    }
    private void installHomeLuckyCat(){
        String owner=HomeLuckyCatCleanup.OWNER,key=HomeLuckyCatCleanup.KEY;
        register(key+":luckycat-init",new Spec(owner,"init",void.class,"android.view.View"),null,(c,r)->{
            View parent=c.getArg(0) instanceof View v?v:null;
            if(parent!=null)homeRewardRoot(HomeLuckyCatCleanup.root(c.getThisObject(),parent));
            return r;
        });
        // Keep the native model and lifecycle alive so switch-off can restore the official view.
        for(String method:List.of("tryShowLuckyCatLayout","hostOnAttachToWindow","hostOnResume","hostOnAfterFeedShow")){
            register(key+":luckycat:"+method,new Spec(owner,method,void.class),null,(c,r)->{
                homeRewardRoot(HomeLuckyCatCleanup.root(c.getThisObject(),null));return r;
            });
        }
        register(key+":luckycat-style",new Spec(owner,"refreshStyle",void.class,"boolean","boolean"),null,(c,r)->{
            homeRewardRoot(HomeLuckyCatCleanup.root(c.getThisObject(),null));return r;
        });
        for(String method:List.of("initContainer","tryShowLuckyCatLayout","onAttachedToWindow")){
            register(key+":luckycat-bar:"+method,new Spec(HomeLuckyCatCleanup.BAR,method,void.class),null,(c,r)->{
                homeRewardRoot(HomeLuckyCatCleanup.fromBar(c.getThisObject()));return r;
            });
        }
    }
    private void homeGptRoot(View view){
        if(view==null||Looper.myLooper()!=Looper.getMainLooper())return;
        scanInventory.observed(HomeGptCleanup.KEY);
        nativeVisibility.bindDynamic(HomeGptCleanup.KEY,view);
        if(enabled(HomeGptCleanup.KEY)&&view.getVisibility()==View.GONE)
            event("home_gpt_entrance:collapsed","dedicated homepage AI entrance GONE");
    }
    private void installHomeGpt(){
        String key=HomeGptCleanup.KEY,owner=HomeGptCleanup.OWNER;
        register(key+":init",new Spec(owner,"init",void.class,"android.view.ViewGroup"),null,(c,r)->{
            if(c.getArg(0) instanceof View root)homeGptRoot(HomeGptCleanup.refactored(c.getThisObject(),root));return r;
        });
        for(String method:List.of("tryShowEntrance","hostOnAttachToWindow"))
            register(key+":"+method,new Spec(owner,method,void.class),null,(c,r)->{
                homeGptRoot(HomeGptCleanup.refactored(c.getThisObject(),null));return r;
            });
        register(key+":style",new Spec(owner,"refreshStyle",void.class,"boolean","boolean"),null,(c,r)->{
            homeGptRoot(HomeGptCleanup.refactored(c.getThisObject(),null));return r;
        });
        for(String method:List.of("initContainer","doAfterInitContainer","onAttachedToWindow"))
            register(key+":bar:"+method,new Spec(HomeGptCleanup.BAR,method,void.class),null,(c,r)->{
                homeGptRoot(HomeGptCleanup.fromBar(c.getThisObject()));return r;
            });
        // The other AB top-bar implementation is also present in 17.6.9.
        // Bind only its named AI entrance, not the shared right-part or publish container.
        String old=HomeGptCleanup.RIGHT;
        for(String method:List.of("createGptEntranceView","checkVisibility","initLayout","onAttachedToWindow"))
            register(key+":legacy:"+method,new Spec(old,method,void.class),null,(c,r)->{
                homeGptRoot(HomeGptCleanup.legacy(c.getThisObject()));return r;
            });
        for(String method:List.of("showGPTEntrance","addGptEntrance"))
            register(key+":legacy:"+method,new Spec(old,method,void.class,"android.view.View"),null,(c,r)->{
                homeGptRoot(HomeGptCleanup.legacy(c.getThisObject()));return r;
            });
        register(key+":legacy:theme",new Spec(old,"refreshTheme",void.class,"boolean"),null,(c,r)->{
            homeGptRoot(HomeGptCleanup.legacy(c.getThisObject()));return r;
        });
    }
    private void installExtraCleanup(){
        installHomeLuckyCat();
        installHomeGpt();
        installPopupQueue();
        resolverWorker.execute(this::installExtraRegionWrappers);
        suppress("home_promotion","com.ss.android.article.news.activity.components.dependimpl.TTMAPromotionComponent","tryShowPromotionView",void.class,"java.lang.String");
        suppress("home_holiday","com.android.bytedance.homepage.activity.component.common.MAHolidayDialogComponent","tryToEnqueuePopup",boolean.class,"boolean");
        suppress("home_holiday","com.android.bytedance.homepage.activity.component.common.MAHolidayDialogComponent","tryToShowPopup",boolean.class,"com.android.bytedance.respaces.holiday.model.HolidayResourceConfig");
        suppress("home_tips","com.android.bytedance.homepage.activity.component.common.MATipsComponent","showTips",void.class,"java.lang.String");
        String red="com.ss.android.article.news.activity.components.TTMACategoryRedTipComponent";
        suppress("home_redtip",red,"handleCategoryTip",void.class,"java.lang.String","java.lang.String","int");
        suppress("home_redtip",red,"handleCategoryTip",void.class,"java.lang.String","java.lang.String","java.lang.String","int");
        suppress("home_exit_guide","com.bytedance.gpt.home.presenter.AIHomePageExitGuide","tryShowMainExitDialogSuccess",boolean.class,"kotlin.jvm.functions.Function0");
        // The inherited request gate has exact subtype allowlisting. No global Lynx/privacy/login block.
        register("extra:popup-gate",new Spec("com.bytedance.subwindow.rqst.GlobalTTSubWindowRsqt","checkCanShow",boolean.class),null,(c,r)->{
            Object target=c.getThisObject();String key=popupKey(target);
            if(key==null||!Boolean.TRUE.equals(r))return r;
            scanInventory.observed(key);if(!enabled(key))return r;
            event(key+":hidden","specific native popup request denied");return false;
        });
        String comment="com.bytedance.components.comment.";
        extraView("comment_survey",comment+"slices.widget.AtmosphereSurveyView","bindData","","com.bytedance.components.comment.model.basemodel.AtmosphereSurveyInfo");
        extraView("comment_survey",comment+"slices.resourcecard.CommentAtmosphereSurveySlice","bindData","sliceView");
        extraView("comment_banner",comment+"slices.widget.CommentResourceBannerContainer","bindData","","com.bytedance.components.comment.model.basemodel.CommentResourceBanner","kotlin.jvm.functions.Function0","kotlin.jvm.functions.Function0");
        extraView("comment_related",comment+"relatedarticle.slice.RelatedArticleBottomSlice","bindData","sliceView");
        extraView("comment_search_words",comment+"relatedarticle.slice.RelatedArticlePresetWordSlice","bindData","sliceView");
        extraView("comment_ai",comment+"slices.resourcecard.AICommentAnalysisSlice","bindData","sliceView");
        suppress("comment_ai",comment+"commentlist.delegates.AICommentAnalysisDelegate","showAICommentAnalysisFragment",void.class);
        extraView("video_survey","com.ss.android.ugc.detail.detail.questionnaire.view.MVQuestionnaireView","bind","","com.bytedance.tiktok.base.model.questionnaire.MVQuestionnaireDetail","androidx.lifecycle.ViewModelStore","androidx.lifecycle.LifecycleOwner","kotlin.jvm.functions.Function0","kotlin.jvm.functions.Function2","kotlin.jvm.functions.Function0","kotlin.jvm.functions.Function1");
        suppress("video_mall_insert","com.ss.android.ugc.detail.refactor.ui.ab.component.thirdbusiness.InsertMallSignCardComponent","tryInsertCartryd",void.class,"com.ss.android.ugc.detail.detail.model.Media","com.bytedance.smallvideo.api.ITikTokFragment","java.lang.String");
        extraView("video_related","com.tt.android.xigua.detail.view.RelatedView","bindData","",DynamicHookResolver.Contract.HOST_REF,"int");
        extraList("video_related","com.ixigua.longvideo.feature.detail.block.longrelated.LongRelatedAdapter","setData");
        String slide="com.ss.android.video.impl.common.guide.SlideGuideLayout";
        extraView("video_slide_guide",slide,"showSlideGuide","","boolean");
        extraView("video_slide_guide",slide,"showSlideGuide","","boolean","java.lang.String");
        extraView("video_slide_guide","com.bytedance.ugc.story.guide.StorySlideGuideLayout","tryShowNewSlideHorizontalGuide","");
        String guess="com.android.bytedance.search.views.GuessSearchView";
        extraView("search_guess",guess,"initViews","");
        extraView("search_guess",guess,"setSearchParams","","com.android.bytedance.search.dependapi.model.SearchCommonEventParams");
        extraView("search_guess",guess,"reportShowEvent","");
        extraView("search_guess",guess,"doRefresh","","kotlin.jvm.functions.Function0","kotlin.jvm.functions.Function0");
        extraList("search_guide","com.android.bytedance.search.multicontainer.ui.tab.guidesearch.GuideSearchAdapter","replaceData");
        extraView("search_feed_hint","com.android.bytedance.search.stagger.vh.SearchHintViewHolder","bind","itemView","com.bytedance.android.ttdocker.cellref.CellRef","com.ss.android.article.base.feature.feed.docker.DockerContext");
        watchMine("mine_ai",MineShortcutCleanup.PREFIX+"MineAiBotsView","updateData","java.util.List");
        extraView("feed_microgame","com.ss.android.video.impl.videocard.widget.gamestation.GameStationCardHolder","tryShowGameStationCard","@unique-view","com.ss.android.article.base.feature.feed.docker.DockerContext");
    }
    private void installRelated(){
        String p="com.ss.android.detail.feature.detail2.widget.";
        mine("article_related",p+"RelatedNewsView","bindArticleInfo","int","java.lang.String","java.lang.String","java.lang.String","java.util.List","long","long");
        mine("article_related",p+"RelatedNewsView","bindArticleInfo","java.util.List","long");
        mine("article_related",p+"RelatedImageNewsView","bindArticleInfo","com.ss.android.article.base.feature.app.impression.TTImpressionManager","com.bytedance.article.common.impression.ImpressionGroup","java.lang.String","java.lang.String","java.lang.String","java.lang.String","com.bytedance.article.common.model.detail.RelatedModel","long","long","long","java.lang.String");
        String related="com.ss.android.video.impl.detail.ad.RelatedADView";
        mine("video_related_ads",related,"bindItem","com.api.data.NewVideoRef","com.ss.android.video.base.model.VideoArticle");
        mine("video_related_ads",related,"bindAdInfo");
        register("video-related:gate",new Spec(related,"prepareShow",boolean.class),null,(c,r)->{
            if(!Boolean.TRUE.equals(r))return r;
            scanInventory.observed("video_related_ads");if(!enabled("video_related_ads"))return r;
            Object target=c.getThisObject();
            if(target==null||Looper.myLooper()!=Looper.getMainLooper())return r;
            Method hide=target.getClass().getDeclaredMethod("hide");hide.setAccessible(true);hide.invoke(target);
            if(target instanceof View v)mineVisibility("video_related_ads",v);
            event("video-related:blocked","native hide");return false;
        });
        mine("video_related_live","com.ss.android.video.impl.detail.live.RelatedLiveView","bindItem","com.api.data.NewVideoRef","com.ss.android.xigualive.api.data.XiguaLiveData");
    }
    private void installWebEnhancements(){
        // Both search classes delegate load/draw to android.webkit.WebView in 17.6.9.
        for(String owner:List.of("com.android.bytedance.search.hostapi.SearchWebView","com.android.bytedance.search.webview.DedicatedSearchWebView")){
            register("search-web:load:"+owner,new Spec(owner,"loadUrl",void.class,"java.lang.String"),null,(c,r)->{
                if(c.getThisObject() instanceof android.webkit.WebView w)webTools.navigate(w,true);return r;
            });
            register("search-web:load-headers:"+owner,new Spec(owner,"loadUrl",void.class,"java.lang.String","java.util.Map"),null,(c,r)->{
                if(c.getThisObject() instanceof android.webkit.WebView w)webTools.navigate(w,true);return r;
            });
            register("search-web:draw:"+owner,new Spec(owner,"onDraw",void.class,"android.graphics.Canvas"),null,(c,r)->{
                if(c.getThisObject() instanceof android.webkit.WebView w)webTools.draw(w,true);return r;
            });
            register("search-web:detach:"+owner,new Spec(owner,"onDetachedFromWindow",void.class),null,(c,r)->{
                if(c.getThisObject() instanceof android.webkit.WebView w)webTools.detach(w);return r;
            });
            register("search-web:selection:"+owner,new Spec(owner,"getForbidSysMenuByJs",boolean.class),null,(c,r)->{
                if(enabled("search_web_select")&&Boolean.TRUE.equals(r)&&c.getThisObject() instanceof android.webkit.WebView w&&WebEnhancements.searchPage(w.getUrl())){
                    diagnostics.effect("search_web_select","native selection menu restriction changed",1);return false;
                }return r;
            });
        }
        for(String owner:List.of(
          "com.ss.android.detail.feature.detail2.container.base.BaseDetailWebViewContainer",
          "com.ss.android.detail.feature.detail2.container.base.BaseDetailWebViewContainerV1",
          "com.ss.android.detail.feature.detail2.container.article.ArticleDetailWebViewContainer",
          "com.ss.android.detail.feature.detail2.container.article.ArticleDetailWebViewContainerV1",
          "com.ss.android.detail.feature.detail2.fragmentx.container.ArticleWebViewContainerX")){
            // Article subclasses inherit onDomReady from their base; do not register a nonexistent duplicate.
            for(String callback:owner.endsWith(".ArticleDetailWebViewContainer")||owner.endsWith(".ArticleDetailWebViewContainerV1")?List.of("onRenderFinish"):List.of("onDomReady","onRenderFinish")){
                register("article-web:"+owner+"#"+callback,new Spec(owner,callback,void.class,"android.webkit.WebView","android.net.Uri"),null,(c,r)->{
                    if(c.getArg(0) instanceof android.webkit.WebView w)webTools.navigate(w,false);return r;
                });
            }
        }
        String wap="com.toutiao.kmp.article.detail.container.page.wap.WAPNestedScrollContainer";
        String observable="com.toutiao.kmp.article.detail.container.page.wap.ObservableWebView";
        // Current APK classes9.dex: loadUrl reads the unique ObservableWebView field and invokes WebView.loadUrl.
        for(String callback:List.of("loadUrl","onAttachedToWindow")){
            String[] parameters=callback.equals("loadUrl")?new String[]{"java.lang.String"}:new String[0];
            register("article-web:kmp-load:"+callback,new Spec(wap,callback,void.class,parameters),null,(c,r)->{
                Object target=c.getThisObject();
                if(target!=null){
                    Class<?> owner=Class.forName(wap,false,loader);
                    Field field=ReflectiveMembers.uniqueField(owner,observable);
                    if(ReflectiveMembers.readField(target,field) instanceof android.webkit.WebView w)webTools.navigate(w,false);
                }return r;
            });
        }
        register("article-web:kmp-scroll",new Spec("com.toutiao.kmp.article.detail.container.page.wap.ObservableWebView","onScrollChanged",void.class,"int","int","int","int"),null,(c,r)->{
            if(c.getThisObject() instanceof android.webkit.WebView w)webTools.draw(w,false);return r;
        });
    }
    private void installCommentSelection(){
        String owner="com.bytedance.components.comment.service.richtextview.CommentTextViewManager";
        String model="com.bytedance.components.comment.model.basemodel.";
        String state="com.bytedance.components.comment.model.CommentState";
        for(Spec spec:List.of(
          new Spec(owner,"setCommentItem",void.class,"android.widget.TextView","android.os.Bundle",model+"CommentItem",state,"boolean","float"),
          new Spec(owner,"setReplyItem",void.class,"android.widget.TextView","android.os.Bundle",model+"ReplyItem",state),
          new Spec(owner,"setReplyToReplyItem",void.class,"android.widget.TextView","android.os.Bundle",model+"CommentReferenceItem",state,"float"),
          new Spec(owner,"setUpdateItem",void.class,"android.widget.TextView","android.os.Bundle",model+"UpdateItem",state))){
            register("comment:bind:"+spec.name(),spec,c->{if(c.getArg(0) instanceof TextView t)commentSelection.beforeBind(t);return null;},(c,r)->{if(c.getArg(0) instanceof TextView t)commentSelection.bind(t);return r;});
        }
        register("comment:reset",new Spec("com.bytedance.components.comment.slices.baseslices.BaseContentSlice","onReset",void.class),c->{
            Object target=c.getThisObject();
            if(target!=null){
                Class<?> base=Class.forName("com.bytedance.components.comment.slices.baseslices.BaseContentSlice",false,loader);
                Field field=ReflectiveMembers.uniqueField(base,TextView.class.getName());
                if(ReflectiveMembers.readField(target,field) instanceof TextView t)commentSelection.release(t);
            }
            return null;
        },null);
        register("comment:native-selection",new Spec("com.bytedance.ugc.comment.impl.CmtTextViewSelectServiceImpl","initTextViewSelectAbility",void.class,DynamicHookResolver.Contract.HOST_REF,"android.widget.TextView","android.content.Context"),null,(c,r)->{
            if(c.getArg(1) instanceof TextView t)commentSelection.nativeInitialized(t);return r;
        });
    }
    private void installNativePlaybackEnhancements(){
        String manager="com.bytedance.video.shortvideo.ShortVideoSettingsManager";
        nativeGate("gesture:long-speed",manager,"isVideoSpeedPlayEnable","gesture_speed",true);
        nativeGate("gesture:immerse-speed",manager,"isImmerseVideoSpeedPlayEnable","gesture_speed",true);
        nativeGate("gesture:half-progress",manager,"isProgressGesture4HalfScreenDisable","gesture_half_progress",false);
        nativeGate("window:all-pages",manager,"getAllPageWindowPlayerEnable","window_all_pages",true);
        nativeGate("media:system-connect","com.bytedance.meta.setting.MetaLayerSettingsManager","getMakeMediaSessionConnectToSystem","system_media",true);
        // This is an official technical pause option, not audio-focus or scene eligibility.
        register("background:native-pause-option",new Spec(manager,"isPauseVideoWhenBackgroundEnable",boolean.class),null,(c,r)->{
            if(!enabled("background_play")||!enabled("background_avoid_technical_pause")||!Boolean.TRUE.equals(r)||adapter==null)return r;
            Method effective=methodResolver.resolve(new Spec(manager,"isBackgroundPlayEnabled",boolean.class).contract(),false,false);
            effective.setAccessible(true);
            if(Boolean.TRUE.equals(effective.invoke(c.getThisObject()))){
                event("background:technical-pause-disabled","native background already eligible");return false;
            }return r;
        });
        register("window:show-main",new Spec("com.ss.android.video.impl.windowplayer.WindowPlayDependImpl","showWindowPlayerWhenMainActivityBack",void.class,"android.content.Context","android.os.Handler"),null,(c,r)->{
            if(flag("diagnostics"))event("window:show-main","official path returned");return r;
        });
        register("window:permission",new Spec("com.ss.android.video.business.depend.VideoWindowPlayerDependImpl","checkWindowPlayPermission",boolean.class,"android.content.Context"),null,(c,r)->{
            if(flag("diagnostics"))event("window:permission",String.valueOf(r));return r;
        });
    }
    private void installMediaCallbacks(){
        // This optional diagnostic scan is not needed to enable the official system connection.
        for(String name:List.of("onSkipToNext","onSkipToPrevious","onPlay","onPause","onSeekTo")){
            String id="media:callback:"+name;
            diagnostics.declared(id,"native MediaSession callback");
            try{
                engine.install(id,(failed,repairing)->{
                    Class<?> owner=SemanticResolver.mediaOwner(appInfo,loader,diskCache,repairing);
                    Method m=owner.getDeclaredMethod(name,name.equals("onSeekTo")?new Class<?>[]{long.class}:new Class<?>[0]);
                    if(m.getReturnType()!=void.class||Modifier.isAbstract(m.getModifiers())||Modifier.isStatic(m.getModifiers()))throw new NoSuchMethodException(id);
                    var lease=dispatch.subscribe(m,0,new Route(id,null,(c,r)->{
                        if(flag("diagnostics"))event(id,"official callback returned");return r;
                    },new FailureFuse(3),failed));
                    diagnostics.registered(id,m.toGenericString(),repairing);event(id+":registered",owner.getName());return lease::unhook;
                },flag("auto_repair"));
            }catch(Exception|LinkageError e){diagnostics.missing(id,e);Log.w(TAG,"Native media callback unavailable "+name,e);}
        }
    }
    private void nativeGate(String id,String owner,String method,String key,boolean forced){
        register(id,new Spec(owner,method,boolean.class),null,(c,r)->{
            if(enabled(key)&&!Objects.equals(r,forced)){event(id+":override","official configuration");return forced;}return r;
        });
    }
    private record SpeedLease(String videoId,Object baseline,Object applied,float speed){}
    private final Map<Object,SpeedLease> appliedSpeed=Collections.synchronizedMap(new WeakHashMap<>());
    private void installPlayerTools(){
        String controller="com.ss.android.videoshop.controller.VideoController";
        String manager="com.bytedance.video.shortvideo.ShortVideoSettingsManager";
        nativeGate("video:auto-next",manager,"isAutoPlayNext","video_no_auto_next",false);
        register("video:prepare-speed",new Spec(controller,"onPrepared",void.class,"com.ss.ttvideoengine.TTVideoEngine"),null,(c,r)->{
            if(adapter==null)return r;
            Object target=c.getThisObject();if(target==null||!Boolean.FALSE.equals(adapter.read(target,"isReleased")))return r;
            Object entity=adapter.read(target,"getPlayEntity"),currentEngine=adapter.read(target,"getVideoEngine");
            if(entity==null||currentEngine==null||currentEngine!=c.getArg(0))return r;
            Object old=adapter.read(target,"getPlaybackParams");
            SpeedLease lease=appliedSpeed.get(target);
            if(lease!=null&&old!=lease.applied()){appliedSpeed.remove(target);lease=null;}
            Object adId=adapter.read(entity,"getAdId");
            String vid=adapter.str(entity,"getVideoId");
            boolean eligible=adId instanceof Number n&&n.longValue()==0&&Boolean.FALSE.equals(adapter.read(entity,"isMusic"))&&!vid.isEmpty();
            float speed=PlaybackPolicy.speed(value("default_speed"));
            if(!enabled("default_speed_enabled")||!eligible||!Float.isFinite(speed)){
                if(lease!=null){restoreSpeed(target,lease);appliedSpeed.remove(target);}
                return r;
            }
            if(lease!=null&&vid.equals(lease.videoId())&&Math.abs(speed-lease.speed())<0.001f)return r;
            Object baseline=lease!=null?lease.baseline():old;
            if(lease==null&&old!=null){
                Object nativeSpeed=adapter.read(old,"getSpeed");
                if(!(nativeSpeed instanceof Number n)||!PlaybackPolicy.normalSpeed(n.floatValue()))return r;
            }
            Class<?> type=Class.forName("com.ss.ttm.player.PlaybackParams",false,loader);
            Object next=type.getConstructor().newInstance();
            type.getMethod("allowDefaults").invoke(next);
            if(old!=null){
                Object pitch=adapter.read(old,"getPitch"),fallback=adapter.read(old,"getAudioFallbackMode");
                if(pitch instanceof Number n&&Float.isFinite(n.floatValue())&&n.floatValue()>0)type.getMethod("setPitch",float.class).invoke(next,n.floatValue());
                if(fallback instanceof Number n)type.getMethod("setAudioFallbackMode",int.class).invoke(next,n.intValue());
            }
            type.getMethod("setSpeed",float.class).invoke(next,speed);
            setPlaybackParams(target,next);
            if(adapter.read(target,"getPlaybackParams")==next){appliedSpeed.put(target,new SpeedLease(vid,baseline,next,speed));event("video:speed-applied","speed="+speed);}
            else event("video:speed-unconfirmed","native parameter ownership not confirmed");return r;
        });
        register("video:release",new Spec(controller,"release",void.class),null,(c,r)->{appliedSpeed.remove(c.getThisObject());return r;});
    }
    private void setPlaybackParams(Object target,Object params)throws Exception{
        Method setter=methodResolver.resolve(new Spec("com.ss.android.videoshop.controller.VideoController","setPlaybackParams",void.class,"com.ss.ttm.player.PlaybackParams").contract(),false,false);
        setter.setAccessible(true);setter.invoke(target,params);
    }
    private void restoreSpeed(Object target,SpeedLease lease)throws Exception{
        if(adapter==null||!Boolean.FALSE.equals(adapter.read(target,"isReleased"))||adapter.read(target,"getPlaybackParams")!=lease.applied())return;
        Class<?> type=Class.forName("com.ss.ttm.player.PlaybackParams",false,loader);
        Object baseline=lease.baseline();
        if(baseline==null){
            baseline=type.getConstructor().newInstance();type.getMethod("allowDefaults").invoke(baseline);
            type.getMethod("setSpeed",float.class).invoke(baseline,1f);
        }
        setPlaybackParams(target,baseline);event("video:speed-restored","owned playback params");
    }
    private void installPlayback(){
        // Only the user's local preference; retain official server availability, scene and audio-focus guards.
        register("background:user-setting",new Spec("com.bytedance.video.shortvideo.setting.ShortVideoLocalSettings$$Impl","isBackgroundPlayByUser",boolean.class),null,(c,r)->{
            if(enabled("background_play")&&!Boolean.TRUE.equals(r)){event("background:local-enabled","native user preference");return true;}return r;
        });
        register("background:effective",new Spec("com.bytedance.video.shortvideo.ShortVideoSettingsManager","isBackgroundPlayEnabled",boolean.class),null,(c,r)->{
            if(flag("diagnostics"))event("background:effective",String.valueOf(r));return r;
        });
        String ms="com.android.bytedance.player.background.mediasession.MediaSessionManager";
        register("media:register-video",new Spec(ms,"registerVideo",void.class,"android.content.Context",DynamicHookResolver.Contract.HOST_REF,DynamicHookResolver.Contract.HOST_REF),null,(c,r)->{event("media:register-video","native media session");return r;});
        register("media:register-series",new Spec(ms,"registerSeriesVideo",void.class,"android.content.Context",DynamicHookResolver.Contract.HOST_REF,DynamicHookResolver.Contract.HOST_REF),null,(c,r)->{event("media:register-series","native media session");return r;});
        register("media:register-single",new Spec(ms,"registerSingleVideo",void.class,"android.content.Context",DynamicHookResolver.Contract.HOST_REF,DynamicHookResolver.Contract.HOST_REF),null,(c,r)->{event("media:register-single","native media session");return r;});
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
