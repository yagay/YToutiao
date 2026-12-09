package com.yagay.ytoutiao;
import java.util.*;
import java.util.function.*;

/** Pure exact role matching for the personal-page shortcut section, not other content tabs. */
final class MineShortcutRules {
    static final Set<String> KEYS=Set.of("mine_orders","mine_messages","mine_comments","mine_creator","mine_history","mine_tasks","mine_bookshelf","mine_all_functions","mine_chatroom","mine_banner");
    // These keys are paired with titles in MineMenuManager's native default ItemBean constructors.
    static final Map<String,String> IDS=Map.of("msg_notification","mine_messages","private_letter","mine_messages","my_read_history","mine_history","my_comments","mine_comments");
    static String role(String text,String id){return role(text,id,false);}
    static String role(String text,String id,boolean banner){
        // The native ID identifies the action even when the server changes the display label.
        String stable=id==null?null:IDS.get(id);
        if(stable!=null)return stable;
        // A positive native bannerList identifies the dynamic function-banner item, not arbitrary text.
        if(banner)return "mine_banner";
        String label=PageCleanupRules.mine(PageCleanupRules.normalize(text));
        return label!=null&&KEYS.contains(label)?label:null;
    }
    record Result(List<?> items,Map<String,Integer> removed){}
    static Result filter(List<?> source,Function<Object,String> identify,Predicate<String> enabled){
        List<Object> keep=new ArrayList<>(source.size());Map<String,Integer> removed=new LinkedHashMap<>();
        for(Object item:source){String k=identify.apply(item);
            if(k!=null&&KEYS.contains(k)&&enabled.test(k))removed.merge(k,1,Integer::sum);else keep.add(item);
        }
        return new Result(removed.isEmpty()?source:keep,removed);
    }
}
