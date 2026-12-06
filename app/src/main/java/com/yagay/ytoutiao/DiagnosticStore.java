package com.yagay.ytoutiao;
import android.content.pm.ApplicationInfo;
import android.util.Log;
import java.io.File;
import java.util.function.Supplier;
import com.yagay.common.CommonDiagnosticCheckpoint;
final class DiagnosticStore {
    static final String DIRECTORY="ytoutiao-diagnostics";
    static final int LIMIT=512*1024;
    private final CommonDiagnosticCheckpoint checkpoint;
    DiagnosticStore(ApplicationInfo info,Supplier<String> snapshot){
        checkpoint=new CommonDiagnosticCheckpoint(new File(new File(info.dataDir,"files"),DIRECTORY),LIMIT,5,snapshot,s->Log.w("YToutiao","Diagnostic "+s));
    }
    void start(){checkpoint.start();}
    void checkpoint(){checkpoint.checkpoint();}
    void clearPrevious(){checkpoint.clearPrevious();}
}
