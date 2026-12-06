package com.yagay.ytoutiao;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

final class ContentAdapter {
    private final Class<?> cell, item, article;
    private final Map<Class<?>, Map<String,Optional<Method>>> methods=new ConcurrentHashMap<>();
    ContentAdapter(ClassLoader l) throws ClassNotFoundException {
        cell=Class.forName("com.bytedance.android.ttdocker.cellref.CellRef",false,l);
        item=Class.forName("com.toutiao.kmp.content.ItemCell",false,l);
        article=Class.forName("com.bytedance.android.ttdocker.article.Article",false,l);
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
        else if(article.isInstance(o)){a=o;k=read(o,"getItemCell");}
        else return new Rules.Item(false,false,false,false,false,"","");
        if(k==null && a!=null)k=read(a,"getItemCell");
        Object classification=read(k,"getArticleClassification");
        Object base=read(k,"getArticleBase");
        String title=str(base,"getTitle");if(title.isEmpty()) title=str(a,"getTitle");
        boolean ad=bool(classification,"isAD");
        boolean live=bool(a,"isLiveVideo");
        boolean video=bool(a,"isVideoArticle")||bool(classification,"isLongVideo");
        boolean wenda=bool(classification,"isWenda");
        return new Rules.Item(true,ad,live,video,wenda,title,str(a,"getUserName"));
    }
}
