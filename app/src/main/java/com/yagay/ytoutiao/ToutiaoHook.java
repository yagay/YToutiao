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
    private SharedPreferences prefs;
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
    private final PageCleanup pageCleanup=new PageCleanup(this::enabled,this::value,this::event,key->scanInventory.observed(key));
    private final ScanTransport scanTransport=new ScanTransport(scanInventory,key->Rules.lines(value(key)));
    private volatile boolean scanningHostAttached;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final WebEnhancements webTools=new WebEnhancements(this::enabled,this::value,this::event,n->scanInventory.observed("search_web_ads",n));
    private final CommentSelection commentSelection=new CommentSelection(this::enabled,this::event);
    private final Map<String,Method> resolutions=new ConcurrentHashMap<>();
    private final Map<String,AtomicInteger> counts=new ConcurrentHashMap<>();
    private final Diagnostics diagnostics=new Diagnostics();
    private volatile DiagnosticStore diagnosticStore;
    private volatile String diagnosticEpoch="initial";
    private volatile boolean detailedDiagnostics;
    private final Map<Object,Boolean> skipped=Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<View,Integer> hiddenViews=Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<View,OwnedView> mineViews=Collections.synchronizedMap(new WeakHashMap<>());
    private record OwnedView(String key,int visibility){}
    private final Map<TextView,String> selectable=Collections.synchronizedMap(new WeakHashMap<>());
    private final Set<String> installed=ConcurrentHashMap.newKeySet();
    private final java.util.concurrent.ExecutorService resolverWorker=java.util.concurrent.Executors.newSingleThreadExecutor(r->{
        Thread t=new Thread(r,"YToutiao-resolver");t.setDaemon(true);return t;
    });
    private final HookRepairEngine engine=new HookRepairEngine(r->main.postDelayed(()->resolverWorker.execute(r),500),s->{Log.i(TAG,s);diagnostics.repair(s);});
    private final java.util.concurrent.atomic.AtomicBoolean semanticStarted=new java.util.concurrent.atomic.AtomicBoolean();
    private final java.util.concurrent.atomic.AtomicBoolean mediaStarted=new java.util.concurrent.atomic.AtomicBoolean();
    private volatile Rules.Snapshot filterSnapshot;
    private record Route(String id,Before before,After after,FailureFuse fuse,Runnable failed){}
    private final SharedHookDispatch<Method,Route,XposedInterface.Chain> dispatch=
        new SharedHookDispatch<>((method,call)->{
            var handle=hook(method).intercept(call::invoke);return handle::unhook;
        },this::dispatchRoutes);
    private Object dispatchRoutes(List<Route> routes,XposedInterface.Chain c)throws Throwable{
        Object[] args=null;boolean conflict=false;Route changedRoute=null;
        boolean timed=detailedDiagnostics;
        for(Route route:routes){
            if(route.fuse().open()||route.before()==null)continue;
            diagnostics.begin(route.id());long start=timed?System.nanoTime():0;
            try{
                Object[] changed=route.before().run(c);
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
    private boolean flag(String key){return prefs!=null && prefs.getBoolean(key,Rules.defaultFlag(key));}
    private boolean enabled(String key){return Rules.effectiveFlag(key,flag("enabled"),flag(key),flag("ads_master"));}
    private String value(String key){return prefs==null?"":prefs.getString(key,"");}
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
    @Override public synchronized void onPackageReady(XposedModuleInterface.PackageReadyParam p){
        if(!HOST.equals(p.getPackageName()) || !p.isFirstPackage() || started || !HOST.equals(Application.getProcessName()))return;
        started=true;loader=p.getClassLoader();appInfo=p.getApplicationInfo();diskCache=new ResolutionCache(appInfo);
        try{prefs=getRemotePreferences(Rules.GROUP);}catch(Exception e){Log.w(TAG,"Remote preferences unavailable",e);return;}
        diagnosticEpoch=prefs.getString("diagnostic_epoch","initial");detailedDiagnostics=flag("diagnostics");
        diagnosticStore=new DiagnosticStore(appInfo,()->{
            String report=diagnosticSnapshot();
            scanTransport.offerEvidence(report);
            return report;
        });
        diagnosticStore.start();
        try{adapter=new ContentAdapter(loader);}catch(Exception|LinkageError e){Log.w(TAG,"Content model unmatched",e);diagnostics.missing("feed:content-model",e);}
        installScanContext();
        installFeed("com.bytedance.article.feed.data.TTFeedViewModel");
        installFeed("com.bytedance.news.feedbiz.data.CommonFeedViewModel");
        installVideoFeed();installAds();installSearchAds();installNavigation();installMine();installReading();installWebEnhancements();installCommentSelection();installRelated();installPlayback();installPlayerTools();installNativePlaybackEnhancements();scheduleSemanticRoutes();
        Log.i(TAG,"Ready: "+engine.summary()+dispatch.summary());diagnosticStore.checkpoint();
        try{listener=(p0,k)->{
            synchronized(this){filterSnapshot=null;}
            detailedDiagnostics=flag("diagnostics");
            String nextEpoch=prefs.getString("diagnostic_epoch","initial");
            if(!Objects.equals(nextEpoch,diagnosticEpoch)){
                diagnosticEpoch=nextEpoch;counts.clear();diagnostics.clear();diagnosticStore.clearPrevious();
            }
            if("diagnostic_checkpoint".equals(k))diagnosticStore.checkpoint();
            if(k==null||Set.of("enabled","search_ads","system_media","diagnostics").contains(k))scheduleSemanticRoutes();
            if(k==null||k.equals("enabled")||k.startsWith("mine_")||k.startsWith("settings_"))main.post(pageCleanup::refresh);
            if(k==null||k.equals("enabled")||k.equals("ads_master")||k.equals("article_ads")||k.startsWith("mine_")||k.equals("article_related")||k.equals("video_related_ads")||k.equals("video_related_live")||k.equals("read_select")||k.equals("read_comment_select"))main.post(this::restoreOwnedViews);
            if("diagnostics".equals(k))Log.i(TAG,engine.summary()+dispatch.summary());
            if(k==null||Set.of("enabled","ads_master","read_select","read_comment_select","search_web_ads","search_web_select","search_selectors").contains(k)){
                main.post(()->{webTools.refreshOwned();commentSelection.restoreDisabled();});
            }
        };prefs.registerOnSharedPreferenceChangeListener(listener);}catch(Exception e){Log.w(TAG,"Preference listener unavailable",e);}
    }
    private void installScanContext(){
        // Only capture the official main Activity context, without global Application hooks or hidden APIs.
        register("scan:context",new Spec(MAIN,"doOnResume",void.class),null,(c,r)->{
            if(c.getThisObject() instanceof Activity a){attachScan(a);pageCleanup.attach(a);}return r;
        });
    }
    private void attachScan(Activity a){if(!scanningHostAttached){scanTransport.attach(a);scanningHostAttached=true;}}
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
        return diagnostics.report(key->Boolean.TRUE.equals(configuration.get(key)),epoch,registrationSummary,physicalSummary)+scanInventory.diagnosticReport();
    }
    private record Spec(String owner,String name,Class<?> result,String... params){
        String key(){return owner+"#"+name+Arrays.toString(params);}
        boolean hasObfuscatedParameters(){return Arrays.stream(params).anyMatch(p->p.startsWith("X."));}
        boolean shapeAllowed(){
            // Stable business class/method and at least one stable parameter must anchor the contract.
            return !owner.startsWith("X.")&&hasObfuscatedParameters()&&Arrays.stream(params).anyMatch(p->!p.startsWith("X."));
        }
        boolean valid(Method m){
            if(m==null||!m.getDeclaringClass().getName().equals(owner)||!m.getName().equals(name)||m.getReturnType()!=result
                ||Modifier.isAbstract(m.getModifiers())||m.isBridge()||m.isSynthetic()||m.getParameterCount()!=params.length)return false;
            Class<?>[] actual=m.getParameterTypes();
            for(int i=0;i<params.length;i++){
                if(actual[i].getName().equals(params[i]))continue;
                if(!shapeAllowed()||!params[i].startsWith("X.")||actual[i].isPrimitive()||actual[i].isArray()||!actual[i].getName().startsWith("X."))return false;
            }
            return true;
        }
    }
    private Method exactMethod(Spec s)throws ReflectiveOperationException{
        Class<?> c=Class.forName(s.owner(),false,loader);Method found=null;
        for(Method m:c.getDeclaredMethods())if(s.valid(m)){
            if(found!=null)throw new NoSuchMethodException("ambiguous "+s.key());found=m;
        }
        if(found==null)throw new NoSuchMethodException(s.key());
        return found;
    }
    private Method resolve(Spec spec,boolean force)throws ReflectiveOperationException{
        var resolved=VerifiedResolution.resolve(force,()->{
            Method m=resolutions.get(spec.key());if(m!=null)return m;
            if(diskCache!=null&&diskCache.contains(spec.key()))try{return exactMethod(spec);}catch(ReflectiveOperationException|LinkageError ignored){}
            return null;
        },()->{resolutions.remove(spec.key());if(diskCache!=null)diskCache.remove(spec.key());},
        m->{resolutions.put(spec.key(),m);if(diskCache!=null)diskCache.put(spec.key());},
        ()->exactMethod(spec),spec::valid);
        event("resolver:source",resolved.source().name());return resolved.value();
    }
    private interface Before{Object[] run(XposedInterface.Chain c)throws Throwable;}
    private interface After{Object run(XposedInterface.Chain c,Object original)throws Throwable;}
    private void register(String id,Spec s,Before before,After after){
        if(!installed.add(s.key()))return;
        diagnostics.declared(id,s.key());
        try{
            engine.install(id,(failed,repairing)->{
                Method m=resolve(s,repairing);
                var handle=dispatch.subscribe(m,0,new Route(id,before,after,new FailureFuse(3),failed));
                diagnostics.registered(id,m.toGenericString(),repairing);
                Log.i(TAG,"Matched "+id+" "+m.toGenericString());return handle::unhook;
            },flag("auto_repair"));
        }catch(Exception|LinkageError e){installed.remove(s.key());diagnostics.missing(id,e);Log.w(TAG,"Unmatched "+id,e);}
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
        register("ads:feed-autoplay",new Spec(mgr,"isFeedAdEnablePlayInCell",boolean.class),null,(c,r)->enabled("ad_autoplay")?false:r);
        register("search:autoplay",new Spec(mgr,"isSearchFeedAutoPlayEnable",boolean.class),null,(c,r)->enabled("search_autoplay")?false:r);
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
        String p="com.bytedance.minepage.page.profile.view.",model="com.bytedance.minepage.model.mine.";
        mine("mine_mall",p+"MineMallContainerView","setData",model+"MineBean");
        mine("mine_mall",p+"MineMallContainerView","setEcomAreaData","java.lang.String");
        mine("mine_mall",p+"MinePageMallLoopDisplayView","setData",model+"MineBean$ItemListBean");
        mine("mine_coin",p+"MinePageLuckyCatContainerView","updateData","java.lang.String","java.lang.String");
        mine("mine_banner",p+"MinePageBannerView","setData","com.ss.android.profile.model.NewProfileInfoModel");
        mine("mine_banner",p+"MinePageBannerView","updateBanner");
        mine("mine_carousel","com.bytedance.minepage.v2.marketingcarousel.MarketingCarouselContainerView","setData","java.util.List",model+"MineBean");
        mine("mine_ai",p+"MineAiContainerView","setData",model+"MarketingZoneModel");
        mine("mine_ai",p+"MineAiContainerView","showAiContainerView");
        mine("mine_audio",p+"AudioProfileCardView","setData",model+"MarketingZoneModel");
        mine("mine_live",p+"MinePageLiveView","setData","com.ss.android.profile.model.NewProfileInfoModel","kotlin.jvm.functions.Function0");
        String brand="com.bytedance.minepage.v2.brand_ad.MineTabTopBrandAdView";
        mine("mine_brand",brand,"bindView","X.QN5","X.UIS","com.bytedance.minepage.v2.brand_ad.MineTabTopBrandEventCallback","kotlin.jvm.functions.Function0","com.ss.android.profile.view.ProfileHeaderViewPager","android.view.ViewGroup");
        mine("mine_brand",brand,"onVisible","java.lang.String");
        mine("mine_brand",brand,"expandWithAnim","java.lang.String");
        // Discover typed child setters from the official personal-page container, not generic view names/text.
        String top=p+"MinePageTopContainerView";
        Map<String,String> typed=Map.ofEntries(
            Map.entry(p+"PlayletAlbumMinePageBanner","mine_playlet"),
            Map.entry("com.bytedance.live_ecommerce.tab.story.LiveStoryContainerView","mine_mall"),
            Map.entry(p+"MineMallContainerView","mine_mall"),
            Map.entry(p+"MinePageMallLoopDisplayView","mine_mall"),
            Map.entry(p+"MineAiContainerView","mine_ai"),
            Map.entry(p+"AudioProfileCardView","mine_audio"),
            Map.entry(p+"MinePageBannerView","mine_banner"),
            Map.entry(p+"operation.MinePageAutoBanner","mine_banner"));
        try{
            Class<?> owner=Class.forName(top,false,loader);
            Map<String,List<Method>> candidates=new LinkedHashMap<>();
            for(Method m:owner.getDeclaredMethods()){
                if(Modifier.isStatic(m.getModifiers())||Modifier.isAbstract(m.getModifiers())||m.isBridge()||m.isSynthetic()||m.getReturnType()!=void.class||m.getParameterCount()!=1)continue;
                Class<?> param=m.getParameterTypes()[0];
                if(View.class.isAssignableFrom(param)&&typed.containsKey(param.getName())&&m.getName().startsWith("set"))candidates.computeIfAbsent(param.getName(),k->new ArrayList<>()).add(m);
            }
            for(var entry:typed.entrySet()){
                List<Method> matches=candidates.getOrDefault(entry.getKey(),List.of());String key=entry.getValue();
                if(matches.size()!=1){event("mine:typed-scan","candidates="+matches.size());continue;}
                Method m=matches.get(0);
                register(key+":"+m.getName(),new Spec(top,m.getName(),void.class,entry.getKey()),null,(c,r)->{
                    if(c.getArg(0) instanceof View v)mineVisibility(key,v);return r;
                });
            }
        }catch(Exception|LinkageError e){event("mine:typed-scan-error",e.getClass().getSimpleName());}
    }
    private final Map<Object,java.lang.ref.WeakReference<View>> functionOwners=Collections.synchronizedMap(new WeakHashMap<>());
    private void rememberFunctionOwner(Object object){
        if(!(object instanceof View view))return;
        Object adapter=NativePageCleanup.field(view,"adapter");
        if(adapter!=null)functionOwners.put(adapter,new java.lang.ref.WeakReference<>(view));
    }
    private void installMineFunctionAdapter(){
        String block="com.bytedance.minepage.page.profile.view.MineFunctionBlockView";
        register("mine:block-data",new Spec(block,"setData",void.class,"com.bytedance.minepage.model.mine.MineBean$ItemListBean","boolean"),c->{rememberFunctionOwner(c.getThisObject());return null;},(c,r)->{rememberFunctionOwner(c.getThisObject());return r;});
        register("mine:block-style",new Spec(block,"setIsSelfStyle",void.class,"boolean"),null,(c,r)->{rememberFunctionOwner(c.getThisObject());return r;});
        // 17.6.9 DEX setData(List,List) stores both lists in e/g and notifies the RecyclerView.
        String owner="com.bytedance.minepage.page.profile.view.MinePageFunctionAdapter";
        String method="setData";
        try{
            Class<?> type=Class.forName(owner,false,loader);
            List<Method> candidates=new ArrayList<>();
            for(Method m:type.getDeclaredMethods())if(!Modifier.isStatic(m.getModifiers())&&!Modifier.isAbstract(m.getModifiers())&&!m.isBridge()&&!m.isSynthetic()&&m.getReturnType()==void.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{List.class,List.class}))candidates.add(m);
            Method exact=null;for(Method m:candidates)if(m.getName().equals("setData"))exact=m;
            if(exact==null){if(candidates.size()!=1){event("mine:adapter-unresolved","ambiguous signature");return;}method=candidates.get(0).getName();}
        }catch(Exception|LinkageError e){event("mine:adapter-unresolved",e.getClass().getSimpleName());return;}
        register("mine:adapter-data",new Spec(owner,method,void.class,"java.util.List","java.util.List"),c->{
            var ref=functionOwners.get(c.getThisObject());View blockView=ref==null?null:ref.get();
            if(blockView==null||!Boolean.TRUE.equals(NativePageCleanup.field(blockView,"isSelfStyle"))||Looper.myLooper()!=Looper.getMainLooper())return null;
            Object[] args=c.getArgs().toArray();boolean changed=false;
            for(int i=0;i<2;i++){
                if(!(args[i] instanceof List<?> original)||original.isEmpty())continue;
                // Unknown model shapes are preserved. Empty results are protected until host layout is verified.
                Map<String,Integer> removed=new LinkedHashMap<>();
                List<?> next=Rules.filtered(original,item->{
                    String key=NativePageCleanup.itemRole(item);if(key==null)return false;
                    scanInventory.observed(key);if(!enabled(key))return false;
                    removed.merge(key,1,Integer::sum);return true;
                },false);
                if(next!=original){
                    args[i]=next;changed=true;
                    removed.forEach((key,count)->event(key+":hidden","native adapter count="+count));
                    event("mine:adapter-filtered","count="+(original.size()-next.size()));
                }
            }
            return changed?args:null;
        },null);
    }
    private void mine(String key,String owner,String method,String...args){
        register(key+":"+owner+"#"+method,new Spec(owner,method,void.class,args),null,(c,r)->{
            if(c.getThisObject() instanceof View v)mineVisibility(key,v);return r;
        });
    }
    private void mineVisibility(String key,View v){
        if(Looper.myLooper()!=Looper.getMainLooper())return;
        if(v.getVisibility()==View.VISIBLE)scanInventory.observed(key);
        if(enabled(key)){
            if(v.getVisibility()!=View.GONE){mineViews.put(v,new OwnedView(key,v.getVisibility()));v.setVisibility(View.GONE);event(key+":hidden","native container");}
        }else{
            OwnedView saved=mineViews.remove(v);
            if(saved!=null&&v.getVisibility()==View.GONE)v.setVisibility(saved.visibility());
        }
    }
    private void installAds(){
        register("splash",new Spec(SPLASH,"tryShowSplashTopView",void.class,"boolean"),null,(c,r)->{
            Object target=c.getThisObject();
            // After official show path, skip only an observed active ad on the main thread.
            main.post(()->{try{
                if(target==null)return;
                if(adapter==null||!(adapter.bool(target,"isSplashAdShow")||adapter.bool(target,"isTopViewAdShowing"))){skipped.remove(target);return;}
                scanInventory.observed("splash_ads");
                if(!enabled("splash_ads")||skipped.containsKey(target))return;
                target.getClass().getMethod("skipAd").invoke(target);skipped.put(target,Boolean.TRUE);event("splash:hide","native container hide only");
            }catch(Exception|LinkageError e){event("splash:skip-error",e.getClass().getSimpleName());}});
            return r;
        });
        String ad="com.bytedance.news.ad.api.domain.detail.IDetailAd";
        register("detail:traditional",new Spec(DETAIL,"bindDetailAd",void.class,ad,"int"),null,this::detail);
        register("detail:traditional2",new Spec(DETAIL,"bindDetailAd",void.class,ad,"boolean","X.Ltt"),null,this::detail);
        register("detail:kmp",new Spec(KMP_DETAIL,"innerBindAdInfo",void.class,ad,"X.LtS","X.LhT"),null,this::detail);
        register("detail:visibility",new Spec(DETAIL,"controlVisibility",void.class,"int"),null,this::detail);
        register("search:word-ad",new Spec("com.android.bytedance.respaces.ad.search_word.SearchWordAdServiceImpl","cacheSearchWordInfo",void.class,"com.bytedance.android.ttdocker.cellref.CellRef"),null,(c,r)->{scanInventory.observed("search_ads");event("search:ad-observed","native cache");return r;});
        // Search/video ad factory return contracts not verified; observe, do not return null.
        try{
            Class<?> type=Class.forName("com.bytedance.news.ad.api.domain.shortvideo.IShortVideoAd",false,loader);
            register("video:ad-observe",new Spec("com.bytedance.news.ad.shortvideo.services.ShortVideoAdServiceImpl","constructShortVideoAd",type,"org.json.JSONObject"),null,(c,r)->{if(r!=null){scanInventory.observed("video_ads");event("video:ad-observed","factory");}return r;});
        }catch(Exception|LinkageError e){Log.w(TAG,"Video ad contract missing",e);}
    }
    private Object detail(XposedInterface.Chain c,Object result){
        if(Looper.myLooper()!=Looper.getMainLooper())return result;
        Object target=c.getThisObject();Object obj=target instanceof View?target:adapter==null?null:adapter.read(target,"getDetailAdLayoutView");
        if(obj instanceof View v&&v.getVisibility()==View.VISIBLE){scanInventory.observed("article_ads");if(enabled("article_ads")){hiddenViews.put(v,v.getVisibility());v.setVisibility(View.GONE);event("detail:hidden","container");}}
        return result;
    }
    private void restoreOwnedViews(){
        synchronized(mineViews){var it=mineViews.entrySet().iterator();while(it.hasNext()){var entry=it.next();if(!enabled(entry.getValue().key())){View v=entry.getKey();if(v!=null&&v.getVisibility()==View.GONE)v.setVisibility(entry.getValue().visibility());it.remove();}}}
        if(!enabled("article_ads")){synchronized(hiddenViews){hiddenViews.forEach((v,old)->{if(v.getVisibility()==View.GONE)v.setVisibility(old);});hiddenViews.clear();}}
        synchronized(selectable){
            var it=selectable.entrySet().iterator();while(it.hasNext()){
                var entry=it.next();TextView v=entry.getKey();
                if(!enabled(entry.getValue())){if(v!=null&&v.isTextSelectable())v.setTextIsSelectable(false);it.remove();}
            }
        }
    }
    private void installNavigation(){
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
        },null);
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
    private void installReading(){
        for(String owner:List.of("com.bytedance.ugc.article.detail.container.ArticleDetailActivity","com.bytedance.ugc.article.detail.kmp.impl.activity.ArticleDetailKmpActivity"))
        register("reading:select:"+owner,new Spec(owner,"onWindowFocusChanged",void.class,"boolean"),null,(c,r)->{
            if(!enabled("read_select")||!Boolean.TRUE.equals(c.getArg(0))||!(c.getThisObject() instanceof Activity a)||Looper.myLooper()!=Looper.getMainLooper())return r;
            ArrayDeque<View> queue=new ArrayDeque<>();queue.add(a.getWindow().getDecorView());int visited=0;
            while(!queue.isEmpty()&&visited++<500){
                View v=queue.removeFirst();
                if(v instanceof TextView t&&v.getId()!=View.NO_ID){
                    String name="";try{name=a.getResources().getResourceEntryName(v.getId());}catch(Exception ignored){}
                    // Comment selection is owned by its binding/recycling hook, not a second traversal.
                    if(enabled("read_select")&&Set.of("article_content","article_body","article_text","content_text").contains(name)&&!t.isTextSelectable()){
                        selectable.putIfAbsent(t,"read_select");t.setTextIsSelectable(true);event("reading:selectable","native article text");
                    }
                }
                if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount()&&queue.size()<500;i++)queue.add(g.getChildAt(i));
            }return r;
        });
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
            for(String callback:List.of("onDomReady","onRenderFinish")){
                register("article-web:"+owner+"#"+callback,new Spec(owner,callback,void.class,"android.webkit.WebView","android.net.Uri"),null,(c,r)->{
                    if(c.getArg(0) instanceof android.webkit.WebView w)webTools.navigate(w,false);return r;
                });
            }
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
                Field field=null;
                for(Field candidate:base.getDeclaredFields())if(!Modifier.isStatic(candidate.getModifiers())&&candidate.getType()==TextView.class){
                    if(field!=null){field=null;break;}field=candidate;
                }
                if(field!=null){field.setAccessible(true);if(field.get(target) instanceof TextView t)commentSelection.release(t);}
            }
            return null;
        },null);
        register("comment:native-selection",new Spec("com.bytedance.ugc.comment.impl.CmtTextViewSelectServiceImpl","initTextViewSelectAbility",void.class,"X.UfG","android.widget.TextView","android.content.Context"),null,(c,r)->{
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
            if(adapter.bool(c.getThisObject(),"isBackgroundPlayEnabled")){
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
        register("video:auto-next",new Spec(manager,"isAutoPlayNext",boolean.class),null,(c,r)->enabled("video_no_auto_next")?false:r);
        register("video:prepare-speed",new Spec(controller,"onPrepared",void.class,"com.ss.ttvideoengine.TTVideoEngine"),null,(c,r)->{
            if(adapter==null)return r;
            Object target=c.getThisObject();if(target==null||adapter.bool(target,"isReleased"))return r;
            Object entity=adapter.read(target,"getPlayEntity"),currentEngine=adapter.read(target,"getVideoEngine");
            if(entity==null||currentEngine==null||currentEngine!=c.getArg(0))return r;
            Object old=adapter.read(target,"getPlaybackParams");
            SpeedLease lease=appliedSpeed.get(target);
            if(lease!=null&&old!=lease.applied()){appliedSpeed.remove(target);lease=null;}
            Object adId=adapter.read(entity,"getAdId");
            String vid=adapter.str(entity,"getVideoId");
            boolean eligible=adId instanceof Number n&&n.longValue()==0&&!adapter.bool(entity,"isMusic")&&!vid.isEmpty();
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
            target.getClass().getMethod("setPlaybackParams",type).invoke(target,next);
            if(adapter.read(target,"getPlaybackParams")==next)appliedSpeed.put(target,new SpeedLease(vid,baseline,next,speed));
            event("video:speed-applied","speed="+speed);return r;
        });
        register("video:release",new Spec(controller,"release",void.class),null,(c,r)->{appliedSpeed.remove(c.getThisObject());return r;});
    }
    private void restoreSpeed(Object target,SpeedLease lease)throws Exception{
        if(adapter==null||adapter.bool(target,"isReleased")||adapter.read(target,"getPlaybackParams")!=lease.applied())return;
        Class<?> type=Class.forName("com.ss.ttm.player.PlaybackParams",false,loader);
        Object baseline=lease.baseline();
        if(baseline==null){
            baseline=type.getConstructor().newInstance();type.getMethod("allowDefaults").invoke(baseline);
            type.getMethod("setSpeed",float.class).invoke(baseline,1f);
        }
        target.getClass().getMethod("setPlaybackParams",type).invoke(target,baseline);event("video:speed-restored","owned playback params");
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
        register("media:register-video",new Spec(ms,"registerVideo",void.class,"android.content.Context","X.SuH","X.SuL"),null,(c,r)->{event("media:register-video","native media session");return r;});
        register("media:register-series",new Spec(ms,"registerSeriesVideo",void.class,"android.content.Context","X.SuH","X.SuN"),null,(c,r)->{event("media:register-series","native media session");return r;});
        register("media:register-single",new Spec(ms,"registerSingleVideo",void.class,"android.content.Context","X.SuH","X.SuI"),null,(c,r)->{event("media:register-single","native media session");return r;});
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
