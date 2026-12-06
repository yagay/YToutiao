package com.yagay.ytoutiao;

import android.content.pm.ApplicationInfo;
import android.util.AtomicFile;
import android.util.Log;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.function.Supplier;

/** Only the official host process writes here. Root is optional and used only on export. */
final class DiagnosticStore {
    static final String DIRECTORY="ytoutiao-diagnostics";
    static final int LIMIT=512*1024;
    private final File dir;
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"YToutiao-diagnostics");t.setDaemon(true);return t;});
    private final Supplier<String> snapshot;
    DiagnosticStore(ApplicationInfo info,Supplier<String> snapshot){
        this.dir=new File(new File(info.dataDir,"files"),DIRECTORY);this.snapshot=snapshot;
    }
    void start(){
        worker.execute(()->{
            try{
                if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("diagnostic directory");
                File current=new File(dir,"current.txt"),previous=new File(dir,"previous.txt");
                if(current.isFile()&&current.length()<=LIMIT){
                    byte[] old=java.nio.file.Files.readAllBytes(current.toPath());write(previous,old);
                }
            }catch(Exception e){Log.w("YToutiao","Diagnostic rotation failed: "+e.getClass().getSimpleName());}
            save();
        });
        worker.scheduleWithFixedDelay(this::save,5,5,TimeUnit.SECONDS);
    }
    void checkpoint(){worker.execute(this::save);}
    void clearPrevious(){worker.execute(()->{new AtomicFile(new File(dir,"previous.txt")).delete();save();});}
    private void save(){
        try{
            if(!dir.isDirectory()&&!dir.mkdirs())return;
            byte[] bytes=snapshot.get().getBytes(StandardCharsets.UTF_8);
            if(bytes.length>LIMIT)bytes=java.util.Arrays.copyOf(bytes,LIMIT);
            write(new File(dir,"current.txt"),bytes);
        }catch(Exception|LinkageError e){Log.w("YToutiao","Diagnostic checkpoint failed: "+e.getClass().getSimpleName());}
    }
    private static void write(File file,byte[] bytes)throws IOException{
        AtomicFile atomic=new AtomicFile(file);FileOutputStream out=null;
        try{out=atomic.startWrite();out.write(bytes);atomic.finishWrite(out);}
        catch(IOException|RuntimeException e){if(out!=null)atomic.failWrite(out);throw e;}
    }
}
