package com.yagay.ytoutiao;

import android.content.pm.ApplicationInfo;
import org.luckypray.dexkit.query.matchers.MethodMatcher;
import com.yagay.hook.VerifiedResolution;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/** Shared contract resolution for every ordinary host hook. Never choose an arbitrary Boolean getter. */
final class DynamicHookResolver {
    record Contract(String owner,String name,Class<?> result,String[] params){
        String key(){return owner+"#"+name+":"+result.getName()+Arrays.toString(params);}
        // Wildcard slots represent the verified obfuscated reference roles in the current APK,
        // never a saved X.* class name. All other parameters and return type remain exact.
        static final String HOST_REF="@host-ref";
        boolean hasReferenceSlot(){return Arrays.asList(params).contains(HOST_REF);}
        boolean exactShape(Method m){
            if(!base(m))return false;
            Class<?>[] types=m.getParameterTypes();
            for(int i=0;i<types.length;i++){
                if(HOST_REF.equals(params[i])){
                    if(types[i].isPrimitive()||types[i].isArray()||!types[i].getName().startsWith("X."))return false;
                }else if(!params[i].equals(types[i].getName()))return false;
            }
            return true;
        }
        boolean base(Method m){
            return m!=null&&m.getDeclaringClass().getName().equals(owner)&&m.getReturnType()==result&&!Modifier.isAbstract(m.getModifiers())&&!Modifier.isStatic(m.getModifiers())&&!m.isBridge()&&!m.isSynthetic()&&m.getParameterCount()==params.length;
        }
        boolean namedShape(Method m){return exactShape(m)&&name.equals(m.getName());}
    }
    record Policy(boolean uniqueShape,List<String> markers){}
    record CallAnchor(String descriptor,DexRoleFields.Role field){}
    private static final String MANAGER="com.bytedance.video.shortvideo.ShortVideoSettingsManager";
    private static final String CONFIG="Lcom/bytedance/video/shortvideo/config/";
    private static final String SETTINGS="Lcom/bytedance/video/shortvideo/setting/ShortVideoSettings;";
    private static CallAnchor config(String getter,String type,String literal,boolean write){
        String cls=CONFIG+type+";";return new CallAnchor(SETTINGS+"->"+getter+"()"+cls,new DexRoleFields.Role(cls,literal,write));
    }
    private static final Map<String,CallAnchor> GATES=Map.ofEntries(
        Map.entry("isFeedAdEnablePlayInCell",config("getVideoImmersePlayConfig","VideoImmersePlayConfig",", mVideoAdPlayInCellEnable=",false)),
        Map.entry("isVideoSpeedPlayEnable",config("getVideoGestureCommonConfig","VideoGestureCommonConfig","VideoGestureCommonConfig(speedPlayEnable=",false)),
        Map.entry("isImmerseVideoSpeedPlayEnable",config("getVideoGestureCommonConfig","VideoGestureCommonConfig",", immerseEnableSpeedPlay=",false)),
        Map.entry("isProgressGesture4HalfScreenDisable",config("getVideoTechFeatureConfig","VideoTechFeatureConfig",", mProgressGesture4HalfScreenDisable=",false)),
        Map.entry("isPauseVideoWhenBackgroundEnable",config("getVideoTechFeatureConfig","VideoTechFeatureConfig",", mPauseVideoWhenBackgroundEnable=",false)),
        Map.entry("getAllPageWindowPlayerEnable",config("getWindowPlayerConfig","WindowPlayerConfig","xg_all_float_switch",true)),
        Map.entry("isAutoPlayNext",new CallAnchor("Lcom/bytedance/video/shortvideo/setting/ShortVideoLocalSettings;->getAutoPlayNext()I",null)),
        Map.entry("isBackgroundPlayEnabled",new CallAnchor("Lcom/bytedance/video/shortvideo/setting/ShortVideoLocalSettings;->isBackgroundPlayByUser()Z",null)));
    static CallAnchor callAnchor(Contract c){
        if(c.owner().equals(MANAGER)&&c.result()==boolean.class&&c.params().length==0)return GATES.get(c.name());
        if(c.owner().equals("com.bytedance.meta.setting.MetaLayerSettingsManager")&&c.name().equals("getMakeMediaSessionConnectToSystem"))return new CallAnchor("Lcom/ss/android/metaplayer/settings/MetaNormalLayerSettings;->getMakeMediaSessionConnectToSystem()Z",null);
        if(c.owner().equals("com.toutiao.kmp.article.detail.container.page.wap.WAPNestedScrollContainer")&&c.name().equals("loadUrl"))return new CallAnchor("Landroid/webkit/WebView;->loadUrl(Ljava/lang/String;)V",null);
        if(c.owner().equals(MineCarouselCleanup.OWNER)&&c.name().equals("setData"))return new CallAnchor("Lcom/bytedance/minepage/v2/marketingcarousel/MarketingCarouselAdapter;->submit(Ljava/util/List;Lcom/bytedance/minepage/model/mine/MineBean;)V",null);
        if(c.owner().equals(MINE+"MineCoinAndFunctionBlockView")&&c.name().equals("setFunctionData"))return new CallAnchor("Lcom/bytedance/minepage/page/profile/view/MineCoinAndFunctionBlockView;->bindFunctionItems()V",null);
        return null;
    }
    private static final String FEED_A="com.bytedance.article.feed.data.TTFeedViewModel";
    private static final String FEED_B="com.bytedance.news.feedbiz.data.CommonFeedViewModel";
    private static final String COMMENTS="com.bytedance.components.comment.service.richtextview.CommentTextViewManager";
    private static final String MINE="com.bytedance.minepage.page.profile.view.";
    static Policy policy(Contract c){
        String o=c.owner(),n=c.name();
        if((o.equals(FEED_A)||o.equals(FEED_B))&&n.equals("onArticleListReceived"))return new Policy(false,List.of("newData","entity"));
        if(o.endsWith(".TabProviderContainer")&&n.equals("updateTabs"))return new Policy(false,List.of("updateTabs oldIdList = ",", newIdList = "));
        if(o.endsWith(".TTMASplashTopViewComponent")&&n.equals("tryShowSplashTopView"))return new Policy(false,List.of("tryShowSplashTopView start","tryShowSplashTopView real show"));
        if(o.equals("com.bytedance.video.shortvideo.setting.ShortVideoLocalSettings$$Impl")&&n.equals("isBackgroundPlayByUser"))return new Policy(false,List.of("background_play_select"));
        if(o.equals("com.ss.android.videoshop.controller.VideoController")&&n.equals("onPrepared"))return new Policy(false,List.of("onPrepared hashCode:","VideoController"));
        if(o.equals("com.ss.android.videoshop.controller.VideoController")&&n.equals("release"))return new Policy(false,List.of("releaseEngineEnabled:","Release Vid:"));
        if(o.equals("com.bytedance.ugc.comment.impl.CmtTextViewSelectServiceImpl")&&n.equals("initTextViewSelectAbility"))return new Policy(false,List.of("config","textView","context"));
        if(o.equals(COMMENTS)&&Set.of("setCommentItem","setReplyItem","setReplyToReplyItem","setUpdateItem").contains(n))return new Policy(true,List.of());
        if(o.equals(MINE+"MineFunctionBlockView")&&n.equals("setData"))return new Policy(true,List.of());
        if(o.equals(MINE+"MineCoinAndFunctionBlockView")&&n.equals("setFunctionData"))return new Policy(false,List.of());
        if(o.equals("com.bytedance.minepage.v2.fragment.MineTabFragment")&&n.equals("setFunctionData"))return new Policy(false,List.of("mineBean","fusion_my_tabs"));
        if(o.equals(MINE+"MineHotBoardBlockView")&&n.equals("setData"))return new Policy(false,List.of("bean","热点推荐"));
        if(o.equals("com.ss.android.videoshop.controller.VideoController")&&n.equals("setPlaybackParams")&&c.result()==void.class&&Arrays.equals(c.params(),new String[]{"com.ss.ttm.player.PlaybackParams"}))return new Policy(true,List.of());
        return new Policy(false,List.of());
    }
    private final ClassLoader loader;
    private final ApplicationInfo info;
    private final ResolutionCache disk;
    private final BiConsumer<String,String> event;
    private final Map<String,Method> memory=new ConcurrentHashMap<>();
    private Map<DexRoleFields.Role,String> discoveredFields;
    private List<String> paths(){List<String> out=new ArrayList<>();out.add(info.sourceDir);if(info.splitSourceDirs!=null)Collections.addAll(out,info.splitSourceDirs);return out;}
    private synchronized String fieldRole(DexRoleFields.Role role,boolean force)throws Exception{
        if(force)discoveredFields=null;
        if(discoveredFields==null){Set<DexRoleFields.Role> roles=new HashSet<>();for(CallAnchor a:GATES.values())if(a.field()!=null)roles.add(a.field());discoveredFields=DexRoleFields.scan(paths(),roles);}
        String field=discoveredFields.get(role);if(field==null)throw new NoSuchFieldException(role.literal());return field;
    }
    DynamicHookResolver(ClassLoader loader,ApplicationInfo info,ResolutionCache disk,BiConsumer<String,String> event){
        this.loader=loader;this.info=info;this.disk=disk;this.event=event;
    }
    boolean semanticAvailable(Contract c){return !policy(c).markers().isEmpty()||callAnchor(c)!=null;}
    private boolean cachedValid(Contract c,Method m){
        if(c.namedShape(m))return true;
        Policy p=policy(c);
        return !Modifier.isStatic(m.getModifiers())&&(p.uniqueShape()&&c.exactShape(m)||(!p.markers().isEmpty()||callAnchor(c)!=null)&&c.exactShape(m));
    }
    private static Method only(List<Method> methods)throws NoSuchMethodException{
        if(methods.size()!=1)throw new NoSuchMethodException("candidates="+methods.size());
        return methods.get(0);
    }
    static Method reflect(Contract c,Class<?> owner)throws NoSuchMethodException{
        List<Method> exact=new ArrayList<>(),named=new ArrayList<>(),shape=new ArrayList<>();
        for(Method m:owner.getDeclaredMethods()){
            if(c.exactShape(m)&&c.name().equals(m.getName()))exact.add(m);
            else if(c.namedShape(m))named.add(m);
            if(c.exactShape(m)&&!Modifier.isStatic(m.getModifiers()))shape.add(m);
        }
        // Prefer a real exact match; a renamed overload cannot invalidate it.
        if(!exact.isEmpty())return only(exact);
        if(!named.isEmpty())return only(named);
        if(policy(c).uniqueShape())return only(shape);
        throw new NoSuchMethodException(c.key());
    }
    private Method restore(Contract c){
        Method m=memory.get(c.key());if(m!=null)return m;
        String raw=disk.get("dynamic:v3:"+c.key());if(raw==null)return null;
        try{
            Class<?> type=Class.forName(c.owner(),false,loader);
            for(Method candidate:type.getDeclaredMethods())if(signature(candidate).equals(raw)&&cachedValid(c,candidate))return candidate;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        return null;
    }
    private static String signature(Method m){return m.getName()+":"+m.getReturnType().getName()+Arrays.toString(Arrays.stream(m.getParameterTypes()).map(Class::getName).toArray(String[]::new));}
    private Method semantic(Contract c,boolean force)throws ReflectiveOperationException{
        Policy policy=policy(c);CallAnchor anchor=callAnchor(c);if(policy.markers().isEmpty()&&anchor==null)throw new NoSuchMethodException(c.key());
        List<Method> matches;
        try{
            // Resolve wildcard parameter types from THIS loaded APK before constructing DEX queries.
            // An ambiguous or overlarge candidate set is not a contract.
            Set<List<String>> signatures=new LinkedHashSet<>();
            if(c.hasReferenceSlot()){
                Class<?> owner=Class.forName(c.owner(),false,loader);
                for(Method candidate:owner.getDeclaredMethods())if(c.exactShape(candidate)){
                    signatures.add(Arrays.stream(candidate.getParameterTypes()).map(Class::getName).collect(java.util.stream.Collectors.toList()));
                    if(signatures.size()>24)throw new NoSuchMethodException("too many reference shapes");
                }
            }else signatures.add(Arrays.asList(c.params()));
            Set<Method> unique=new LinkedHashSet<>();
            for(List<String> sig:signatures){
                MethodMatcher matcher=MethodMatcher.create().declaredClass(c.owner()).returnType(c.result().getName()).paramTypes(sig.toArray(String[]::new));
                if(!policy.markers().isEmpty())matcher.usingStrings(policy.markers().toArray(String[]::new));
                if(anchor!=null){matcher.addInvoke(anchor.descriptor());if(anchor.field()!=null)matcher.addUsingField(fieldRole(anchor.field(),force));}
                unique.addAll(DexQueries.find(info,loader,matcher,c::exactShape));
            }
            matches=new ArrayList<>(unique);
        }catch(Exception|LinkageError e){throw new NoSuchMethodException("semantic discovery failed: "+e.getClass().getSimpleName());}
        return only(matches);
    }
    Method resolve(Contract c,boolean force,boolean allowDex)throws ReflectiveOperationException{
        String key="dynamic:v2:"+c.key();
        var resolved=VerifiedResolution.resolve(force,()->restore(c),()->{memory.remove(c.key());disk.remove(key);},
            m->{memory.put(c.key(),m);disk.put(key,signature(m));},
            ()->{
                try{
                    Method m=reflect(c,Class.forName(c.owner(),false,loader));
                    event.accept("resolver:match",m.getName().equals(c.name())?"named":"unique shape");return m;
                }catch(ReflectiveOperationException e){
                    if(!allowDex||!semanticAvailable(c))throw e;
                    Method m=semantic(c,force);event.accept("resolver:match","verified DEX markers");return m;
                }
            },m->cachedValid(c,m));
        event.accept("resolver:source",resolved.source().name());return resolved.value();
    }
}
