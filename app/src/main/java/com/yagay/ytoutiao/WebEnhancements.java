package com.yagay.ytoutiao;

import android.net.Uri;
import android.os.Looper;
import android.os.SystemClock;
import android.webkit.WebView;
import org.json.JSONObject;
import java.util.*;
import java.util.function.*;

/** Only official search WebViews and the article render callbacks may call this adapter. */
final class WebEnhancements {
    private final Predicate<String> enabled;
    private final Function<String,String> value;
    private final BiConsumer<String,String> event;
    private final LongConsumer scanAds;
    private static final String MARKERS="[data-is-ad=\"1\"],[data-is-ad=\"true\"]";
    private final WeakHashMap<WebView,State> states=new WeakHashMap<>();
    private static final String SEARCH_STYLE="ytoutiao-search-css-v1",ARTICLE_STYLE="ytoutiao-article-css-v1";
    private static final class State {
        final boolean search; long last; int generation; String url;
        State(boolean search){this.search=search;}
    }
    WebEnhancements(Predicate<String> enabled,Function<String,String> value,BiConsumer<String,String> event,LongConsumer scanAds){
        this.enabled=enabled;this.value=value;this.event=event;this.scanAds=scanAds;
    }
    static boolean searchPage(String url){
        if(url==null)return false;
        try{
            Uri u=Uri.parse(url);String host=u.getHost(),path=u.getPath();
            return "https".equalsIgnoreCase(u.getScheme())&&Set.of("so.toutiao.com","tsearch.toutiaoapi.com").contains(host)&&path!=null&&(path.equals("/search")||path.startsWith("/search/"));
        }catch(RuntimeException e){return false;}
    }
    static boolean articlePage(String url){
        if(url==null)return false;
        if(url.equals("about:blank")||url.startsWith("file:///android_asset/article/"))return true;
        try{
            Uri u=Uri.parse(url);String host=u.getHost();
            return "https".equalsIgnoreCase(u.getScheme())&&host!=null&&
                (host.equals("toutiao.com")||host.endsWith(".toutiao.com")||host.equals("toutiaoapi.com")||host.endsWith(".toutiaoapi.com")||host.equals("m.toutiaoimg.cn"));
        }catch(RuntimeException e){return false;}
    }
    /** User rules are simple single selectors only: no braces, commas, URLs, or arbitrary script. */
    static List<String> rules(String text){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        if(text==null)return List.of();
        for(String raw:text.split("\\R")){
            String s=raw.trim();
            if(s.length()>120)continue;
            if(s.matches("[.#][A-Za-z_][A-Za-z0-9_-]*")||s.matches("\\[data-[a-zA-Z0-9_-]+(?:=\\\"[a-zA-Z0-9_.:-]+\\\")?\\]"))out.add(s);
            if(out.size()>=30)break;
        }
        return List.copyOf(out);
    }
    private boolean active(boolean search){return search?(enabled.test("search_web_ads")||enabled.test("search_web_select")):enabled.test("read_select");}
    private boolean main(){return Looper.myLooper()==Looper.getMainLooper();}
    private State state(WebView view,boolean search){State s=states.get(view);if(s==null||s.search!=search){s=new State(search);states.put(view,s);}return s;}
    void navigate(WebView view,boolean search){
        if(!main()){view.post(()->navigate(view,search));return;}
        if(search&&!searchPage(view.getUrl())&&!states.containsKey(view))return;
        if(!search&&!active(false)&&!states.containsKey(view))return;
        State s=state(view,search);int token=++s.generation;s.last=0;s.url=view.getUrl();
        // Bounded retries after navigation; draw callbacks handle the case of slow network.
        for(long delay:new long[]{200,800,1800}){
            view.postDelayed(()->{State live=states.get(view);if(live==s&&live.generation==token)apply(view,live);},delay);
        }
    }
    void draw(WebView view,boolean search){
        if(!main()||(!search&&!active(false)&&!states.containsKey(view)))return;
        if(search&&!searchPage(view.getUrl()))return;
        State s=state(view,search);long now=SystemClock.uptimeMillis();
        String current=view.getUrl();
        if(!Objects.equals(s.url,current)){s.url=current;s.generation++;s.last=0;}
        if(now-s.last<(active(search)?2500:10000))return;
        s.last=now;int token=s.generation;view.post(()->{if(states.get(view)==s&&s.generation==token)apply(view,s);});
    }
    void detach(WebView view){
        // Cancel scheduled tasks; keep weak state for reattachment so disabling can remove the style.
        if(main()){State s=states.get(view);if(s!=null)s.generation++;}
        else view.post(()->detach(view));
    }
    void refreshOwned(){if(!main())return;for(WebView w:new ArrayList<>(states.keySet()))if(w!=null){State s=states.get(w);if(s!=null)apply(w,s);}}
    private void apply(WebView w,State s){
        if(!main()||!w.isAttachedToWindow()||w.getProgress()<65)return;
        try{
            String url=w.getUrl();
            if(s.search&&!searchPage(url)||!s.search&&!articlePage(url))return;
            String id=s.search?SEARCH_STYLE:ARTICLE_STYLE;
            String css="",countSelector="";
            if(s.search&&enabled.test("search_web_ads")){
                // Explicit ad attributes are experimental. Live remote DOM is not embedded in the APK.
                ArrayList<String> selectors=new ArrayList<>(List.of("[data-is-ad=\"1\"]","[data-is-ad=\"true\"]"));
                selectors.addAll(rules(value.apply("search_selectors")));
                countSelector=String.join(",",selectors);
                css=countSelector+"{display:none!important;}";
            }
            if(s.search&&enabled.test("search_web_select"))css+="body:not([contenteditable]){user-select:text;-webkit-user-select:text;}";
            if(!s.search&&enabled.test("read_select"))css="article.mc-article,article#mc-article,article.mc-article p,article#mc-article p{user-select:text!important;-webkit-user-select:text!important;}";
            String qId=JSONObject.quote(id),qCss=JSONObject.quote(css),qSelector=JSONObject.quote(countSelector);
            String guard=s.search?"if(location.protocol!=='https:'||!['so.toutiao.com','tsearch.toutiaoapi.com'].includes(location.hostname)||!/^\\/search(?:\\/|$)/.test(location.pathname))return -1;":
                "if(!document.querySelector('article.mc-article,article#mc-article'))return -1;";
            String js="(function(){try{"+guard+"const id="+qId+",css="+qCss+",selector="+qSelector+";let node=document.getElementById(id);if(!css){if(node)node.remove();return 0;}if(!node){node=document.createElement('style');node.id=id;(document.head||document.documentElement).appendChild(node);}if(node.textContent!==css)node.textContent=css;return selector?document.querySelectorAll(selector).length:0;}catch(e){return -2;}})()";
            int generation=s.generation;String capturedUrl=url;
            // Only count explicit positive ad attributes, never extract page text or arbitrary DOM identifiers.
            if(s.search){
                String scan="(function(){try{"+guard+"return Math.min(10000,document.querySelectorAll("+JSONObject.quote(MARKERS)+").length);}catch(e){return -2;}})()";
                w.evaluateJavascript(scan,result->{
                    if(states.get(w)==s&&s.generation==generation&&Objects.equals(capturedUrl,w.getUrl())&&result!=null&&result.matches("[0-9]{1,5}")){
                        long n=Long.parseLong(result);if(n>0)scanAds.accept(n);
                    }
                });
            }
            w.evaluateJavascript(js,result->{
                if(states.get(w)!=s||s.generation!=generation||!Objects.equals(capturedUrl,w.getUrl())||!active(s.search))return;
                if(result!=null&&result.matches("[0-9]{1,7}")){
                    if(s.search&&enabled.test("search_web_ads")&&!"0".equals(result))event.accept("search-web:matched","nodes="+result);
                    else if(!s.search)event.accept("article-web:style","article root matched");
                }
            });
        }catch(RuntimeException|LinkageError e){event.accept("web:apply-error",e.getClass().getSimpleName());}
    }
}
