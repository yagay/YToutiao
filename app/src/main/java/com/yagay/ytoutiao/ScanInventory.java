package com.yagay.ytoutiao;

import java.util.*;

/** Host-only bounded inventory. Never stores article text, author identity, URL or payload. */
final class ScanInventory {
    static final int NAV_LIMIT=256, MODEL_LIMIT=128, FEATURE_LIMIT=Rules.FLAGS.length;
    record Entry(String id,String title,boolean protectedEntry,boolean historical){}
    record Model(String type,Set<String> roles,long count){}
    private final com.yagay.hook.CommonMenuInventory tabs=new com.yagay.hook.CommonMenuInventory(NAV_LIMIT),channels=new com.yagay.hook.CommonMenuInventory(NAV_LIMIT);
    private final LinkedHashMap<String,Model> models=new LinkedHashMap<>();
    private final LinkedHashMap<String,Long> features=new LinkedHashMap<>();
    private static final Set<String> FLAGS=Set.of(Rules.FLAGS);
    private long revision,updated;
    private int dropped;
    static boolean validId(String id){return com.yagay.hook.CommonMenuInventory.validId(id);}
    private void changed(){revision++;updated=System.currentTimeMillis();}
    private com.yagay.hook.CommonMenuInventory nav(String group){return group.equals("tabs")?tabs:channels;}
    private static List<com.yagay.hook.CommonMenuInventory.Entry> shared(List<Entry> values){
        return values.stream().map(e->new com.yagay.hook.CommonMenuInventory.Entry(e.id(),e.title(),e.protectedEntry(),e.historical())).collect(java.util.stream.Collectors.toList());
    }
    synchronized void list(String group,List<Entry> incoming,Set<String> hidden){
        if(nav(group).observe(shared(incoming),hidden))changed();
    }
    synchronized void title(String group,String id,String name){
        if(nav(group).title(id,name,group.equals("tabs")))changed();
    }
    synchronized void observed(String key){observed(key,1);}
    synchronized void observed(String key,long amount){
        if(!FLAGS.contains(key)||amount<=0)return;
        if(features.size()<FEATURE_LIMIT||features.containsKey(key)){
            features.merge(key,amount,(a,b)->a>Long.MAX_VALUE-b?Long.MAX_VALUE:a+b);changed();
        }
    }
    synchronized void model(String name,Rules.Item item){
        if(name==null||!name.matches("[A-Za-z0-9_.$]{1,240}"))return;
        Set<String> roles=new TreeSet<>();
        if(item.recognized()){
            if(item.ad())roles.add("feed_ads");if(item.live())roles.add("live");if(item.video())roles.add("video");if(item.wenda())roles.add("wenda");
            for(String k:item.types())if(Rules.CONTENT_TYPES.contains(k))roles.add(k);
            if(roles.isEmpty())roles.add("recognized_other");
        }else roles.add("unknown");
        Model previous=models.get(name);
        if(previous==null&&models.size()>=MODEL_LIMIT){if(dropped<Integer.MAX_VALUE){dropped++;changed();}return;}
        if(previous!=null){roles.addAll(previous.roles());models.put(name,new Model(name,Set.copyOf(roles),previous.count()==Long.MAX_VALUE?Long.MAX_VALUE:previous.count()+1));}
        else models.put(name,new Model(name,Set.copyOf(roles),1));
        changed();
    }
    synchronized long revision(){return revision;}
    synchronized long updated(){return updated;}
    synchronized List<Entry> entries(String group){return nav(group).entries().stream().map(e->new Entry(e.id(),e.title(),e.protectedEntry(),e.historical())).collect(java.util.stream.Collectors.toList());}
    synchronized List<Model> models(){return List.copyOf(models.values());}
    synchronized Map<String,Long> features(){return Map.copyOf(features);}
    synchronized int dropped(){return dropped;}
    synchronized String diagnosticReport(){
        StringBuilder b=new StringBuilder("\n[automatic discovery: observations, not effects]\n");
        b.append("tabs=").append(tabs.entries().size()).append(" channels=").append(channels.entries().size()).append(" dropped_model_samples=").append(dropped).append('\n');
        features.forEach((k,v)->b.append(k).append(" observations=").append(v).append('\n'));
        for(Model model:models.values())b.append(model.type()).append(" roles=").append(model.roles()).append(" samples=").append(model.count()).append('\n');
        return b.toString();
    }
    synchronized void restore(List<Entry> tabList,List<Entry> channelList,Set<String> hiddenTabs,Set<String> hiddenChannels){
        boolean changedTabs=tabs.restore(shared(tabList),hiddenTabs);
        boolean changedChannels=channels.restore(shared(channelList),hiddenChannels);
        if(changedTabs||changedChannels)changed();
    }
}
