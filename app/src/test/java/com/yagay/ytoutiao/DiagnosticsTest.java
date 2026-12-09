package com.yagay.ytoutiao;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class DiagnosticsTest {
    @Test public void everyNonPolicyFlagHasRoute(){
        Set<String> covered=new HashSet<>(DiagnosticCatalog.POLICIES);
        for(String route:List.of("scan:context","mine:shortcut-section:"+MineShortcutCleanup.BLOCK,"mine:shortcut-section:"+MineShortcutCleanup.COIN,"mine:chatroom-wrapper","feed:main","mine_mall:bind","mine_coin:bind","mine_banner:bind","mine_brand:bind","mine_carousel:bind","mine_ai:bind","mine_audio:bind","mine_live:bind","mine_playlet:bind","article_related:bind","video_related_live:bind","video-related:gate","detail:traditional","splash","search-web:draw","search:banner","ads:feed-autoplay","search:autoplay","tabs","channels","article-web:kmp-load:loadUrl","comment:bind","media:system-connect","background:user-setting","background:native-pause-option","window:all-pages","gesture:half-progress","gesture:long-speed","video:prepare-speed","video:auto-next"))
            covered.addAll(DiagnosticCatalog.features(route));
        for(String key:ExtraCleanupCatalog.KEYS)covered.addAll(DiagnosticCatalog.features(key+":verified-contract"));
        covered.addAll(DiagnosticCatalog.features("extra:popup-gate"));
        assertEquals(Set.of(Rules.FLAGS),covered);
    }
    @Test public void pageCleanupRoutesCoverEveryPageFlag(){
        Set<String> expected=new HashSet<>(PageCleanupRules.MINE_KEYS);
        expected.addAll(PageCleanupRules.SETTINGS_KEYS);
        assertEquals(expected,new HashSet<>(DiagnosticCatalog.features("scan:context")));
        Set<String> shortcutAllowed=new HashSet<>(expected);shortcutAllowed.add("mine_banner");
        assertTrue(shortcutAllowed.containsAll(DiagnosticCatalog.features("mine:shortcut-section:"+MineShortcutCleanup.BLOCK)));
        assertTrue(DiagnosticCatalog.features("mine:shortcut-section:"+MineShortcutCleanup.BLOCK).contains("mine_orders"));
        for(String key:expected)assertEquals(key,DiagnosticCatalog.effectFeature(key+":hidden"));
    }
    @Test public void statesDoNotConfuseHookWithEffect(){
        assertEquals("REGISTERED_NOT_TRIGGERED",DiagnosticCatalog.state(true,true,false,1,0,0,0,0,0));
        assertEquals("TRIGGERED_NO_CHANGE_EVIDENCE",DiagnosticCatalog.state(true,true,false,1,0,10,0,0,0));
        assertEquals("MODULE_CHANGE_RECORDED",DiagnosticCatalog.state(true,true,false,1,0,10,1,0,0));
        assertEquals("MASTER_DISABLED",DiagnosticCatalog.state(true,false,false,1,0,10,1,0,0));
        assertEquals("ISOLATED",DiagnosticCatalog.state(true,true,false,1,0,10,0,3,1));
    }
    @Test public void feedEvidenceIndependent(){
        var cfg=new Rules.Config(true,true,false,false,false,"x","",false);
        var snap=new Rules.Snapshot(cfg,Set.of("drama"),Set.of("123"),Set.of("x"),Set.of());
        assertEquals(Set.of("feed_ads","drama","author_ids_enabled","keywords_enabled"),snap.matchKeys(new Rules.Item(true,true,false,false,false,"X","",Set.of("drama"),"123")));
        assertTrue(snap.matchKeys(new Rules.Item(false,true,false,false,false,"X","",Set.of("drama"),"123")).isEmpty());
    }
    @Test public void resetPreservesRegistrationButClearsEvidence(){
        Diagnostics d=new Diagnostics();d.declared("splash","contract");d.registered("splash","contract",false);d.begin("splash");d.finish("splash",1000,true,true);
        assertTrue(d.report(k->true,"a","","").contains("splash_ads\tMODULE_CHANGE_RECORDED"));
        d.clear();
        assertTrue(d.report(k->true,"b","","").contains("splash_ads\tREGISTERED_NOT_TRIGGERED"));
    }
}
