package com.yagay.ytoutiao;
import com.yagay.common.*;
import com.yagay.hook.CommonFeatureDiagnostics;
import java.util.*;

/** Host-only catalog mapping; the state machine, timing, reporting and repair reconciliation live in YCommon. */
final class Diagnostics extends CommonFeatureDiagnostics {
    Diagnostics(){super("YToutiao structured diagnostics v1","enabled",Arrays.asList(Rules.FLAGS),DiagnosticCatalog.POLICIES,DiagnosticCatalog::features,DiagnosticCatalog::effectFeature,new Port());}
    private static final class Port implements EvidencePort {
        private EvidenceLedger<EvidenceStage> ledger=new EvidenceLedger<>(768);
        private EventJournal journal=new EventJournal(256);
        public void record(String route,String feature,Stage stage,String detail,long count){ledger.record(route,feature,EvidenceStage.valueOf(stage.name()),detail,count);}
        public void append(String message){journal.append(message);}
        public String evidence(){StringBuilder out=new StringBuilder();for(var e:ledger.snapshot())out.append(e.getFeature()).append('\t').append(e.getRoute()).append('\t').append(e.getStage()).append('\t').append(e.getCount()).append('\t').append(e.getDetail()).append('\n');return out.toString();}
        public String journal(){return journal.snapshot();}
        public long dropped(){return ledger.droppedCount();}
        public void clear(){ledger=new EvidenceLedger<>(768);journal=new EventJournal(256);}
    }
}
