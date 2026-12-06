package com.yagay.ytoutiao;
import java.io.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
final class RootLog {
    static String read(){return execute("logcat -d -t 3000 -s YToutiao:I '*:S'",256*1024);}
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
        Process p=null;ExecutorService worker=Executors.newSingleThreadExecutor();
        try{
            p=new ProcessBuilder("su","-c",command).redirectErrorStream(true).start();
            final Process proc=p;
            Future<String> output=worker.submit(()->{
                ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
                try(InputStream in=proc.getInputStream()){while((n=in.read(buf))!=-1){int room=limit-b.size();if(room>0)b.write(buf,0,Math.min(room,n));}}
                return new String(b.toByteArray(),StandardCharsets.UTF_8);
            });
            if(!p.waitFor(10,TimeUnit.SECONDS)){p.destroyForcibly();return "Root log request timed out";}
            String logs=output.get(2,TimeUnit.SECONDS);
            return p.exitValue()==0?logs:"Root log unavailable (exit "+p.exitValue()+")";
        }catch(Exception e){return "Root log unavailable: "+e.getClass().getSimpleName();}
        finally{if(p!=null&&p.isAlive())p.destroyForcibly();worker.shutdownNow();}
    }
}
