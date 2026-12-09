package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
public class RuntimeEvidenceTest {
    private String report(long stamp,String state,String epoch,boolean complete){
        StringBuilder out=new StringBuilder("YToutiao structured diagnostics v1\nepoch="+epoch+"\ncheckpoint="+stamp+"\n[features]\n");
        int n=0;for(String key:Rules.FLAGS){
            if(!complete&&n++==0)continue;
            out.append(key).append('\t').append(state)
                .append("\tregistered=1\tmissing=0\tcallbacks=2\tchange_evidence=0\terrors=0\tisolated=0\n");
        }
        return out.append("[routes]\nprivate route data must not be copied").toString();
    }
    @Test public void usesActualCheckpointAndCompleteAllowlist(){
        long stamp=System.currentTimeMillis()-10000;
        var next=RuntimeEvidence.create(report(stamp,"REGISTERED_NOT_TRIGGERED","initial",true),new long[]{17695,123});
        assertNotNull(next);assertEquals(stamp,next.time());assertEquals(Rules.FLAGS.length,next.rows().size());
        assertEquals(17695,next.version());assertEquals(123,next.hostUpdate());
        assertNull(RuntimeEvidence.create(report(stamp,"UNKNOWN_STATE","initial",true),new long[]{1,2}));
        assertNull(RuntimeEvidence.create(report(stamp,"DISABLED","initial",false),new long[]{1,2}));
        assertNull(RuntimeEvidence.create(report(stamp,"DISABLED","bad epoch",true),new long[]{1,2}));
        assertNull(RuntimeEvidence.create(report(System.currentTimeMillis()+600000,"DISABLED","initial",true),new long[]{1,2}));
    }
    @Test public void onlyAllowlistedRouteCountersCrossProvider(){
        var next=RuntimeEvidence.create(report(System.currentTimeMillis(),"DISABLED","initial",true)
            +"\n[chatroom-trace]\ncontainer_calls=3\nverified_carousel_removal=1\nheader_match=0\nunknown_private=9\ncount_error=-1\n",
            new long[]{17695,123});
        assertNotNull(next);
        assertEquals(java.util.Map.of("container_calls",3L,"verified_carousel_removal",1L,"header_match",0L),next.chatroomTrace());
    }
}
