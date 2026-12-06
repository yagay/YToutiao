package com.yagay.ytoutiao;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

final class ContentAdapter {
    private final Class<?> cell, item, article, assemble;
    private final Class<?> kmpCell;
    private final Field kmpCellItem;
    private final Map<Class<?>, Map<String,Optional<Method>>> methods=new ConcurrentHashMap<>();
    ContentAdapter(ClassLoader l) throws ClassNotFoundException {
        cell=optional(l,"com.bytedance.android.ttdocker.cellref.CellRef");
        item=optional(l,"com.toutiao.kmp.content.ItemCell");
        assemble=optional(l,"com.toutiao.kmp.content.AssembleCell");
        article=optional(l,"com.bytedance.android.ttdocker.article.Article");
        if(cell==null&&item==null&&article==null)throw new ClassNotFoundException("no supported content model");
        Class<?> wrapped=null;Field field=null;
        try{
            wrapped=Class.forName("com.toutiao.kmp.model.CellRef",false,l);
            for(Field f:wrapped.getDeclaredFields())if(item!=null&&!Modifier.isStatic(f.getModifiers())&&f.getType()==item){
                if(field!=null){field=null;break;}field=f;
            }
            if(field!=null)field.setAccessible(true);
        }catch(Exception|LinkageError ignored){field=null;}
        kmpCell=wrapped;kmpCellItem=field;
    }
    private static Class<?> optional(ClassLoader l,String name){try{return Class.forName(name,false,l);}catch(ClassNotFoundException|LinkageError e){return null;}}
    private static boolean is(Class<?> type,Object o){return type!=null&&type.isInstance(o);}
    private static final Map<String,String> EXACT_CARD_TYPES=Map.ofEntries(
        Map.entry("com.bytedance.news.ad.shortvideo.ShortVideoAdCell","video_ads"),
        Map.entry("com.bytedance.smallvideo.feed.cell.SmallVideoCell","short_video"),
        Map.entry("com.ss.android.ugc.detail.detail.videocard.hotplaylet.RecentHotPlayletCellRef","drama"),
        Map.entry("com.bytedance.article.model.NovelHistoryCell","novel"),
        Map.entry("com.ss.android.article.base.feature.feed.provider.RedPacketCellProvider$RedPacketCell","red_packet"),
        Map.entry("com.bytedance.article.common.model.feed.RecommendFollowDividerCell","follow_cards"),
        Map.entry("com.bytedance.smallvideo.feed.cell.UGCVideoRecommendUserCell","follow_cards"),
        Map.entry("com.bytedance.live_ecommerce.docker.combination.cell.LiveCombinationCell","commerce_cards"),
        Map.entry("com.bytedance.live_ecommerce.docker.questionnaire.ECQuestionnaireCell","commerce_cards"),
        Map.entry("com.ss.android.article.base.feature.feed.provider.SportLiveCellProvider$SportLiveCell","live")
    );
    Object read(Object o,String name) {
        if(o==null) return null;
        Optional<Method> m=methods.computeIfAbsent(o.getClass(),k->new ConcurrentHashMap<>()).computeIfAbsent(name,k->{
            try { Method method=o.getClass().getMethod(k);method.setAccessible(true);return Optional.of(method); }
            catch(NoSuchMethodException e){ return Optional.empty(); }
        });
        if(m.isEmpty()) return null;
        try { return m.get().invoke(o); }
        catch(ReflectiveOperationException e){ throw new IllegalStateException(name,e); }
    }
    boolean bool(Object o,String name){return Boolean.TRUE.equals(read(o,name));}
    String str(Object o,String name){Object v=read(o,name);return v instanceof String?(String)v:"";}
    Rules.Item adapt(Object o) {
        Object a=null,k=null;
        if(o==null)return new Rules.Item(false,false,false,false,false,"","");
        String name=o.getClass().getName();
        String exactType=EXACT_CARD_TYPES.get(name);
        // Subclasses of a verified card type inherit its semantic role. Unknown classes are observed, never guessed.
        if(exactType==null)for(Class<?> type=o.getClass().getSuperclass();type!=null&&type!=Object.class;type=type.getSuperclass()){
            exactType=EXACT_CARD_TYPES.get(type.getName());if(exactType!=null)break;
        }
        if(is(cell,o)){a=read(o,"getArticle");k=read(o,"getItemCell");}
        else if(is(item,o)) k=o;
        else if(kmpCell!=null&&kmpCell.isInstance(o)&&kmpCellItem!=null){
            try{k=kmpCellItem.get(o);}catch(IllegalAccessException e){return new Rules.Item(false,false,false,false,false,"","");}
        }
        else if(is(assemble,o)) k=read(o,"getItemCell");
        else if(is(article,o)){a=o;k=read(o,"getItemCell");}
        else if(exactType==null)return new Rules.Item(false,false,false,false,false,"","");
        if(k==null && a!=null)k=read(a,"getItemCell");
        Object classification=read(k,"getArticleClassification");
        Object base=read(k,"getArticleBase");
        String title=str(base,"getTitle");if(title.isEmpty()) title=str(a,"getTitle");
        boolean videoAd="video_ads".equals(exactType);
        boolean ad=bool(classification,"isAD") || videoAd;
        boolean live=bool(a,"isLiveVideo") || "live".equals(exactType);
        boolean video=bool(a,"isVideoArticle")||bool(classification,"isLongVideo")||bool(read(k,"getContainsElements"),"getHasVideo");
        boolean wenda=bool(classification,"isWenda")||bool(a,"isWendaArticle");
        Set<String> types=new HashSet<>();
        Object series=read(k,"getPSeriesInfo");
        if(!str(series,"getPSeriesID").isEmpty() && !"0".equals(str(series,"getPSeriesID")))types.add("series");
        if(exactType!=null)types.add(exactType);
        // Optional models may be initialized with defaults. Require positive evidence rather than non-null alone.
        if(bool(a,"isUgcVideo") || name.equals("com.bytedance.smallvideo.feed.cell.SmallVideoCell"))types.add("short_video");
        Object user=read(k,"getUserInfo");
        // An author having a live room is not evidence that this article is a live card.
        String author=str(user,"getName");if(author.isEmpty())author=str(a,"getUserName");
        Object uid=read(user,"getUserID");
        String authorId=uid instanceof Number n&&n.longValue()>0?Long.toString(n.longValue()):uid instanceof String s&&s.matches("[1-9][0-9]{0,19}")?s:"";
        Object thread=read(k,"getThreadCustom");
        if(read(thread,"getProductList") instanceof List<?> products&&!products.isEmpty())types.add("products");
        return new Rules.Item(true,ad,live,video,wenda,title,author,Set.copyOf(types),authorId);
    }
}
