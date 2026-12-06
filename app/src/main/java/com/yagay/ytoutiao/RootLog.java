package com.yagay.ytoutiao;
import java.io.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
final class RootLog {
    static String read(){
        var result=com.yagay.hook.CommonRootCommand.run("logcat -d -t 3000 -s YToutiao:I '*:S'",12,256*1024,true);
        return result.ok()?com.yagay.hook.CommonDiagnosticText.redact(result.output()):"Root log unavailable ("+result.status()+")";
    }
    static String snapshot(String dataDir,String file,String epoch){
        if(dataDir==null||!dataDir.matches("/data/(?:data|user/[0-9]+|user_de/[0-9]+)/com\\.ss\\.android\\.article\\.news")||!java.util.Set.of("current.txt","previous.txt").contains(file))
            return "Host diagnostic path unavailable";
        String path=dataDir+"/files/"+DiagnosticStore.DIRECTORY+"/"+file;
        String result=execute("cat "+path,DiagnosticStore.LIMIT);
        if(result.startsWith("Root log "))return result;
        if(!result.startsWith("YToutiao structured diagnostics v1\nepoch="+epoch+"\n"))
            return "No diagnostic snapshot for the current test epoch. Open host and reproduce after clearing.\n";
        return result;
    }
    static String scan(String dataDir){
        if(dataDir==null||!dataDir.matches("/data/(?:data|user/[0-9]+|user_de/[0-9]+)/com\\.ss\\.android\\.article\\.news"))return "";
        return execute("cat "+dataDir+"/files/"+ScanTransport.FILE,ScanTransport.LIMIT);
    }
    private static String execute(String command,int limit){
        var result=com.yagay.hook.CommonRootCommand.run(command,12,limit,false);
        if(!result.ok())return "Root log unavailable ("+result.status()+", exit "+result.exitCode()+")";
        if(result.truncated())return "Root log unavailable (capture exceeds limit)";
        return result.output();
    }
}
