package com.yagay.ytoutiao;

import org.json.JSONObject;
import java.util.*;

/** Portable allowlist only: no account, tokens, log, cache, scan inventory or epoch. */
final class SettingsTransfer {
    static final int LIMIT=64*1024;
    static final Set<String> FLAGS=Set.of(Rules.FLAGS);
    static Map<String,Object> defaults(){
        Map<String,Object> result=new LinkedHashMap<>();
        for(String k:Rules.FLAGS)result.put(k,Rules.defaultFlag(k));
        for(String k:Rules.TEXT_KEYS)result.put(k,Rules.defaultText(k));return result;
    }
    static String encode(Map<String,Object> values)throws Exception{
        return new JSONObject().put("schema",1).put("app","YToutiao").put("settings",new JSONObject(validate(values))).toString(2);
    }
    static Map<String,Object> decode(String raw)throws Exception{
        JSONObject doc=new JSONObject(raw);
        if(doc.getInt("schema")!=1||!"YToutiao".equals(doc.getString("app")))throw new IllegalArgumentException("不支持的备份格式");
        JSONObject data=doc.getJSONObject("settings");Map<String,Object> values=new LinkedHashMap<>();
        for(Iterator<String> it=data.keys();it.hasNext();){String key=it.next();if(FLAGS.contains(key)||Rules.TEXT_KEYS.contains(key))values.put(key,data.get(key));}
        if(values.isEmpty())throw new IllegalArgumentException("没有可恢复的设置");
        return validate(values);
    }
    static Map<String,Object> validate(Map<String,Object> source){
        Map<String,Object> result=new LinkedHashMap<>();
        for(var e:source.entrySet()){
            String key=e.getKey();Object value=e.getValue();
            if(FLAGS.contains(key)){
                if(!(value instanceof Boolean))throw new IllegalArgumentException("无效开关："+key);
                result.put(key,value);
            }else if(Rules.TEXT_KEYS.contains(key)){
                if(!(value instanceof String s)||s.length()>16384)throw new IllegalArgumentException("无效文本："+key);
                if(key.equals("default_speed")){
                    if(s.isBlank())s="1.0";
                    if(!Float.isFinite(PlaybackPolicy.speed(s)))throw new IllegalArgumentException("倍速必须为 0.5–3");
                }
                if(key.equals("search_selectors")&&Rules.lines(s).size()!=WebEnhancements.rules(s).size())throw new IllegalArgumentException("无效网页选择器");
                if(Set.of("tabs","channels","channel_order").contains(key)){
                    Set<String> ids=Rules.lines(s);if(ids.size()>256||ids.stream().anyMatch(id->!ScanInventory.validId(id)))throw new IllegalArgumentException("无效导航或频道 ID");
                }
                result.put(key,s);
            }
        }
        return result;
    }
}
