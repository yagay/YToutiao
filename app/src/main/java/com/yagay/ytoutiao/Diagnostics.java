package com.yagay.ytoutiao;

import com.yagay.common.EvidenceLedger;
import com.yagay.common.EvidenceStage;
import com.yagay.common.EventJournal;
import com.yagay.hook.HookRepairEngine;
import java.util.*;
import java.util.function.Predicate;

/** Process-local, bounded diagnostic state; no host content, URLs or user-entered rules. */
final class Diagnostics {
    static final int ROUTE_LIMIT=256;
    private static final class RouteState{
        String phase="DECLARED",contract="",reason="";
        long calls,finished,errors,changes,isolated,totalNs,maxNs,samples,registered;
        long last;
    }
    private final LinkedHashMap<String,RouteState> routes=new LinkedHashMap<>();
    private EvidenceLedger<EvidenceStage> ledger=new EvidenceLedger<>(768);
    private EventJournal journal=new EventJournal(256);
    private final LinkedHashMap<String,Long> effects=new LinkedHashMap<>();
    private long dropped,started=System.currentTimeMillis();
    private String session=UUID.randomUUID().toString(),lastCallback="none";
    private RouteState route(String id){
        RouteState r=routes.get(id);if(r!=null)return r;
        if(routes.size()>=ROUTE_LIMIT){dropped++;return null;}
        r=new RouteState();routes.put(id,r);return r;
    }
    private void note(String id,EvidenceStage stage,String detail,long count){
        List<String> features=DiagnosticCatalog.features(id);
        if(features.isEmpty())ledger.record(id,"internal",stage,detail,count);
        else for(String feature:features)ledger.record(id,feature,stage,detail,count);
    }
    synchronized void declared(String id,String contract){
        RouteState r=route(id);if(r==null)return;r.contract=EvidenceLedger.clean(contract,500);
        r.phase="DISCOVERY";note(id,EvidenceStage.DISCOVERY,"declared",1);
    }
    synchronized void registered(String id,String contract,boolean repair){
        RouteState r=route(id);if(r==null)return;r.registered++;r.phase=repair?"REPAIRED_REGISTERED":"REGISTERED";r.contract=EvidenceLedger.clean(contract,500);r.reason="";
        note(id,repair?EvidenceStage.RECOVERED:EvidenceStage.REGISTERED,"physical registration",1);journal.append(id+" "+r.phase);
    }
    static String reason(Throwable t){
        Throwable cause=t;for(int i=0;i<5&&cause.getCause()!=null&&cause.getCause()!=cause;i++)cause=cause.getCause();
        String detail=cause.getClass().getSimpleName();
        // Only resolution exceptions emitted by module code may include candidate count.
        if(cause instanceof NoSuchMethodException){
            String m=cause.getMessage();if(m!=null&&m.matches("[A-Za-z0-9_.$ :#(),;=\\[\\]-]{1,240}"))detail+=" "+m;
        }
        return detail;
    }
    synchronized void missing(String id,Throwable t){
        RouteState r=route(id);if(r==null)return;r.phase="MISSING";r.reason=reason(t);note(id,EvidenceStage.MISSING,r.reason,1);journal.append(id+" MISSING "+r.reason);
    }
    synchronized void begin(String id){RouteState r=route(id);if(r==null)return;r.calls++;r.last=System.currentTimeMillis();lastCallback=id+" begin "+r.last;}
    synchronized void finish(String id,long nanos,boolean change,boolean timed){
        RouteState r=route(id);if(r==null)return;r.finished++;if(change)r.changes++;
        if(timed){r.samples++;r.totalNs+=Math.max(0,nanos);r.maxNs=Math.max(r.maxNs,nanos);}
        lastCallback=id+" finished "+System.currentTimeMillis();
        if(change&&DiagnosticCatalog.features(id).size()==1)effect(DiagnosticCatalog.features(id).get(0),"return/argument change",1);
    }
    synchronized void error(String id,Throwable e,boolean isolated){
        RouteState r=route(id);if(r==null)return;r.errors++;r.reason=reason(e);
        if(isolated){r.isolated++;r.phase="ISOLATED";}
        note(id,isolated?EvidenceStage.ISOLATED:EvidenceStage.ERROR,r.reason,1);journal.append(id+" "+r.phase+" "+r.reason);
    }
    synchronized void repair(String message){journal.append("repair "+message);}
    synchronized void syncRegistry(List<HookRepairEngine.Snapshot> snapshots){
        for(var snapshot:snapshots){
            RouteState r=routes.get(snapshot.key());if(r==null)continue;
            // A registered route may already have failed or been released since last callback.
            switch(snapshot.phase()){
                case ISOLATED,REPAIR_QUEUED,REPAIRING,SCHEDULE_FAILED,RELEASE_FAILED,REPAIR_FAILED,INSTALL_FAILED,RELEASED -> r.phase=snapshot.phase().name();
                default -> { }
            }
        }
    }
    synchronized void effect(String key,String detail,long count){
        if(count<=0)return;effects.merge(key,count,Long::sum);ledger.record("effect",key,EvidenceStage.APPLIED,detail,count);
    }
    synchronized void observe(String key,String detail,long count){
        if(count<=0)return;ledger.record("observation",key,EvidenceStage.MATCHED,detail,count);
    }
    synchronized void event(String id,String detail,int count){
        if(count==1||count%100==0||id.endsWith("error"))journal.append(id+" "+EvidenceLedger.clean(detail,160)+" count="+count);
        String feature=null;
        if(id.equals("detail:hidden"))feature="article_ads";
        else if(id.equals("splash:hide"))feature="splash_ads";
        else if(id.equals("reading:selectable")||id.equals("article-web:style"))feature="read_select";
        else if(id.equals("comment:selection"))feature="read_comment_select";
        else if(id.equals("search-web:matched"))feature="search_web_ads";
        else if(id.equals("video:speed-applied"))feature="default_speed_enabled";
        else if(id.equals("video-related:blocked"))feature="video_related_ads";
        else if(id.endsWith(":hidden")&&DiagnosticCatalog.features(id).size()==1)feature=DiagnosticCatalog.features(id).get(0);
        if(feature!=null)effect(feature,"explicit module operation "+id,1);
        if(id.endsWith("error"))note(id,EvidenceStage.ERROR,EvidenceLedger.clean(detail,100),1);
    }
    synchronized void clear(){
        // Preserve known route bindings; discard all per-test runtime evidence.
        ledger=new EvidenceLedger<>(768);journal=new EventJournal(256);effects.clear();dropped=0;started=System.currentTimeMillis();session=UUID.randomUUID().toString();lastCallback="none";
        for(RouteState r:routes.values()){r.calls=0;r.finished=0;r.errors=0;r.changes=0;r.totalNs=0;r.maxNs=0;r.samples=0;r.last=0;}
    }
    synchronized String report(Predicate<String> flag,String epoch,String registry,String dispatch){
        StringBuilder out=new StringBuilder("YToutiao structured diagnostics v1\nepoch="+epoch+"\nsession="+session+"\nstarted="+started+"\ncheckpoint="+System.currentTimeMillis()+"\nlast_callback="+lastCallback+"\n");
        out.append("Note: module changes are not proof of visible effect; route callbacks and host actions differ. Timing excludes original host method.\n[features]\n");
        for(String key:Rules.FLAGS){
            long registered=0,missing=0,hits=0,errors=0,isolated=0;
            for(var e:routes.entrySet())if(DiagnosticCatalog.features(e.getKey()).contains(key)){
                RouteState r=e.getValue();
                if(r.registered>0&&Set.of("REGISTERED","REPAIRED_REGISTERED","ISOLATED","REPAIR_QUEUED","REPAIRING").contains(r.phase))registered++;
                if(Set.of("MISSING","INSTALL_FAILED","REPAIR_FAILED","RELEASE_FAILED","SCHEDULE_FAILED","RELEASED").contains(r.phase))missing++;
                hits+=r.calls;errors+=r.errors;
                if(Set.of("ISOLATED","REPAIR_QUEUED","REPAIRING","RELEASE_FAILED","REPAIR_FAILED","SCHEDULE_FAILED").contains(r.phase))isolated++;
            }
            long evidence=effects.getOrDefault(key,0L);
            out.append(key).append('\t').append(DiagnosticCatalog.state(flag.test(key),flag.test("enabled"),DiagnosticCatalog.POLICIES.contains(key),registered,missing,hits,evidence,errors,isolated))
            .append("\tregistered=").append(registered).append("\tmissing=").append(missing).append("\tcallbacks=").append(hits).append("\tchange_evidence=").append(evidence).append("\terrors=").append(errors).append("\tisolated=").append(isolated).append('\n');
        }
        out.append("[routes]\n");
        for(var e:routes.entrySet()){
            RouteState r=e.getValue();out.append(e.getKey()).append('\t').append(r.phase).append("\tcalls=").append(r.calls).append("\tcompleted=").append(r.finished)
            .append("\tchanges=").append(r.changes).append("\terrors=").append(r.errors).append("\ttiming_samples=").append(r.samples)
            .append("\tavg_us=").append(r.samples==0?0:r.totalNs/r.samples/1000).append("\tmax_us=").append(r.maxNs/1000)
            .append("\tlast=").append(r.last).append("\tcontract=").append(r.contract).append("\treason=").append(r.reason).append('\n');
        }
        out.append("[evidence]\n");
        for(var e:ledger.snapshot())out.append(e.getFeature()).append('\t').append(e.getRoute()).append('\t').append(e.getStage()).append('\t').append(e.getCount()).append('\t').append(e.getDetail()).append('\n');
        out.append("dropped_routes=").append(dropped).append(" dropped_evidence=").append(ledger.droppedCount()).append("\n[repair_registry]\n").append(registry).append(dispatch);
        out.append("\n[journal]\n").append(journal.snapshot()).append('\n');return out.toString();
    }
}
