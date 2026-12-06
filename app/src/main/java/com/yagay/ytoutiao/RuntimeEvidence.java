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
    record Snapshot(long version,long hostUpdate,long time,String epoch,List<CommonFeatureReport.Row> rows){}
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
        if(stampEnd<0||stampEnd>=section)return null;
        long time;try{time=Long.parseLong(report.substring(stampStart,stampEnd));}catch(NumberFormatException invalid){return null;}
        if(time<=0||time>System.currentTimeMillis()+300000)return null;
        List<CommonFeatureReport.Row> rows=CommonFeatureReport.parse(report,KEYS);
        if(rows.size()!=KEYS.size()||rows.stream().anyMatch(row->!STATES.contains(row.state())||!row.counters().keySet().containsAll(COUNTERS)))return null;
        return new Snapshot(identity[0],identity[1],time,epoch,rows);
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
        return out.put("rows",rows).toString();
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
        return new Snapshot(identity[0],identity[1],time,epoch,List.copyOf(rows));
    }
    static Snapshot read(Context c)throws Exception{return decode(CommonAtomicText.read(file(c),LIMIT),ScanTransport.identity(c));}
    static void write(Context c,Snapshot snapshot)throws Exception{CommonAtomicText.write(file(c),encode(snapshot),LIMIT);}
}
