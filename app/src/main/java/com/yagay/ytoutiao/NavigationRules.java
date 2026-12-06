package com.yagay.ytoutiao;
import java.util.*;
final class NavigationRules {
    private static final Set<String> CORE=Set.of("home","recommend","main","mine","__all__","tab_home","tab_mine","feed");
    static boolean protectedId(String id,String first,String current){return CORE.contains(id)||Objects.equals(id,first)||Objects.equals(id,current);}
    static List<String> tabs(List<String> ids,Set<String> blocked,String current){
        if(ids.isEmpty()||blocked.isEmpty())return ids;
        ArrayList<String> next=new ArrayList<>();
        String first=ids.get(0);
        for(String id:ids)if(!blocked.contains(id)||CORE.contains(id)||Objects.equals(id,current)||Objects.equals(id,first))next.add(id);
        return next.isEmpty()?ids:next;
    }
    static <V> LinkedHashMap<String,V> channels(LinkedHashMap<String,V> original,Set<String> blocked,List<String> order){
        LinkedHashMap<String,V> kept=new LinkedHashMap<>(),out=new LinkedHashMap<>();
        if(original.isEmpty())return kept;
        String first=original.keySet().iterator().next();
        original.forEach((id,v)->{if(id.equals(first)||CORE.contains(id)||!blocked.contains(id))kept.put(id,v);});
        // First/default and protected channels retain their positions; sort only movable entries.
        ArrayList<String> movable=new ArrayList<>();
        for(String id:order)if(kept.containsKey(id)&&!id.equals(first)&&!CORE.contains(id)&&!movable.contains(id))movable.add(id);
        for(String id:kept.keySet())if(!id.equals(first)&&!CORE.contains(id)&&!movable.contains(id))movable.add(id);
        Iterator<String> next=movable.iterator();
        for(String id:kept.keySet()){String selected=id.equals(first)||CORE.contains(id)?id:next.next();out.put(selected,kept.get(selected));}
        return out;
    }
}
