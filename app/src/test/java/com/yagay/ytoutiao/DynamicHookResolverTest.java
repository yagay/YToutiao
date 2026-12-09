package com.yagay.ytoutiao;
import org.junit.Test;
import java.lang.reflect.*;
import static org.junit.Assert.*;

public class DynamicHookResolverTest {
    static class Target{
        public boolean selected(){return true;}
        public boolean other(){return false;}
        public void bind(String value){}
        public void bind(Object value){}
    }
    static class Fields{String one;Integer count;}
    static class Ambiguous{String a;String b;}
    @Test public void exactNamedMethodWinsEvenWithSimilarOverloads()throws Exception{
        var c=new DynamicHookResolver.Contract(Target.class.getName(),"bind",void.class,new String[]{"java.lang.String"});
        assertEquals(Target.class.getDeclaredMethod("bind",String.class),DynamicHookResolver.reflect(c,Target.class));
    }
    @Test public void staticMethodIsNeverInstanceContract(){
        var c=new DynamicHookResolver.Contract(StaticTarget.class.getName(),"bind",void.class,new String[]{"java.lang.String"});
        assertThrows(NoSuchMethodException.class,()->DynamicHookResolver.reflect(c,StaticTarget.class));
    }
    static class StaticTarget{public static void bind(String value){}}
    @Test public void oldReferenceNamesAreNotWildcard(){
        var c=new DynamicHookResolver.Contract(Target.class.getName(),"bind",void.class,new String[]{"X.old"});
        assertThrows(NoSuchMethodException.class,()->DynamicHookResolver.reflect(c,Target.class));
    }
    @Test public void unknownBooleanGetterNeverGuessed(){
        var c=new DynamicHookResolver.Contract(Target.class.getName(),"missing",boolean.class,new String[0]);
        assertThrows(NoSuchMethodException.class,()->DynamicHookResolver.reflect(c,Target.class));
    }
    @Test public void uniqueTypedFieldOnly(){
        assertEquals("one",ReflectiveMembers.uniqueField(Fields.class,"java.lang.String").getName());
        assertNull(ReflectiveMembers.uniqueField(Ambiguous.class,"java.lang.String"));
        assertNull(ReflectiveMembers.uniqueField(Fields.class,"java.lang.Boolean"));
    }
    @Test public void playbackRolesHaveSeparateFieldEvidence(){
        String owner="com.bytedance.video.shortvideo.ShortVideoSettingsManager";
        var speed=DynamicHookResolver.callAnchor(new DynamicHookResolver.Contract(owner,"isVideoSpeedPlayEnable",boolean.class,new String[0]));
        var immerse=DynamicHookResolver.callAnchor(new DynamicHookResolver.Contract(owner,"isImmerseVideoSpeedPlayEnable",boolean.class,new String[0]));
        assertNotNull(speed);assertNotNull(immerse);assertEquals(speed.descriptor(),immerse.descriptor());assertNotEquals(speed.field(),immerse.field());
    }
}
