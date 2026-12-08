package com.yagay.ytoutiao;

import org.json.JSONObject;
import java.util.*;

/** Portable allowlist only: no account, tokens, log, cache, scan inventory or epoch. */
final class SettingsTransfer {
    static final int LIMIT=64*1024;
    static final Set<String> FLAGS=Set.of(Rules.FLAGS);
    private static final com.yagay.common.CommonSettingSchema SCHEMA=schema();
    private static com.yagay.common.CommonSettingSchema schema(){
        List<com.yagay.common.CommonSettingSchema.Spec> specs=new ArrayList<>();
        for(String key:Rules.FLAGS)specs.add(new com.yagay.common.CommonSettingSchema.Spec(key,com.yagay.common.CommonSettingSchema.Type.BOOLEAN,Rules.defaultFlag(key),v->true));
        for(String key:Rules.TEXT_KEYS)specs.add(new com.yagay.common.CommonSettingSchema.Spec(key,com.yagay.common.CommonSettingSchema.Type.STRING,Rules.defaultText(key),v->validText(key,(String)v)));
        return new com.yagay.common.CommonSettingSchema(specs);
    }
    private static boolean validText(String key,String s){
        if(s.length()>16384)return false;
        if(key.equals("default_speed"))return Float.isFinite(PlaybackPolicy.speed(s));
        if(key.equals("settings_custom_labels"))return Rules.lines(s).size()<=60&&Rules.lines(s).stream().allMatch(v->v.length()<=48);
        if(key.equals("search_selectors"))return Rules.lines(s).size()==WebEnhancements.rules(s).size();
        if(Set.of("tabs","channels","channel_order").contains(key)){
            Set<String> ids=Rules.lines(s);return ids.size()<=256&&ids.stream().allMatch(ScanInventory::validId);
        }
        return true;
    }
    static Map<String,Object> defaults(){return SCHEMA.defaults();}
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
        Map<String,Object> input=new LinkedHashMap<>(source);
        if(input.get("default_speed") instanceof String s&&s.isBlank())input.put("default_speed","1.0");
        return SCHEMA.validate(input);
    }
}
