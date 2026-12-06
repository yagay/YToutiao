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
    private final Handler main=new Handler(Looper.getMainLooper());
    private final WebEnhancements webTools=new WebEnhancements(this::enabled,this::value,this::event);
    private final CommentSelection commentSelection=new CommentSelection(this::enabled,this::event);
    private final Map<String,Method> resolutions=new ConcurrentHashMap<>();
    private final Map<String,AtomicInteger> counts=new ConcurrentHashMap<>();
    private final Map<Object,Boolean> skipped=Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<View,Integer> hiddenViews=Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<View,OwnedView> mineViews=Collections.synchronizedMap(new WeakHashMap<>());
    private record OwnedView(String key,int visibility){}
    private final Map<TextView,Boolean> selectable=Collections.synchronizedMap(new WeakHashMap<>());
    private final HookRepairEngine engine=new HookRepairEngine(r->main.postDelayed(r,500),s->Log.i(TAG,s));
    private final Set<String> installed=new HashSet<>();
    private record Route(String id,Before before,After after,FailureFuse fuse,Runnable failed){}
    private final SharedHookDispatch<Method,Route,XposedInterface.Chain> dispatch=
        new SharedHookDispatch<>((method,call)->{
            var handle=hook(method).intercept(call::invoke);return handle::unhook;
        },this::dispatchRoutes);
    private Object dispatchRoutes(List<Route> routes,XposedInterface.Chain c)throws Throwable{
        Object[] args=null;boolean conflict=false;
        for(Route route:routes){
            if(route.fuse().open()||route.before()==null)continue;
            try{
                Object[] changed=route.before().run(c);
                if(changed!=null){if(args!=null)conflict=true;else args=changed;}
                if(route.after()==null)route.fuse().success();
            }catch(Exception|LinkageError e){routeFailure(route,e);}
        }
        // Two independent rewrites must not silently overwrite each other.
        Object result=(args==null||conflict)?c.proceed():c.proceed(args);
        for(Route route:routes){
            if(route.fuse().open()||route.after()==null)continue;
            try{result=route.after().run(c,result);route.fuse().success();}
            catch(Exception|LinkageError e){routeFailure(route,e);}
        }
        if(conflict)event("dispatch:conflict","kept original args");
        return result;
    }
    private void routeFailure(Route route,Throwable e){
        if(route.fuse().failure())route.failed().run();
        event(route.id()+":error",e.getClass().getSimpleName());
    }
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
        installVideoFeed();installAds();installSearchAds();installNavigation();installMine();installReading();installWebEnhancements();installCommentSelection();installRelated();installPlayback();installPlayerTools();installNativePlaybackEnhancements();
        Log.i(TAG,"Ready: "+engine.summary()+dispatch.summary());
        try{listener=(p0,k)->{
            if(k==null||k.equals("enabled")||k.equals("article_ads")||k.startsWith("mine_")||k.equals("article_related")||k.equals("video_related_ads")||k.equals("video_related_live")||k.equals("read_select")||k.equals("read_comment_select"))main.post(this::restoreOwnedViews);
            if("diagnostics".equals(k))Log.i(TAG,engine.summary()+dispatch.summary());
            if(k==null||Set.of("enabled","read_select","read_comment_select","search_web_ads","search_web_select","search_selectors").contains(k)){
                main.post(()->{webTools.refreshOwned();commentSelection.restoreDisabled();});
            }
        };prefs.registerOnSharedPreferenceChangeListener(listener);}catch(Exception e){Log.w(TAG,"Preference listener unavailable",e);}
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
                if(!shapeAllowed()||!params[i].startsWith("X.")||actual[i].isPrimitive()||actual[i].isArray()||actual[i]==Object.class)return false;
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
        return VerifiedResolution.resolve(force,()->{
            Method m=resolutions.get(spec.key());if(m!=null)return m;
            if(diskCache!=null&&diskCache.contains(spec.key()))try{return exactMethod(spec);}catch(ReflectiveOperationException|LinkageError ignored){}
            return null;
        },()->{resolutions.remove(spec.key());if(diskCache!=null)diskCache.remove(spec.key());},
        m->{resolutions.put(spec.key(),m);if(diskCache!=null)diskCache.put(spec.key());},
        ()->exactMethod(spec),spec::valid).value();
    }
    private interface Before{Object[] run(XposedInterface.Chain c)throws Throwable;}
    private interface After{Object run(XposedInterface.Chain c,Object original)throws Throwable;}
    private void register(String id,Spec s,Before before,After after){
        if(!installed.add(s.key()))return;
        try{
            engine.install(id,(failed,repairing)->{
                Method m=resolve(s,repairing);
                var handle=dispatch.subscribe(m,0,new Route(id,before,after,new FailureFuse(3),failed));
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
        return cfg.matches(i)||i.recognized()&&(i.types().stream().anyMatch(this::flag)||flag("author_ids_enabled")&&!i.authorId().isEmpty()&&Rules.lines(value("author_ids")).contains(i.authorId()));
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
        try{
            Class<?> response=Class.forName("com.bytedance.smallvideo.depend.feed.IFeedResponse",false,loader);
            Method contract=response.getMethod("getData");
            if(contract.getReturnType()!=List.class||contract.getParameterCount()!=0)throw new NoSuchMethodException("IFeedResponse.getData");
            engine.install("video:feed-scope",(failed,repairing)->{
                Method presenter=videoPresenter();
                var handle=hook(presenter).intercept(c->{
                    Object item=c.getArg(1);
                    if(!flag("enabled")||adapter==null||item==null||!response.isInstance(item))return c.proceed();
                    if(!ensureResponseGetter(item,response))return c.proceed();
                    ArrayDeque<Object> stack=videoFeedScope.get();
                    if(stack==null){stack=new ArrayDeque<>();videoFeedScope.set(stack);}
                    stack.push(item);
                    try{return c.proceed();}finally{stack.pop();if(stack.isEmpty())videoFeedScope.remove();}
                });
                event("video:presenter-registered",presenter.getName());return handle::unhook;
            },false);
        }catch(Exception|LinkageError ex){Log.w(TAG,"Short video feed unavailable",ex);}
    }
    private synchronized boolean ensureResponseGetter(Object response,Class<?> contract){
        try{
            Method m=response.getClass().getMethod("getData");
            if(m.getReturnType()!=List.class||m.getParameterCount()!=0||Modifier.isAbstract(m.getModifiers())
                ||Modifier.isStatic(m.getModifiers())||m.isBridge()||!contract.isAssignableFrom(response.getClass()))return false;
            if(responseGetters.contains(m))return true;
            if(attemptedResponseGetters.size()>=16||!attemptedResponseGetters.add(m))return false;
            String id="video:response:"+m.getDeclaringClass().getName();
            engine.install(id,(failed,repairing)->{
                var lease=dispatch.subscribe(m,0,new Route(id,null,(c,r)->{
                    ArrayDeque<Object> stack=videoFeedScope.get();
                    if(stack==null||stack.isEmpty()||stack.peek()!=c.getThisObject()||!(r instanceof List<?> list)||adapter==null)return r;
                    Rules.Config cfg=config();if(!cfg.enabled())return r;
                    List<?> result=Rules.filtered(list,o->shouldDrop(cfg,o),cfg.allowEmpty());
                    if(result!=list)event("video:feed-removed","count="+(list.size()-result.size()));
                    return result;
                },new FailureFuse(3),failed));
                return lease::unhook;
            },false);
            responseGetters.add(m);event("video:response-registered",m.getDeclaringClass().getName());return true;
        }catch(Exception|LinkageError ex){event("video:response-unmatched",ex.getClass().getSimpleName());return false;}
    }
    private void installSearchAds(){
        registerSemanticGate("search:banner","BannerSearchComponent","search_ads");
        registerSemanticGate("search:topbar","TopBarSearchComponent","search_ads");
        String mgr="com.bytedance.video.shortvideo.ShortVideoSettingsManager";
        register("ads:feed-autoplay",new Spec(mgr,"isFeedAdEnablePlayInCell",boolean.class),null,(c,r)->enabled("ad_autoplay")?false:r);
        register("search:autoplay",new Spec(mgr,"isSearchFeedAutoPlayEnable",boolean.class),null,(c,r)->enabled("search_autoplay")?false:r);
    }
    private void registerSemanticGate(String id,String marker,String flagKey){
        try{
            engine.install(id,(failed,repairing)->{
                Method m=SemanticResolver.searchGate(appInfo,loader,marker,diskCache,repairing);
                var handle=dispatch.subscribe(m,0,new Route(id,null,(c,original)->{
                    if(enabled(flagKey)&&Boolean.TRUE.equals(original)){event(id+":blocked","native eligibility");return false;}
                    return original;
                },new FailureFuse(3),failed));
                event(id+":registered",m.getDeclaringClass().getName()+"#"+m.getName());return handle::unhook;
            },flag("auto_repair"));
        }catch(Exception|LinkageError e){Log.w(TAG,"Semantic gate unmatched "+id,e);}
    }
    private void installMine(){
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
        String top=p+"MinePageTopContainerView";
        for(String[] target:new String[][]{
            {"mine_playlet","setPlayletAlbumBanner",p+"PlayletAlbumMinePageBanner"},
            {"mine_mall","setLiveStoryContainerView","com.bytedance.live_ecommerce.tab.story.LiveStoryContainerView"},
            {"mine_mall","setMallContainerView",p+"MineMallContainerView"},
            {"mine_ai","setAiContainerView",p+"MineAiContainerView"},
            {"mine_audio","setAudioContainerView",p+"AudioProfileCardView"}}){
            String key=target[0];
            register(key+":"+target[1],new Spec(top,target[1],void.class,target[2]),null,(c,r)->{if(c.getArg(0) instanceof View v)mineVisibility(key,v);return r;});
        }
    }
    private void mine(String key,String owner,String method,String...args){
        register(key+":"+owner+"#"+method,new Spec(owner,method,void.class,args),null,(c,r)->{
            if(c.getThisObject() instanceof View v)mineVisibility(key,v);return r;
        });
    }
    private void mineVisibility(String key,View v){
        if(Looper.myLooper()!=Looper.getMainLooper())return;
        if(enabled(key)){
            if(v.getVisibility()!=View.GONE){mineViews.put(v,new OwnedView(key,v.getVisibility()));v.setVisibility(View.GONE);event(key+":hidden","native container");}
        }else{
            OwnedView saved=mineViews.remove(v);
            if(saved!=null&&v.getVisibility()==View.GONE)v.setVisibility(saved.visibility());
        }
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
        synchronized(mineViews){var it=mineViews.entrySet().iterator();while(it.hasNext()){var entry=it.next();if(!enabled(entry.getValue().key())){View v=entry.getKey();if(v!=null&&v.getVisibility()==View.GONE)v.setVisibility(entry.getValue().visibility());it.remove();}}}
        if(!enabled("article_ads")){synchronized(hiddenViews){hiddenViews.forEach((v,old)->{if(v.getVisibility()==View.GONE)v.setVisibility(old);});hiddenViews.clear();}}
        if(!enabled("read_select")&&!enabled("read_comment_select")){synchronized(selectable){selectable.forEach((v,old)->{if(v.isTextSelectable())v.setTextIsSelectable(old);});selectable.clear();}}
    }
    private void installNavigation(){
        register("tabs",new Spec("com.ss.android.article.base.feature.main.presenter.interactors.tabs.container.TabProviderContainer","updateTabs",void.class,"java.util.List","java.util.List","com.ss.android.article.base.feature.personalize.model.event.PersonalizeTabLoadedEvent"),c->{
            if(!(c.getArg(0) instanceof List<?> a)||!(c.getArg(1) instanceof List<?> b))return null;
            // Preserve the old ID list; the native method uses it for removal bookkeeping.
            if(b.isEmpty()||b.stream().anyMatch(o->!(o instanceof String)))return null;
            Set<String> blocked=Rules.lines(value("tabs"));ArrayList<Object> next=new ArrayList<>();
            for(Object o:b){String id=(String)o;observeId("tabs",id);
                if(!enabled("tabs_enabled")||!blocked.contains(id)||id.equals(currentTab)||Set.of("home","recommend","main","mine","__all__").contains(id))next.add(o);}
            if(next.isEmpty()||next.size()==b.size())return null;
            Object[] args=c.getArgs().toArray();args[1]=next;event("tabs:removed","count="+(b.size()-next.size()));return args;
        },null);
        register("tabs:current",new Spec(MAIN,"getCurrentTabId",String.class),null,(c,r)->{if(r instanceof String s)currentTab=s;return r;});
        register("channels",new Spec("com.ss.android.article.base.feature.main.service.CategoryManagerService","filterInValidCategory",void.class,"java.util.LinkedHashMap"),null,(c,r)->{
            if(!(c.getArg(0) instanceof LinkedHashMap<?,?> map)||map.isEmpty())return r;
            Set<String> keys=Rules.lines(value("channels"));Set<Object> remove=new HashSet<>();
            for(Object k:map.keySet())if(k instanceof String s){observeId("channel",s);if(keys.contains(s)&&!Set.of("__all__","recommend","home","main").contains(s))remove.add(k);}
            if(enabled("channels_enabled")&&!remove.isEmpty()&&remove.size()<map.size()){map.keySet().removeAll(remove);event("channel:removed","count="+remove.size());}
            if(enabled("channel_sort"))sortChannels(map);
            return r;
        });
        register("tabs:observe",new Spec(MAIN,"getMainTabList",List.class),null,(c,r)->{
            if(r instanceof List<?> list)for(Object o:list){String s=tag(o);if(!s.isEmpty())observeId("tabs",s);}
            return r;
        });
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private void sortChannels(LinkedHashMap<?,?> raw){
        List<String> order=new ArrayList<>(Rules.lines(value("channel_order")));if(order.isEmpty())return;
        LinkedHashMap map=raw;LinkedHashMap next=new LinkedHashMap();
        for(String id:order)if(map.containsKey(id))next.put(id,map.get(id));
        next.putAll(map);
        if(!new ArrayList<>(map.keySet()).equals(new ArrayList<>(next.keySet()))){map.clear();map.putAll(next);event("channel:sorted","native ordered map");}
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
            if(!enabled("video_related_ads")||!Boolean.TRUE.equals(r))return r;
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
            if((!enabled("read_select")&&!enabled("read_comment_select"))||!Boolean.TRUE.equals(c.getArg(0))||!(c.getThisObject() instanceof Activity a))return r;
            ArrayDeque<View> queue=new ArrayDeque<>();queue.add(a.getWindow().getDecorView());int visited=0;
            while(!queue.isEmpty()&&visited++<500){
                View v=queue.removeFirst();
                if(v instanceof TextView t&&v.getId()!=View.NO_ID){
                    String name="";try{name=a.getResources().getResourceEntryName(v.getId());}catch(Exception ignored){}
                    if(((enabled("read_select")&&Set.of("article_content","article_body","article_text","content_text").contains(name))||(enabled("read_comment_select")&&Set.of("comment_content","comment_text","comment_text_content").contains(name)))&&!t.isTextSelectable()){selectable.putIfAbsent(t,false);t.setTextIsSelectable(true);event("reading:selectable","native text");}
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
                return enabled("search_web_select")&&c.getThisObject() instanceof android.webkit.WebView w&&WebEnhancements.searchPage(w.getUrl())?false:r;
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
            register("comment:bind:"+spec.name(),spec,null,(c,r)->{if(c.getArg(0) instanceof TextView t)commentSelection.bind(t);return r;});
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
        installMediaCallbacks();
        register("window:show-main",new Spec("com.ss.android.video.impl.windowplayer.WindowPlayDependImpl","showWindowPlayerWhenMainActivityBack",void.class,"android.content.Context","android.os.Handler"),null,(c,r)->{
            if(flag("diagnostics"))event("window:show-main","official path returned");return r;
        });
        register("window:permission",new Spec("com.ss.android.video.business.depend.VideoWindowPlayerDependImpl","checkWindowPlayPermission",boolean.class,"android.content.Context"),null,(c,r)->{
            if(flag("diagnostics"))event("window:permission",String.valueOf(r));return r;
        });
    }
    private void installMediaCallbacks(){
        // This optional diagnostic scan is not needed to enable the official system connection.
        if(!flag("diagnostics")&&!flag("system_media"))return;
        for(String name:List.of("onSkipToNext","onSkipToPrevious","onPlay","onPause","onSeekTo")){
            String id="media:callback:"+name;
            try{
                engine.install(id,(failed,repairing)->{
                    Class<?> owner=SemanticResolver.mediaOwner(appInfo,loader,diskCache,repairing);
                    Method m=owner.getDeclaredMethod(name,name.equals("onSeekTo")?new Class<?>[]{long.class}:new Class<?>[0]);
                    if(m.getReturnType()!=void.class||Modifier.isAbstract(m.getModifiers())||Modifier.isStatic(m.getModifiers()))throw new NoSuchMethodException(id);
                    var lease=dispatch.subscribe(m,0,new Route(id,null,(c,r)->{
                        if(flag("diagnostics"))event(id,"official callback returned");return r;
                    },new FailureFuse(3),failed));
                    event(id+":registered",owner.getName());return lease::unhook;
                },flag("auto_repair"));
            }catch(Exception|LinkageError e){Log.w(TAG,"Native media callback unavailable "+name,e);}
        }
    }
    private void nativeGate(String id,String owner,String method,String key,boolean forced){
        register(id,new Spec(owner,method,boolean.class),null,(c,r)->{
            if(enabled(key)&&!Objects.equals(r,forced)){event(id+":override","official configuration");return forced;}return r;
        });
    }
    private final Map<Object,String> appliedSpeed=Collections.synchronizedMap(new WeakHashMap<>());
    private void installPlayerTools(){
        String controller="com.ss.android.videoshop.controller.VideoController";
        String manager="com.bytedance.video.shortvideo.ShortVideoSettingsManager";
        register("video:auto-next",new Spec(manager,"isAutoPlayNext",boolean.class),null,(c,r)->enabled("video_no_auto_next")?false:r);
        register("video:prepare-speed",new Spec(controller,"onPrepared",void.class,"com.ss.ttvideoengine.TTVideoEngine"),null,(c,r)->{
            if(!enabled("default_speed_enabled")||adapter==null)return r;
            Object target=c.getThisObject();if(target==null||adapter.bool(target,"isReleased"))return r;
            Object entity=adapter.read(target,"getPlayEntity");
            Object currentEngine=adapter.read(target,"getVideoEngine");
            if(entity==null||currentEngine==null||currentEngine!=c.getArg(0))return r;
            Object adId=adapter.read(entity,"getAdId");if(!(adId instanceof Number)||((Number)adId).longValue()!=0||adapter.bool(entity,"isMusic"))return r;
            String vid=adapter.str(entity,"getVideoId");if(vid.isEmpty()||vid.equals(appliedSpeed.get(target)))return r;
            float speed;try{speed=Float.parseFloat(value("default_speed"));}catch(NumberFormatException e){return r;}
            if(!Float.isFinite(speed)||speed<0.5f||speed>3f)return r;
            Object old=adapter.read(target,"getPlaybackParams");
            // Keep a pre-existing manual choice, and preserve original pitch/fallback values.
            if(old!=null){Object s=adapter.read(old,"getSpeed");if(!(s instanceof Number n)||Math.abs(n.floatValue()-1f)>0.001f)return r;}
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
            appliedSpeed.put(target,vid);event("video:speed-applied","speed="+speed);return r;
        });
        register("video:release",new Spec(controller,"release",void.class),null,(c,r)->{appliedSpeed.remove(c.getThisObject());return r;});
    }
    private void installPlayback(){
        // Only the user's local preference; retain official server availability, scene and audio-focus guards.
        register("background:user-setting",new Spec("com.bytedance.video.shortvideo.setting.ShortVideoLocalSettings$$Impl","isBackgroundPlayByUser",boolean.class),null,(c,r)->{
            if(enabled("background_play")&&!Boolean.TRUE.equals(r)){event("background:local-enabled","native user preference");return true;}return r;
        });
        register("background:effective",new Spec("com.bytedance.video.shortvideo.ShortVideoSettingsManager","isBackgroundPlayEnabled",boolean.class),null,(c,r)->{
            // 17.6.9 body is serverEnabled && localPreference. Named getter fallback if the local implementation changes.
            Object target=c.getThisObject();
            if(enabled("background_play")&&!Boolean.TRUE.equals(r)&&target!=null){
                Method server=target.getClass().getMethod("isBackgroundPlayByServerEnable");
                if(server.getReturnType()==boolean.class&&Boolean.TRUE.equals(server.invoke(target))){
                    event("background:local-fallback","server available");return true;
                }
            }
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
