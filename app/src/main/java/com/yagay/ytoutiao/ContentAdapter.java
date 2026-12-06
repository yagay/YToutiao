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
        cell=Class.forName("com.bytedance.android.ttdocker.cellref.CellRef",false,l);
        item=Class.forName("com.toutiao.kmp.content.ItemCell",false,l);
        assemble=Class.forName("com.toutiao.kmp.content.AssembleCell",false,l);
        article=Class.forName("com.bytedance.android.ttdocker.article.Article",false,l);
        Class<?> wrapped=null;Field field=null;
        try{
            wrapped=Class.forName("com.toutiao.kmp.model.CellRef",false,l);
            for(Field f:wrapped.getDeclaredFields())if(!Modifier.isStatic(f.getModifiers())&&f.getType()==item){
                if(field!=null){field=null;break;}field=f;
            }
            if(field!=null)field.setAccessible(true);
        }catch(Exception|LinkageError ignored){field=null;}
        kmpCell=wrapped;kmpCellItem=field;
    }
    Object read(Object o,String name) {
        if(o==null) return null;
        Optional<Method> m=methods.computeIfAbsent(o.getClass(),k->new ConcurrentHashMap<>()).computeIfAbsent(name,k->{
            try { return Optional.of(o.getClass().getMethod(k)); }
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
        if(cell.isInstance(o)){a=read(o,"getArticle");k=read(o,"getItemCell");}
        else if(item.isInstance(o)) k=o;
        else if(kmpCell!=null&&kmpCell.isInstance(o)&&kmpCellItem!=null){
            try{k=kmpCellItem.get(o);}catch(IllegalAccessException e){return new Rules.Item(false,false,false,false,false,"","");}
        }
        else if(assemble.isInstance(o)) k=read(o,"getItemCell");
        else if(article.isInstance(o)){a=o;k=read(o,"getItemCell");}
        else return new Rules.Item(false,false,false,false,false,"","");
        if(k==null && a!=null)k=read(a,"getItemCell");
        Object classification=read(k,"getArticleClassification");
        Object base=read(k,"getArticleBase");
        String title=str(base,"getTitle");if(title.isEmpty()) title=str(a,"getTitle");
        String name=o==null?"":o.getClass().getName();
        boolean videoAd=name.equals("com.bytedance.news.ad.shortvideo.ShortVideoAdCell");
        boolean ad=bool(classification,"isAD") || videoAd;
        boolean live=bool(a,"isLiveVideo") || (o!=null && o.getClass().getName().equals("com.ss.android.article.base.feature.feed.provider.SportLiveCellProvider$SportLiveCell"));
        boolean video=bool(a,"isVideoArticle")||bool(classification,"isLongVideo")||bool(read(k,"getContainsElements"),"getHasVideo");
        boolean wenda=bool(classification,"isWenda")||bool(a,"isWendaArticle");
        Set<String> types=new HashSet<>();
        Object series=read(k,"getPSeriesInfo");
        if(!str(series,"getPSeriesID").isEmpty() && !"0".equals(str(series,"getPSeriesID")))types.add("series");
        if(name.equals("com.bytedance.article.model.NovelHistoryCell"))types.add("novel");
        if(name.equals("com.ss.android.ugc.detail.detail.videocard.hotplaylet.RecentHotPlayletCellRef"))types.add("drama");
        if(name.equals("com.ss.android.article.base.feature.feed.provider.RedPacketCellProvider$RedPacketCell"))types.add("red_packet");
        if(name.equals("com.bytedance.article.common.model.feed.RecommendFollowDividerCell")||name.equals("com.bytedance.smallvideo.feed.cell.UGCVideoRecommendUserCell"))types.add("follow_cards");
        if(name.equals("com.bytedance.live_ecommerce.docker.combination.cell.LiveCombinationCell")||name.equals("com.bytedance.live_ecommerce.docker.questionnaire.ECQuestionnaireCell"))types.add("commerce_cards");
        if(videoAd)types.add("video_ads");
        // Optional models may be initialized with defaults. Require positive evidence rather than non-null alone.
        if(bool(a,"isUgcVideo") || name.equals("com.bytedance.smallvideo.feed.cell.SmallVideoCell"))types.add("short_video");
        Object user=read(k,"getUserInfo");
        String room=str(read(user,"getLiveInfo"),"getRoomID");
        if(!room.isEmpty()&&!room.equals("0")&&room.matches("[0-9]+"))live=true;
        String author=str(user,"getName");if(author.isEmpty())author=str(a,"getUserName");
        Object uid=read(user,"getUserID");String authorId=uid instanceof Number n&&n.longValue()>0?Long.toString(n.longValue()):"";
        Object thread=read(k,"getThreadCustom");
        if(read(thread,"getProductList") instanceof List<?> products&&!products.isEmpty())types.add("products");
        return new Rules.Item(true,ad,live,video,wenda,title,author,Set.copyOf(types),authorId);
    }
}
