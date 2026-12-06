package com.yagay.ytoutiao;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Bundle;
import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Module-only catalog transport. Private host fallback is optional Root-readable, never world-readable. */
final class ScanTransport {
    static final String HOST="com.ss.android.article.news", AUTHORITY="com.yagay.ytoutiao.scan";
    static final String FILE="navigation-scan-v1.json";
    static final int LIMIT=180*1024;
    record Snapshot(long version,long hostUpdate,long time,List<ScanInventory.Entry> tabs,List<ScanInventory.Entry> channels,Map<String,Long> features,List<String> models,int dropped){}
    static long[] identity(Context c)throws Exception{
        PackageInfo info=c.getPackageManager().getPackageInfo(HOST,0);return new long[]{info.getLongVersionCode(),info.lastUpdateTime};
    }
    static String encode(ScanInventory inv,long[] identity)throws JSONException{
        synchronized(inv){
        JSONObject o=new JSONObject().put("schema",1).put("package",HOST).put("version",identity[0]).put("hostUpdate",identity[1]).put("time",inv.updated()).put("dropped",inv.dropped());
        for(String group:List.of("tabs","channels")){
            JSONArray arr=new JSONArray();for(var e:inv.entries(group))arr.put(new JSONObject().put("id",e.id()).put("title",e.title()).put("protected",e.protectedEntry()).put("historical",e.historical()));o.put(group,arr);
        }
        o.put("features",new JSONObject(inv.features()));JSONArray models=new JSONArray();
        for(var m:inv.models())models.put(new JSONObject().put("type",m.type()).put("roles",new JSONArray(m.roles())).put("count",m.count()));
        o.put("models",models);return o.toString();
        }
    }
    static Snapshot decode(String text,long[] identity)throws Exception{
        if(text==null||text.length()>LIMIT||text.getBytes(StandardCharsets.UTF_8).length>LIMIT)throw new IOException("invalid snapshot size");
        JSONObject o=new JSONObject(text);
        if(o.getInt("schema")!=1||!HOST.equals(o.getString("package"))||o.getLong("version")!=identity[0]||o.getLong("hostUpdate")!=identity[1])throw new IOException("host version changed");
        Map<String,Long> features=new LinkedHashMap<>();JSONObject f=o.optJSONObject("features");
        if(f!=null)for(String k:Rules.FLAGS)if(f.has(k))features.put(k,Math.max(0,f.optLong(k)));
        List<String> models=new ArrayList<>();JSONArray a=o.optJSONArray("models");
        if(a!=null)for(int i=0;i<Math.min(a.length(),ScanInventory.MODEL_LIMIT);i++){
            JSONObject m=a.optJSONObject(i);if(m==null)continue;String type=m.optString("type");
            if(!type.matches("[A-Za-z0-9_.$]{1,240}"))continue;
            JSONArray roles=m.optJSONArray("roles");List<String> valid=new ArrayList<>();
            if(roles!=null)for(int j=0;j<Math.min(roles.length(),32);j++){String k=roles.optString(j);if(Set.of(Rules.FLAGS).contains(k)||k.equals("unknown")||k.equals("recognized_other"))valid.add(k);}
            models.add(type+" | "+String.join(", ",valid)+" | "+Math.max(0,m.optLong("count")));
        }
        long time=o.getLong("time");if(time<0||time>System.currentTimeMillis()+300000)throw new IOException("invalid time");
        return new Snapshot(identity[0],identity[1],time,entries(o.getJSONArray("tabs")),entries(o.getJSONArray("channels")),Map.copyOf(features),List.copyOf(models),Math.max(0,o.optInt("dropped")));
    }
    private static List<ScanInventory.Entry> entries(JSONArray a)throws Exception{
        if(a.length()>ScanInventory.NAV_LIMIT)throw new IOException("too many entries");
        List<ScanInventory.Entry> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(int i=0;i<a.length();i++){
            JSONObject e=a.getJSONObject(i);String id=e.getString("id"),title=e.optString("title");
            if(!ScanInventory.validId(id)||!seen.add(id)||title.length()>100||title.matches(".*[\\p{Cntrl}\\u202A-\\u202E\\u2066-\\u2069].*"))throw new IOException("invalid entry");
            out.add(new ScanInventory.Entry(id,title,e.optBoolean("protected"),e.optBoolean("historical")));
        }return List.copyOf(out);
    }
    static File file(Context c){return new File(c.getFilesDir(),FILE);}
    static synchronized void write(File f,String text)throws IOException{com.yagay.common.CommonAtomicText.write(f,text,LIMIT);}
    static synchronized String read(File f)throws IOException{return com.yagay.common.CommonAtomicText.read(f,LIMIT);}
    private final ScanInventory inventory;
    private volatile Context context;
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"YToutiao-scan");t.setDaemon(true);return t;});
    private long persisted=-1,published=-1,lastAttempt;private long[] hostIdentity;private boolean initialised;
    private final java.util.function.Function<String,Set<String>> hidden;
    private String lastJson;
    private volatile String pendingEvidence;
    private String lastEvidence;
    private long lastEvidenceAttempt;
    void offerEvidence(String report){pendingEvidence=report;}
    private void publishEvidence(Context c){
        String report=pendingEvidence;
        long now=android.os.SystemClock.elapsedRealtime();
        if(report==null||report==lastEvidence||now-lastEvidenceAttempt<2000)return;
        lastEvidenceAttempt=now;
        try{
            var snapshot=RuntimeEvidence.create(report,hostIdentity);if(snapshot==null){lastEvidence=report;return;}
            Bundle args=new Bundle();args.putString("snapshot",RuntimeEvidence.encode(snapshot));
            Bundle result=c.getContentResolver().call(Uri.parse("content://"+AUTHORITY),"publishEvidence",null,args);
            if(result==null||!result.getBoolean("accepted"))throw new IOException("provider unavailable");
            lastEvidence=report;
        }catch(Exception|LinkageError e){lastEvidenceAttempt=now+28000;}
    }
    ScanTransport(ScanInventory inv,java.util.function.Function<String,Set<String>> hidden){inventory=inv;this.hidden=hidden;}
    synchronized void attach(Context c){
        if(c==null||context!=null)return;Context app=c.getApplicationContext();context=app==null?c:app;
        worker.scheduleWithFixedDelay(this::publish,0,2,TimeUnit.SECONDS);
    }
    private void publish(){
        Context c=context;if(c==null)return;
        try{
            if(!initialised){
                hostIdentity=identity(c);initialised=true;
                try{Snapshot old=decode(read(file(c)),hostIdentity);inventory.restore(old.tabs(),old.channels(),hidden.apply("tabs"),hidden.apply("channels"));}catch(Exception ignored){}
            }
            publishEvidence(c);
            long rev=inventory.revision();if(rev==0)return;
            if(rev!=persisted){
                lastJson=encode(inventory,hostIdentity);write(file(c),lastJson);persisted=rev;
            }
            long now=android.os.SystemClock.elapsedRealtime();
            if(lastJson==null||rev==published||now-lastAttempt<2000)return;
            lastAttempt=now;
            try{
                Bundle args=new Bundle();args.putString("snapshot",lastJson);
                Bundle result=c.getContentResolver().call(Uri.parse("content://"+AUTHORITY),"publish",null,args);
                if(result==null||!result.getBoolean("accepted"))throw new IOException("provider unavailable");
                published=rev;
            }catch(Exception|LinkageError e){
                // File is still available for explicit Root fallback. Do not spam Binder on every callback.
                lastAttempt=now+28000;
                android.util.Log.i("YToutiao","Scan provider unavailable: "+e.getClass().getSimpleName());
            }
        }catch(Exception|LinkageError e){android.util.Log.w("YToutiao","Scan checkpoint failed: "+e.getClass().getSimpleName());}
    }
}
