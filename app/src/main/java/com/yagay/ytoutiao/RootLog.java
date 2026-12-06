package com.yagay.ytoutiao;
import java.io.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
final class RootLog {
    static String read(){
        Process p=null;ExecutorService worker=Executors.newSingleThreadExecutor();
        try{
            p=new ProcessBuilder("su","-c","logcat -d -t 3000 -s YToutiao:I '*:S'").redirectErrorStream(true).start();
            final Process proc=p;
            Future<String> output=worker.submit(()->{
                ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[4096];int n;
                try(InputStream in=proc.getInputStream()){while((n=in.read(buf))!=-1){int room=256*1024-b.size();if(room>0)b.write(buf,0,Math.min(room,n));}}
                return new String(b.toByteArray(),StandardCharsets.UTF_8);
            });
            if(!p.waitFor(10,TimeUnit.SECONDS)){p.destroyForcibly();return "Root log request timed out";}
            String logs=output.get(2,TimeUnit.SECONDS);
            return p.exitValue()==0?logs:"Root log unavailable (exit "+p.exitValue()+")";
        }catch(Exception e){return "Root log unavailable: "+e.getClass().getSimpleName();}
        finally{if(p!=null&&p.isAlive())p.destroyForcibly();worker.shutdownNow();}
    }
}
