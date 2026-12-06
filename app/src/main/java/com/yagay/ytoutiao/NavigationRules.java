package com.yagay.ytoutiao;
import java.util.*;
import com.yagay.hook.CommonSelectionPlan;
final class NavigationRules {
    // The official semantic policy stays in this project, not YCommon.
    private static final Set<String> CORE=Set.of("home","recommend","main","mine","__all__","tab_home","tab_mine","feed");
    static boolean protectedId(String id,String first,String current){return CORE.contains(id)||Objects.equals(id,first)||Objects.equals(id,current);}
    static List<String> tabs(List<String> ids,Set<String> blocked,String current){
        if(ids.isEmpty()||blocked.isEmpty())return ids;
        return CommonSelectionPlan.apply(ids,id->id,id->protectedId(id,ids.get(0),current),blocked,List.of(),false);
    }
    static <V> LinkedHashMap<String,V> channels(LinkedHashMap<String,V> original,Set<String> blocked,List<String> order){
        LinkedHashMap<String,V> out=new LinkedHashMap<>();if(original.isEmpty())return out;
        List<String> ids=new ArrayList<>(original.keySet());String first=ids.get(0);
        for(String id:CommonSelectionPlan.apply(ids,x->x,x->protectedId(x,first,""),blocked,order,false))out.put(id,original.get(id));
        return out;
    }
}
