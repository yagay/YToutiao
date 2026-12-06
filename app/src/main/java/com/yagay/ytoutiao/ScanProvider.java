package com.yagay.ytoutiao;

import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;

/** Write-only endpoint. Binder caller must be the installed official host UID in this user. */
public final class ScanProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    @Override public Bundle call(String method,String arg,Bundle extras){
        Context c=getContext();Bundle result=new Bundle();result.putBoolean("accepted",false);
        if(c==null||!("publish".equals(method)||"publishEvidence".equals(method))||extras==null)throw new SecurityException("unsupported operation");
        final int caller=Binder.getCallingUid();
        try{
            PackageManager pm=c.getPackageManager();
            int expected=pm.getApplicationInfo(ScanTransport.HOST,0).uid;
            String[] packages=pm.getPackagesForUid(caller);
            if(caller!=expected||packages==null||packages.length!=1||!ScanTransport.HOST.equals(packages[0]))throw new SecurityException("host UID required");
            String text=extras.getString("snapshot");
            if("publishEvidence".equals(method)){
                var next=RuntimeEvidence.decode(text,ScanTransport.identity(c));
                synchronized(ScanProvider.class){
                    try{var old=RuntimeEvidence.read(c);if(old.time()>next.time())return result;}catch(Exception ignored){}
                    RuntimeEvidence.write(c,next);
                }
                result.putBoolean("accepted",true);
                c.getContentResolver().notifyChange(Uri.parse("content://"+ScanTransport.AUTHORITY+"/evidence"),null);
                return result;
            }
            ScanTransport.Snapshot next=ScanTransport.decode(text,ScanTransport.identity(c));
            synchronized(ScanProvider.class){
                try{
                    var old=ScanTransport.decode(ScanTransport.read(ScanTransport.file(c)),ScanTransport.identity(c));
                    if(old.time()>next.time())return result;
                }catch(java.io.IOException|org.json.JSONException ignored){}
                ScanTransport.write(ScanTransport.file(c),text);
            }
            result.putBoolean("accepted",true);
        }catch(SecurityException e){throw e;}catch(Exception ignored){}
        return result;
    }
    @Override public Cursor query(Uri u,String[] p,String s,String[] a,String o){throw new SecurityException();}
    @Override public String getType(Uri u){return null;}
    @Override public Uri insert(Uri u,ContentValues v){throw new SecurityException();}
    @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new SecurityException();}
    @Override public int delete(Uri u,String s,String[] a){throw new SecurityException();}
}
