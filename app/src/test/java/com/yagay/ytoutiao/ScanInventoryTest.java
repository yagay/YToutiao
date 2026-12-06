package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class ScanInventoryTest {
    @Test public void historicalHiddenRemainsRecoverable(){
        ScanInventory i=new ScanInventory();
        i.list("tabs",List.of(new ScanInventory.Entry("home","首页",true,false),new ScanInventory.Entry("video","视频",false,false)),Set.of());
        i.list("tabs",List.of(new ScanInventory.Entry("home","首页",true,false)),Set.of("video"));
        assertEquals(2,i.entries("tabs").size());assertTrue(i.entries("tabs").get(1).historical());
        i.list("tabs",List.of(new ScanInventory.Entry("home","首页",true,false)),Set.of());assertEquals(1,i.entries("tabs").size());
    }
    @Test public void titleOnlyUpdatesKnownIdentity(){
        ScanInventory i=new ScanInventory();i.title("tabs","unknown","x");assertTrue(i.entries("tabs").isEmpty());
        i.list("tabs",List.of(new ScanInventory.Entry("home","",true,false)),Set.of());i.title("tabs","home","首页");
        assertEquals("首页",i.entries("tabs").get(0).title());
    }
    @Test public void unknownContentNeverBecomesPositiveRole(){
        ScanInventory i=new ScanInventory();i.model("a.B",new Rules.Item(false,true,true,true,true,"private","private",Set.of("drama"),"123"));
        assertEquals(Set.of("unknown"),i.models().get(0).roles());assertFalse(i.models().toString().contains("private"));
    }
    @Test public void restoreHiddenEntriesAfterEarlyObservation(){
        ScanInventory i=new ScanInventory();
        i.list("tabs",List.of(new ScanInventory.Entry("home","首页",true,false)),Set.of("video"));
        i.restore(List.of(new ScanInventory.Entry("video","视频",false,false)),List.of(),Set.of("video"),Set.of());
        assertEquals(2,i.entries("tabs").size());assertTrue(i.entries("tabs").get(1).historical());
    }
    @Test public void earlyNativeTitleIsBoundOnlyWhenIdAppears(){
        ScanInventory i=new ScanInventory();i.title("tabs","video","视频");
        assertTrue(i.entries("tabs").isEmpty());
        i.list("tabs",List.of(new ScanInventory.Entry("video","",false,false)),Set.of());
        assertEquals("视频",i.entries("tabs").get(0).title());
    }
    @Test public void nativeOrderChangesEvenWhenIdsAndTitlesAreUnchanged(){
        ScanInventory i=new ScanInventory();
        var a=new ScanInventory.Entry("a","A",false,false);var b=new ScanInventory.Entry("b","B",false,false);
        i.list("channels",List.of(a,b),Set.of());i.list("channels",List.of(b,a),Set.of());
        assertEquals(List.of(b,a),i.entries("channels"));
    }
    @Test public void inventoryDiagnosticsDoNotContainNavigationLabels(){
        ScanInventory i=new ScanInventory();
        i.list("tabs",List.of(new ScanInventory.Entry("a","PrivateLabel",false,false)),Set.of());
        i.observed("search_web_ads",3);
        assertFalse(i.diagnosticReport().contains("PrivateLabel"));assertTrue(i.diagnosticReport().contains("search_web_ads observations=3"));
    }
    @Test public void invalidListDoesNotEraseKnownCatalog(){
        ScanInventory i=new ScanInventory();i.list("channels",List.of(new ScanInventory.Entry("recommend","推荐",true,false)),Set.of());
        i.list("channels",List.of(new ScanInventory.Entry("bad id","",false,false)),Set.of());assertEquals("recommend",i.entries("channels").get(0).id());
    }
}
