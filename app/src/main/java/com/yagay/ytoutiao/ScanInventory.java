package com.yagay.ytoutiao;

import java.util.*;

/** Host-only bounded inventory. Never stores article text, author identity, URL or payload. */
final class ScanInventory {
    static final int NAV_LIMIT=256, MODEL_LIMIT=128, FEATURE_LIMIT=64;
    record Entry(String id,String title,boolean protectedEntry,boolean historical){}
    record Model(String type,Set<String> roles,long count){}
    private final LinkedHashMap<String,Entry> tabs=new LinkedHashMap<>(),channels=new LinkedHashMap<>();
    private final LinkedHashMap<String,Model> models=new LinkedHashMap<>();
    private final LinkedHashMap<String,Long> features=new LinkedHashMap<>();
    private static final Set<String> FLAGS=Set.of(Rules.FLAGS);
    private final LinkedHashMap<String,String> pendingTitles=new LinkedHashMap<>();
    private long revision,updated;
    private int dropped;
    private static String clean(String s,int max){
        if(s==null)return "";
        String safe=s.replaceAll("[\\p{Cntrl}\\u202A-\\u202E\\u2066-\\u2069]"," ").trim();
        return safe.substring(0,Math.min(safe.length(),max));
    }
    static boolean validId(String id){return id!=null&&id.matches("[A-Za-z0-9_.:-]{1,120}");}
    private void changed(){revision++;updated=System.currentTimeMillis();}
    private LinkedHashMap<String,Entry> nav(String group){return group.equals("tabs")?tabs:channels;}
    // Preserve previously hidden entries, but never treat a historical entry as currently observed.
    synchronized void list(String group,List<Entry> incoming,Set<String> hidden){
        if(incoming.isEmpty()||incoming.size()>NAV_LIMIT||incoming.stream().anyMatch(e->!validId(e.id())))return;
        var old=nav(group);var next=new LinkedHashMap<String,Entry>();
        for(Entry e:incoming){
            Entry previous=old.get(e.id());String title=clean(e.title(),100);
            if(title.isBlank()&&group.equals("tabs"))title=pendingTitles.getOrDefault(e.id(),"");
            if(title.isBlank()&&previous!=null)title=previous.title();
            next.putIfAbsent(e.id(),new Entry(e.id(),title,e.protectedEntry(),false));
        }
        // Only keep absent entries when a configured rule might have removed them.
        for(Entry e:old.values())if(next.size()<NAV_LIMIT&&hidden.contains(e.id())&&!next.containsKey(e.id()))
            next.put(e.id(),new Entry(e.id(),e.title(),e.protectedEntry(),true));
        if(!new ArrayList<>(old.values()).equals(new ArrayList<>(next.values()))){old.clear();old.putAll(next);changed();}
    }
    synchronized void title(String group,String id,String name){
        if(!validId(id))return;
        var map=nav(group);Entry e=map.get(id);String label=clean(name,100);
        if(label.isBlank())return;
        if(e==null){if(group.equals("tabs")&&(pendingTitles.size()<NAV_LIMIT||pendingTitles.containsKey(id)))pendingTitles.put(id,label);return;}
        if(label.equals(e.title()))return;
        map.put(id,new Entry(id,label,e.protectedEntry(),e.historical()));changed();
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
    synchronized List<Entry> entries(String group){return List.copyOf(nav(group).values());}
    synchronized List<Model> models(){return List.copyOf(models.values());}
    synchronized Map<String,Long> features(){return Map.copyOf(features);}
    synchronized int dropped(){return dropped;}
    synchronized String diagnosticReport(){
        StringBuilder b=new StringBuilder("\n[automatic discovery: observations, not effects]\n");
        b.append("tabs=").append(tabs.size()).append(" channels=").append(channels.size()).append(" dropped_model_samples=").append(dropped).append('\n');
        features.forEach((k,v)->b.append(k).append(" observations=").append(v).append('\n'));
        for(Model model:models.values())b.append(model.type()).append(" roles=").append(model.roles()).append(" samples=").append(model.count()).append('\n');
        return b.toString();
    }
    synchronized void restore(List<Entry> tabList,List<Entry> channelList,Set<String> hiddenTabs,Set<String> hiddenChannels){
        restoreGroup(tabs,tabList,hiddenTabs);restoreGroup(channels,channelList,hiddenChannels);
    }
    private void restoreGroup(LinkedHashMap<String,Entry> target,List<Entry> old,Set<String> hidden){
        boolean empty=target.isEmpty(),modified=false;
        for(Entry e:old){
            if(!validId(e.id()))continue;
            Entry existing=target.get(e.id());String label=clean(e.title(),100);
            if(existing!=null){if(existing.title().isBlank()&&!label.isBlank()){target.put(e.id(),new Entry(e.id(),label,existing.protectedEntry(),existing.historical()));modified=true;}}
            else if(target.size()<NAV_LIMIT&&(empty||hidden.contains(e.id()))){target.put(e.id(),new Entry(e.id(),label,e.protectedEntry(),true));modified=true;}
        }
        if(modified)changed();
    }
}
