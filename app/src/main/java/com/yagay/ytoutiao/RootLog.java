package com.yagay.ytoutiao;
import java.io.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
final class RootLog {
    static String read(){
        var result=com.yagay.hook.CommonRootCommand.run("logcat -d -t 3000 -s YToutiao:I '*:S'",12,256*1024,true);
        if(!result.ok())return failure(result);
        if(result.output().isBlank())return "Root logcat succeeded but contains no YToutiao tag entries. Check LSPosed module logs and scope.\n";
        return com.yagay.hook.CommonDiagnosticText.redact(result.output());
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
    private static String failure(com.yagay.hook.CommonRootCommand.Result r){
        // Classify stderr without including arbitrary root output or filesystem details.
        String s=r.output().toLowerCase(java.util.Locale.ROOT);
        String cause=s.contains("no such file")?"snapshot file missing":
            s.contains("permission denied")||s.contains("not allowed")?"permission denied":
            s.contains("not found")?"command unavailable":"cause not reported";
        return "Root log unavailable ("+r.status()+", exit "+r.exitCode()+", "+cause+")\n";
    }
    static String probe(){
        var r=com.yagay.hook.CommonRootCommand.run("id -u",10,128,false);
        if(!r.ok())return failure(r);
        return r.output().trim().equals("0")?"Root UID 0 confirmed\n":"Root UID 0 not confirmed\n";
    }
    private static String execute(String command,int limit){
        var result=com.yagay.hook.CommonRootCommand.run(command,12,limit,false);
        if(!result.ok())return failure(result);
        if(result.truncated())return "Root log unavailable (capture exceeds limit)";
        return result.output();
    }
}
