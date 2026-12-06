package com.yagay.ytoutiao;
import android.app.Application;
import android.content.SharedPreferences;
import android.util.Log;
import android.view.View;
import io.github.libxposed.api.XposedModule;
import io.github.libxposed.api.XposedModuleInterface;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class ToutiaoHook extends XposedModule {
    private static final String TAG="YToutiao";
    private SharedPreferences prefs;
    private ContentAdapter adapter;
    private ClassLoader loader;
    private final Set<Method> installed=new HashSet<>();
    private boolean started;
    private boolean flag(String key){return prefs!=null && prefs.getBoolean(key,false);}
    private String value(String key){return prefs==null?"":prefs.getString(key,"");}
    private Rules.Config config(){return new Rules.Config(flag("enabled"),flag("feed_ads"),flag("live"),flag("video"),flag("wenda"),flag("keywords_enabled")?value("keywords"):"",flag("authors_enabled")?value("authors"):"",flag("allow_empty"));}
    @Override public synchronized void onPackageReady(XposedModuleInterface.PackageReadyParam p){
        if(!"com.ss.android.article.news".equals(p.getPackageName()) || !p.isFirstPackage() || started) return;
        if(!"com.ss.android.article.news".equals(Application.getProcessName())) return;
        started=true;loader=p.getClassLoader();
        try {prefs=getRemotePreferences(Rules.GROUP);} catch(Throwable e){Log.w(TAG,"Remote preferences unavailable",e);return;}
        try {adapter=new ContentAdapter(loader);
            installFeed("com.bytedance.article.feed.data.TTFeedViewModel");
            installFeed("com.bytedance.news.feedbiz.data.CommonFeedViewModel");
        } catch(Throwable e){Log.w(TAG,"Feed setup failed",e);}
        installTabs();
        installDetail();
        Log.i(TAG,"Ready; registered="+installed.size()+"; process="+Application.getProcessName());
    }
    private Method unique(String owner,String name,Class<?> ret,String... types) throws Exception {
        Class<?> c=Class.forName(owner,false,loader);
        List<Method> found=new ArrayList<>();
        for(Method m:c.getDeclaredMethods()){
            if(!m.getName().equals(name)||m.getReturnType()!=ret||Modifier.isAbstract(m.getModifiers())||m.isBridge()||m.getParameterCount()!=types.length)continue;
            boolean ok=true;Class<?>[] ps=m.getParameterTypes();
            for(int i=0;i<ps.length;i++)if(!ps[i].getName().equals(types[i]))ok=false;
            if(ok)found.add(m);
        }
        if(found.size()!=1)throw new NoSuchMethodException(owner+"#"+name+" matches="+found.size());
        return found.get(0);
    }
    interface Transform {Object[] apply(XposedInterface.Chain c) throws Throwable;}
    private void before(Method m,String id,Transform t){
        if(installed.contains(m))return;
        AtomicInteger failures=new AtomicInteger();
        AtomicInteger hits=new AtomicInteger();
        hook(m).intercept(c->{
            Object[] args=null;
            if(failures.get()<3)try{args=t.apply(c);failures.set(0);if(args!=null && flag("diagnostics") && hits.incrementAndGet()<=20)Log.i(TAG,id+" modified");}
            catch(Throwable e){if(failures.incrementAndGet()<=3)Log.w(TAG,id+" transform failed",e);}
            // The original method runs exactly once, outside the module exception guard.
            return args==null?c.proceed():c.proceed(args);
        });
        installed.add(m);Log.i(TAG,"Installed "+id+" "+m.toGenericString());
    }
    private void installFeed(String owner){
        try {
            Method m=unique(owner,"onArticleListReceived",void.class,"java.util.List","boolean","com.bytedance.android.xfeed.query.ResponseEntity");
            before(m,"feed:"+owner,c->{
                Rules.Config cfg=config();if(!cfg.enabled()||!(c.getArg(0) instanceof List<?> list))return null;
                List<?> filtered=Rules.filtered(list,o->cfg.matches(adapter.adapt(o)),cfg.allowEmpty());
                if(filtered==list)return null;
                Object[] args=c.getArgs().toArray();args[0]=filtered;return args;
            });
        }catch(Throwable e){Log.w(TAG,"Unmatched feed "+owner,e);}
    }
    private void installTabs(){
        try {
            Method m=unique("com.ss.android.article.base.feature.main.presenter.interactors.tabs.container.TabProviderContainer","updateTabs",void.class,"java.util.List","java.util.List","com.ss.android.article.base.feature.personalize.model.event.PersonalizeTabLoadedEvent");
            before(m,"tabs",c->{
                if(!flag("enabled")||!flag("tabs_enabled")||!(c.getArg(0) instanceof List<?> a)||!(c.getArg(1) instanceof List<?> b))return null;
                Set<String> hidden=new HashSet<>();for(String s:value("tabs").split("\\R"))if(!s.trim().isEmpty())hidden.add(s.trim());
                if(hidden.isEmpty()||a.isEmpty()||b.isEmpty())return null;
                // Only paired lists of equal size and identical discoverable tag ordering.
                if(a.size()!=b.size()||adapter==null)return null;
                ArrayList<Object> aa=new ArrayList<>(),bb=new ArrayList<>();
                for(int i=0;i<a.size();i++){
                    String x=adapter.str(a.get(i),"getTabTag"),y=adapter.str(b.get(i),"getTabTag");
                    if(x.isEmpty()||!x.equals(y))return null;
                    if(!hidden.contains(x)){aa.add(a.get(i));bb.add(b.get(i));}
                }
                if(aa.isEmpty()||aa.size()==a.size())return null;
                Object[] args=c.getArgs().toArray();args[0]=aa;args[1]=bb;return args;
            });
        }catch(Throwable e){Log.w(TAG,"Unmatched tabs",e);}
    }
    private void installDetail(){
        String owner="com.ss.android.detail.feature.detail2.ad.view.DetailAdLayout";
        String[] signatures={"com.bytedance.news.ad.api.domain.detail.IDetailAd","int"};
        try {
            Method m=unique(owner,"bindDetailAd",void.class,signatures);
            AtomicInteger errors=new AtomicInteger();
            hook(m).intercept(c->{
                Object result=c.proceed(); // preserve the host binding and cleanup
                if(errors.get()<3)try{
                    if(c.getThisObject() instanceof View v && flag("enabled") && flag("article_ads")){
                        v.setVisibility(View.GONE);
                    }
                    errors.set(0);
                }catch(Throwable e){if(errors.incrementAndGet()<=3)Log.w(TAG,"Detail visibility error",e);}
                return result;
            });
            installed.add(m);Log.i(TAG,"Installed detail candidate; restart host to restore");
        }catch(Throwable e){Log.w(TAG,"Unmatched detail",e);}
    }
}
