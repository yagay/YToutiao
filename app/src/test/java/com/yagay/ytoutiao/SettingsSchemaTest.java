package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
public class SettingsSchemaTest {
    @Test public void allKeysHaveExactlyOneOwner(){
        SettingsSchema.validate();
        assertEquals(Rules.FLAGS.length+Rules.TEXT_KEYS.size(),SettingsSchema.ITEMS.size());
        assertEquals(Rules.FLAGS.length+Rules.TEXT_KEYS.size()-3,SettingsSchema.visibleKeys().size());
        assertEquals(14,SettingsSchema.GROUPS.stream().filter(g->g.layout()==SettingsSchema.Layout.FOLD).count());
    }
    @Test public void normalPlaybackAndReadingNeverRequireAccordion(){
        assertTrue(SettingsSchema.GROUPS.stream().filter(g->g.page().equals("playback")||g.page().equals("reading")).noneMatch(g->g.layout()==SettingsSchema.Layout.FOLD));
        assertEquals("policy",SettingsSchema.ITEMS.stream().filter(i->i.key().equals("allow_empty")).findFirst().orElseThrow().group());
    }
    @Test public void countAndBatchPolicyAreSeparate(){
        assertTrue(SettingsSchema.countedCleanup().containsAll(SettingsSchema.CLEANUP));
        assertTrue(SettingsSchema.checkboxKeys().contains("settings_account"));
        assertFalse(SettingsSchema.CLEANUP.contains("settings_account"));
        assertFalse(SettingsSchema.countedCleanup().contains("ads_master"));
        assertFalse(SettingsSchema.countedCleanup().contains("enabled"));
        assertFalse(SettingsSchema.countedCleanup().contains("channel_sort"));
        assertEquals(SettingsSchema.countedCleanup().size(),new java.util.HashSet<>(SettingsSchema.countedCleanup()).size());
        assertEquals("videoCleanup",SettingsSchema.ITEMS.stream().filter(i->i.key().equals("video_related_live")).findFirst().orElseThrow().group());
    }
    @Test public void commonPresentationSeparatesFavoritesFromCleanupLists(){
        var p=com.yagay.xhongguo.ui.CommonCatalogPresentation.INSTANCE;
        assertTrue(p.checkbox(true,true,false,false));
        assertFalse(p.checkbox(true,true,true,false));
        assertFalse(p.checkbox(true,true,false,true));
        assertFalse(p.checkbox(true,false,false,false));
        assertEquals("说明",p.detail(false,true,"","说明","",""));
        assertEquals("",p.detail(true,false,"说明","详情","",""));
        assertEquals("未连接",p.detail(true,false,"说明","详情","未连接",""));
        assertEquals("tune",p.icon("settings"));
        assertEquals("filter",p.icon("list-filter"));
        assertEquals("shield",p.icon("shield"));
    }
}
