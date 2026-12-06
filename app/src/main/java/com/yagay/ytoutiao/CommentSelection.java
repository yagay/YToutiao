package com.yagay.ytoutiao;

import android.os.Looper;
import android.widget.TextView;
import java.util.*;
import java.util.function.*;
import java.lang.reflect.*;

/** Own only the selection settings applied by this module to native comment text views. */
final class CommentSelection {
    private final Predicate<String> enabled;private final BiConsumer<String,String> event;
    private final WeakHashMap<TextView,Baseline> owned=new WeakHashMap<>();
    private final Set<TextView> nativeReady=Collections.newSetFromMap(new WeakHashMap<>());
    private record Baseline(boolean selectable,Boolean richFlag,Field field,Method setter){}
    CommentSelection(Predicate<String> enabled,BiConsumer<String,String> event){this.enabled=enabled;this.event=event;}
    private boolean main(){return Looper.myLooper()==Looper.getMainLooper();}
    void beforeBind(TextView view){
        if(!main())return;
        // Restore module-owned state before the host rebinds a recycled row.
        release(view);
    }
    void bind(TextView view){
        if(!main())return;
        if(!enabled.test("read_comment_select")){release(view);return;}
        if(nativeReady.contains(view))return; // existing native long-press selection takes precedence
        if(owned.containsKey(view))return;
        try{
            Field field=null;Method setter=null;Boolean richFlag=null;
            for(Class<?> c=view.getClass();c!=null;c=c.getSuperclass()){
                if(!c.getName().equals("com.bytedance.article.common.ui.richtext.TTRichTextView"))continue;
                field=c.getDeclaredField("needSelectionText");
                if(field.getType()!=boolean.class)return;
                field.setAccessible(true);richFlag=field.getBoolean(view);
                setter=c.getMethod("setNeedSelectionText",boolean.class);break;
            }
            Baseline b=new Baseline(view.isTextSelectable(),richFlag,field,setter);
            owned.put(view,b);
            try{
                if(!b.selectable())view.setTextIsSelectable(true);
                if(Boolean.FALSE.equals(richFlag))setter.invoke(view,true);
                event.accept("comment:selection","native text binding");
            }catch(Exception|LinkageError e){release(view);throw e;}
        }catch(Exception|LinkageError e){event.accept("comment:selection-error",e.getClass().getSimpleName());}
    }
    void nativeInitialized(TextView view){
        if(!main())return;
        // The host has just installed its own listener/selection configuration.
        // Do not restore older state on top of the newly installed host configuration.
        owned.remove(view);nativeReady.add(view);
        event.accept("comment:native-selection","official service initialized");
    }
    void release(TextView view){
        if(!main())return;nativeReady.remove(view);
        Baseline b=owned.remove(view);if(b==null)return;
        try{
            if(!b.selectable()&&view.isTextSelectable())view.setTextIsSelectable(false);
            if(Boolean.FALSE.equals(b.richFlag())&&b.field()!=null&&b.field().getBoolean(view))b.setter().invoke(view,false);
        }catch(Exception|LinkageError e){event.accept("comment:restore-error",e.getClass().getSimpleName());}
    }
    void restoreDisabled(){if(!main()||enabled.test("read_comment_select"))return;for(TextView t:new ArrayList<>(owned.keySet()))if(t!=null)release(t);}
}
