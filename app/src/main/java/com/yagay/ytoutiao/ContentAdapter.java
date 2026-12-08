package com.yagay.ytoutiao;
import java.lang.reflect.*;
import java.util.*;

final class ContentAdapter {
    private final Class<?> cell, item, article, assemble;
    private final Class<?> kmpCell;
    private final Field kmpCellItem;
    private record Role(String owner,String field,String type){}
    private static final String KMP="com.toutiao.kmp.content.";
    private static final String ARTICLE="com.bytedance.android.ttdocker.article.Article";
    private static final String CELL="com.bytedance.android.ttdocker.cellref.CellRef";
    private static final Map<String,List<Role>> ROLES=Map.ofEntries(
        Map.entry("getArticle",List.of(new Role(CELL,"article",ARTICLE))),
        Map.entry("getItemCell",List.of(new Role(CELL,"itemCell",KMP+"ItemCell"),new Role(ARTICLE,"itemCell",KMP+"ItemCell"),new Role(KMP+"AssembleCell","itemCell",KMP+"ItemCell"))),
        Map.entry("getArticleClassification",List.of(new Role(KMP+"ItemCell","articleClassification",KMP+"ArticleClassification"))),
        Map.entry("getArticleBase",List.of(new Role(KMP+"ItemCell","articleBase",KMP+"ArticleBase"))),
        Map.entry("getContainsElements",List.of(new Role(KMP+"ItemCell","containsElements",KMP+"ContainsElements"))),
        Map.entry("getPSeriesInfo",List.of(new Role(KMP+"ItemCell","pSeriesInfo",KMP+"PSeriesInfo"))),
        Map.entry("getThreadCustom",List.of(new Role(KMP+"ItemCell","threadCustom",KMP+"ThreadCustom"))),
        Map.entry("getUserInfo",List.of(new Role(KMP+"ItemCell","userInfo",KMP+"UserInfo"))),
        Map.entry("getPlayEntity",List.of(new Role("com.ss.android.videoshop.controller.VideoController","","com.ss.android.videoshop.entity.PlayEntity"))),
        Map.entry("getVideoEngine",List.of(new Role("com.ss.android.videoshop.controller.VideoController","","com.ss.ttvideoengine.TTVideoEngine"))),
        Map.entry("getPlaybackParams",List.of(new Role("com.ss.android.videoshop.controller.VideoController","","com.ss.ttm.player.PlaybackParams"))));
    private static Class<?> owner(Object o,String name){for(Class<?> c=o.getClass();c!=null;c=c.getSuperclass())if(c.getName().equals(name))return c;return null;}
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
        if(o==null)return null;
        Role role=null;Class<?> knownOwner=null;
        for(Role r:ROLES.getOrDefault(name,List.of())){Class<?> found=owner(o,r.owner());if(found!=null){role=r;knownOwner=found;break;}}
        Method m=ReflectiveMembers.getter(o.getClass(),name,role==null?"":role.type());
        if(m!=null){
            try{return m.invoke(o);}catch(ReflectiveOperationException e){throw new IllegalStateException(name,e);}
        }
        if(role==null)return null;
        // APK proves these nested model types. Never guess arbitrary strings or Boolean properties.
        Field f=role.field().isEmpty()?null:ReflectiveMembers.field(knownOwner,role.field());
        if(f==null||!f.getType().getName().equals(role.type()))f=ReflectiveMembers.uniqueField(knownOwner,role.type());
        return ReflectiveMembers.readField(o,f);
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
