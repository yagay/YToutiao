package com.yagay.ytoutiao;
import android.content.pm.ApplicationInfo;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class ResolutionCache {
    private final Properties data=new Properties();
    private final File path;
    ResolutionCache(ApplicationInfo info){
        path=new File(info.dataDir,"code_cache/ytoutiao-methods-v1.properties");
        String stamp=stamp(info);
        try{
            if(path.isFile()&&path.length()<65536)try(InputStream in=new FileInputStream(path)){data.load(in);}
        }catch(Exception ignored){data.clear();}
        if(!stamp.equals(data.getProperty("apk"))){data.clear();data.setProperty("apk",stamp);}
    }
    private static String stamp(ApplicationInfo info){
        try{
            MessageDigest d=MessageDigest.getInstance("SHA-256");
            ArrayList<String> paths=new ArrayList<>();paths.add(info.sourceDir);if(info.splitSourceDirs!=null)Collections.addAll(paths,info.splitSourceDirs);
            Collections.sort(paths);
            for(String s:paths){File f=new File(s);d.update((s+":"+f.length()+":"+f.lastModified()+"\n").getBytes(StandardCharsets.UTF_8));}
            StringBuilder hex=new StringBuilder();for(byte b:d.digest())hex.append(String.format(Locale.ROOT,"%02x",b&255));return hex.toString();
        }catch(Exception ex){return UUID.randomUUID().toString();}
    }
    synchronized boolean contains(String key){return "1".equals(data.getProperty(key));}
    synchronized void remove(String key){data.remove(key);}
    synchronized void put(String key){
        data.setProperty(key,"1");try{
            File parent=path.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())return;
            File tmp=new File(parent,path.getName()+".tmp");try(OutputStream out=new FileOutputStream(tmp)){data.store(out,"YToutiao validated signatures");}
            try{Files.move(tmp.toPath(),path.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp.toPath(),path.toPath(),StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ignored){}
    }
}
