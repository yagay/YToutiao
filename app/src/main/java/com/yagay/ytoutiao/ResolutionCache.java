package com.yagay.ytoutiao;
import android.content.pm.ApplicationInfo;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

final class ResolutionCache {
    private final Properties data=new Properties();
    private final File path;
    private final java.util.concurrent.ScheduledExecutorService writer=java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"YToutiao-cache");t.setDaemon(true);return t;});
    private java.util.concurrent.ScheduledFuture<?> pending;
    ResolutionCache(ApplicationInfo info){
        path=new File(info.dataDir,"code_cache/ytoutiao-methods-v2.properties");
        String stamp=stamp(info);
        try{if(path.isFile()&&path.length()<131072)try(InputStream in=new FileInputStream(path)){data.load(in);}}
        catch(Exception ignored){data.clear();}
        if(!stamp.equals(data.getProperty("apk"))){data.clear();data.setProperty("apk",stamp);}
    }
    private static String stamp(ApplicationInfo info){
        try{
            MessageDigest d=MessageDigest.getInstance("SHA-256");
            ArrayList<String> paths=new ArrayList<>();paths.add(info.sourceDir);if(info.splitSourceDirs!=null)Collections.addAll(paths,info.splitSourceDirs);
            Collections.sort(paths);
            for(String s:paths){
                File f=new File(s);d.update((s+":"+f.length()+":"+f.lastModified()+"\n").getBytes(StandardCharsets.UTF_8));
                try(ZipFile zip=new ZipFile(f)){
                    List<? extends ZipEntry> entries=Collections.list(zip.entries());
                    entries.sort(Comparator.comparing(ZipEntry::getName));
                    for(ZipEntry e:entries)if(e.getName().matches("classes[0-9]*\\.dex")||e.getName().equals("AndroidManifest.xml")||e.getName().equals("resources.arsc"))
                        d.update((e.getName()+":"+e.getSize()+":"+e.getCrc()+"\n").getBytes(StandardCharsets.UTF_8));
                }
            }
            StringBuilder hex=new StringBuilder();for(byte b:d.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));return hex.toString();
        }catch(Exception ex){return UUID.randomUUID().toString();}
    }
    synchronized boolean contains(String key){return "1".equals(data.getProperty(key));}
    synchronized String get(String key){return data.getProperty(key);}
    synchronized void remove(String key){if(data.remove(key)!=null)scheduleWrite();}
    synchronized void put(String key){put(key,"1");}
    synchronized void put(String key,String value){if(value.equals(data.getProperty(key)))return;data.setProperty(key,value);scheduleWrite();}
    private synchronized void scheduleWrite(){
        if(pending!=null)pending.cancel(false);
        pending=writer.schedule(this::persist,350,java.util.concurrent.TimeUnit.MILLISECONDS);
    }
    private synchronized void persist(){
        try{
            File parent=path.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())return;
            File tmp=new File(parent,path.getName()+".tmp");try(OutputStream out=new FileOutputStream(tmp)){data.store(out,"YToutiao validated signature mappings");}
            try{Files.move(tmp.toPath(),path.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException e){Files.move(tmp.toPath(),path.toPath(),StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ignored){}
    }
}
