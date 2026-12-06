package com.yagay.ytoutiao;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class VerificationTest {
    @Test public void configSnapshotRequiresMasterAndKnownCard(){
        Rules.Config c=new Rules.Config(true,false,false,false,false,"","",false);
        Rules.Snapshot s=new Rules.Snapshot(c,Set.of("drama"),Set.of("123"),Set.of("keyword"),Set.of("writer"));
        assertTrue(s.matches(new Rules.Item(true,false,false,false,false,"","",Set.of("drama"),"")));
        assertTrue(s.matches(new Rules.Item(true,false,false,false,false,"","",Set.of(),"123")));
        assertTrue(s.matches(new Rules.Item(true,false,false,false,false,"KEYWORD","",Set.of(),"")));
        assertFalse(s.matches(new Rules.Item(false,true,true,true,true,"KEYWORD","writer",Set.of("drama"),"123")));
        Rules.Config off=new Rules.Config(false,true,true,true,true,"","",true);
        assertFalse(new Rules.Snapshot(off,Set.of("drama"),Set.of("123"),Set.of("keyword"),Set.of("writer")).matches(new Rules.Item(true,true,true,true,true,"keyword","writer",Set.of("drama"),"123")));
    }
    @Test public void malformedOneCardDoesNotCancelWholePage(){
        List<Integer> original=List.of(1,2,3);
        assertEquals(List.of(1,3),Rules.filtered(original,n->{if(n==1)throw new IllegalStateException();return n==2;},false));
        assertEquals(List.of(1,2,3),original);
    }
    @Test public void noFilterDoesNotCopyAndFullPageProtected(){
        List<Integer> original=List.of(1,2);
        assertSame(original,Rules.filtered(original,n->false,false));
        assertSame(original,Rules.filtered(original,n->true,false));
        assertTrue(Rules.filtered(original,n->true,true).isEmpty());
    }
    @Test public void protectFirstCurrentAndCoreTabs(){
        assertEquals(List.of("first","active","mine"),NavigationRules.tabs(List.of("first","shop","active","mine"),Set.of("first","shop","active","mine"),"active"));
    }
    @Test public void channelOrderPreservesCoreAndUnknown(){
        LinkedHashMap<String,Integer> map=new LinkedHashMap<>();
        for(String s:List.of("first","sport","recommend","tech","shop","local"))map.put(s,map.size());
        var next=NavigationRules.channels(map,Set.of("first","shop","recommend"),List.of("local","tech","ghost"));
        assertEquals(List.of("first","local","recommend","tech","sport"),new ArrayList<>(next.keySet()));
        assertEquals(6,map.size());assertEquals(map.get("local"),next.get("local"));
    }
    @Test public void finiteSpeedAndManualChoice(){
        assertEquals(0.5f,PlaybackPolicy.speed("0.5"),0f);
        assertEquals(3f,PlaybackPolicy.speed("3"),0f);
        assertTrue(Float.isNaN(PlaybackPolicy.speed("NaN")));
        assertTrue(Float.isNaN(PlaybackPolicy.speed("Infinity")));
        assertTrue(Float.isNaN(PlaybackPolicy.speed("0.49")));
        assertTrue(Float.isNaN(PlaybackPolicy.speed("3.1")));
        assertTrue(PlaybackPolicy.normalSpeed(1f));assertFalse(PlaybackPolicy.normalSpeed(1.5f));
    }
    @Test public void keywordNormalization(){assertEquals(Set.of("foo","bar"),Rules.folded(" FOO\nfoo\nBAR\n "));}
}
