package com.yagay.ytoutiao;

import android.content.Context;
import com.yagay.common.CommonAtomicText;
import com.yagay.hook.CommonFeatureReport;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** No raw logs, content text, rule values, route names or exceptions cross this endpoint. */
final class RuntimeEvidence {
    static final int LIMIT=48*1024;
    static final Set<String> STATES=Set.of("DISABLED","POLICY_ENABLED","MASTER_DISABLED","ISOLATED","ERROR_NO_CHANGE_EVIDENCE","MODULE_CHANGE_RECORDED","TRIGGERED_NO_CHANGE_EVIDENCE","REGISTERED_NOT_TRIGGERED","UNMATCHED_OR_REGISTRATION_FAILED","NOT_REGISTERED_OR_DEFERRED");
    static final List<String> COUNTERS=List.of("registered","missing","callbacks","change_evidence","errors","isolated");
    static final Set<String> KEYS=Set.of(Rules.FLAGS);
    // Only fixed module event counters are exported; no titles, paths, schemas or raw logs.
    static final Map<String,String> CHATROOM_EVENTS=Map.ofEntries(
        Map.entry("pre_draw_layout_changes","page-cleanup:pre-draw-layout"),
        Map.entry("home_reward_collapsed","home_promotion:luckycat-collapsed"),
        Map.entry("home_ai_collapsed","home_gpt_entrance:collapsed"),
        Map.entry("nav_initial_filtered","tabs:cold-filtered"),
        Map.entry("nav_initial_verified","tabs:cold-verified"),
        Map.entry("nav_initial_unresolved","tabs:cold-unresolved"),
        Map.entry("nav_initial_mismatch","tabs:cold-mismatch"),
        Map.entry("container_calls","mine:carousel-bind-seen"),
        Map.entry("container_hidden","mine:carousel-container-hidden"),
        Map.entry("wrapper_hidden","mine:carousel-wrapper-hidden"),
        Map.entry("model_unresolved","mine:carousel-model-unresolved"),
        Map.entry("model_match_batches","mine:chatroom-carousel-match"),
        Map.entry("filtered_batches","mine:carousel-filtered"),
        Map.entry("adapter_submit_calls","mine:carousel-adapter-submit"),
        Map.entry("adapter_chatroom_batches","mine:carousel-adapter-chatroom"),
        Map.entry("native_inspected","mine:carousel-native-inspected"),
        Map.entry("remaining_chatroom","mine:carousel-remaining-chatroom"),
        Map.entry("count_unresolved","mine:carousel-count-unresolved"),
        Map.entry("count_mismatch","mine:carousel-count-mismatch"),
        Map.entry("count_error","mine:carousel-count-error"),
        Map.entry("verified_carousel_removal","mine:carousel-chatroom-verified"),
        Map.entry("header_match","mine:chatroom-carousel-header"),
        Map.entry("hotboard_hidden","mine:chatroom-hotboard-hidden"),
        Map.entry("shortcut_hidden","mine:chatroom-shortcut-hidden"),
        Map.entry("native_view_hidden","mine:chatroom-native-view-hidden"));
    record Snapshot(long version,long hostUpdate,long time,String epoch,List<CommonFeatureReport.Row> rows,Map<String,Long> chatroomTrace,List<String> popupIds){
        Snapshot(long version,long hostUpdate,long time,String epoch,List<CommonFeatureReport.Row> rows){this(version,hostUpdate,time,epoch,rows,Map.of(),List.of());}
        Snapshot(long version,long hostUpdate,long time,String epoch,List<CommonFeatureReport.Row> rows,Map<String,Long> trace){this(version,hostUpdate,time,epoch,rows,trace,List.of());}
    }
    static Map<String,Long> parseTrace(String report){
        int start=report.lastIndexOf("\n[chatroom-trace]\n");
        if(start<0)return Map.of();
        Map<String,Long> trace=new LinkedHashMap<>();
        for(String line:report.substring(start+"\n[chatroom-trace]\n".length()).split("\\R")){
            if(line.isEmpty())continue;
            String[] parts=line.split("=",2);
            if(parts.length!=2||!CHATROOM_EVENTS.containsKey(parts[0])||!parts[1].matches("[0-9]{1,10}"))continue;
            long n=Long.parseLong(parts[1]);if(n<=Integer.MAX_VALUE)trace.put(parts[0],n);
        }
        return Map.copyOf(trace);
    }
    static List<String> parsePopupIds(String report){
        int start=report.lastIndexOf("\n[popup-ids]\n");if(start<0)return List.of();
        Set<String> result=new LinkedHashSet<>();
        for(String line:report.substring(start+"\n[popup-ids]\n".length()).split("\\R")){
            if(result.size()>=48||line.startsWith("["))break;
            if(ExtraCleanupCatalog.validPopupId(line))result.add(line);
        }
        return List.copyOf(result);
    }
    static File file(Context c){return new File(c.getFilesDir(),"feature-evidence-v1.json");}
    static Snapshot create(String report,long[] identity){
        if(!report.startsWith("YToutiao structured diagnostics v1\nepoch="))return null;
        int start=report.indexOf("epoch=")+6,end=report.indexOf('\n',start);
        if(end<0)return null;String epoch=report.substring(start,end);
        if(!validEpoch(epoch))return null;
        int marker=report.indexOf("\ncheckpoint=",end);
        int section=report.indexOf("\n[features]",end);
        if(marker<0||section<0||marker>=section)return null;
        int stampStart=marker+"\ncheckpoint=".length(),stampEnd=report.indexOf('\n',stampStart);
        if(stampEnd<0||stampEnd>section)return null;
        long time;try{time=Long.parseLong(report.substring(stampStart,stampEnd));}catch(NumberFormatException invalid){return null;}
        if(time<=0||time>System.currentTimeMillis()+300000)return null;
        List<CommonFeatureReport.Row> rows=CommonFeatureReport.parse(report,KEYS);
        if(rows.size()!=KEYS.size()||rows.stream().anyMatch(row->!STATES.contains(row.state())||!row.counters().keySet().containsAll(COUNTERS)))return null;
        return new Snapshot(identity[0],identity[1],time,epoch,rows,parseTrace(report),parsePopupIds(report));
    }
    private static boolean validEpoch(String s){return s!=null&&(s.equals("initial")||s.matches("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"));}
    static String encode(Snapshot value)throws JSONException{
        JSONObject out=new JSONObject().put("schema",1).put("package",ScanTransport.HOST).put("version",value.version()).put("hostUpdate",value.hostUpdate()).put("time",value.time()).put("epoch",value.epoch());
        JSONArray rows=new JSONArray();
        for(var row:value.rows()){
            if(!KEYS.contains(row.key())||!STATES.contains(row.state()))continue;
            JSONObject counts=new JSONObject();for(String k:COUNTERS)counts.put(k,Math.max(0,row.counters().getOrDefault(k,0L)));
            rows.put(new JSONObject().put("key",row.key()).put("state",row.state()).put("counters",counts));
        }
        JSONObject trace=new JSONObject();for(var e:value.chatroomTrace().entrySet())if(CHATROOM_EVENTS.containsKey(e.getKey())&&e.getValue()>=0&&e.getValue()<=Integer.MAX_VALUE)trace.put(e.getKey(),e.getValue());
        JSONArray ids=new JSONArray();for(String id:value.popupIds())if(ids.length()<48&&ExtraCleanupCatalog.validPopupId(id))ids.put(id);
        return out.put("rows",rows).put("chatroomTrace",trace).put("popupIds",ids).toString();
    }
    static Snapshot decode(String raw,long[] identity)throws Exception{
        if(raw==null||raw.length()>LIMIT||raw.getBytes(StandardCharsets.UTF_8).length>LIMIT)throw new IOException("invalid evidence size");
        JSONObject obj=new JSONObject(raw);
        if(obj.getInt("schema")!=1||!ScanTransport.HOST.equals(obj.getString("package"))||obj.getLong("version")!=identity[0]||obj.getLong("hostUpdate")!=identity[1])throw new IOException("host changed");
        long time=obj.getLong("time");String epoch=obj.getString("epoch");
        if(time<=0||time>System.currentTimeMillis()+300000||!validEpoch(epoch))throw new IOException("invalid evidence identity");
        JSONArray arr=obj.getJSONArray("rows");if(arr.length()!=KEYS.size())throw new IOException("incomplete evidence");
        ArrayList<CommonFeatureReport.Row> rows=new ArrayList<>();HashSet<String> seen=new HashSet<>();
        for(int i=0;i<arr.length();i++){
            JSONObject row=arr.getJSONObject(i);String key=row.getString("key"),state=row.getString("state");
            if(!KEYS.contains(key)||!seen.add(key)||!STATES.contains(state))throw new IOException("invalid feature evidence");
            JSONObject counts=row.getJSONObject("counters");Map<String,Long> numbers=new LinkedHashMap<>();
            for(String name:COUNTERS){long n=counts.getLong(name);if(n<0)throw new IOException("invalid count");numbers.put(name,n);}
            rows.add(new CommonFeatureReport.Row(key,state,Map.copyOf(numbers)));
        }
        Map<String,Long> trace=new LinkedHashMap<>();
        JSONObject rawTrace=obj.optJSONObject("chatroomTrace");
        if(rawTrace!=null)for(String key:CHATROOM_EVENTS.keySet())if(rawTrace.has(key)){
            long n=rawTrace.getLong(key);if(n<0||n>Integer.MAX_VALUE)throw new IOException("invalid trace count");trace.put(key,n);
        }
        Set<String> ids=new LinkedHashSet<>();JSONArray popup=obj.optJSONArray("popupIds");
        if(popup!=null){if(popup.length()>48)throw new IOException("too many popup ids");
            for(int i=0;i<popup.length();i++){String id=popup.getString(i);if(!ExtraCleanupCatalog.validPopupId(id)||!ids.add(id))throw new IOException("invalid popup id");}
        }
        return new Snapshot(identity[0],identity[1],time,epoch,List.copyOf(rows),Map.copyOf(trace),List.copyOf(ids));
    }
    static Snapshot read(Context c)throws Exception{return decode(CommonAtomicText.read(file(c),LIMIT),ScanTransport.identity(c));}
    static void write(Context c,Snapshot snapshot)throws Exception{CommonAtomicText.write(file(c),encode(snapshot),LIMIT);}
}
