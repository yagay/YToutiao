package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
public class SettingsSchemaTest {
    @Test public void allKeysHaveExactlyOneOwner(){
        SettingsSchema.validate();
        assertEquals(Rules.FLAGS.length+Rules.TEXT_KEYS.size(),SettingsSchema.ITEMS.size());
        assertEquals(Rules.FLAGS.length+Rules.TEXT_KEYS.size()-3,SettingsSchema.visibleKeys().size());
        assertEquals(6,SettingsSchema.GROUPS.stream().filter(g->g.layout()==SettingsSchema.Layout.FOLD).count());
    }
    @Test public void normalPlaybackAndReadingNeverRequireAccordion(){
        assertTrue(SettingsSchema.GROUPS.stream().filter(g->g.page().equals("playback")||g.page().equals("reading")).noneMatch(g->g.layout()==SettingsSchema.Layout.FOLD));
        assertEquals("policy",SettingsSchema.ITEMS.stream().filter(i->i.key().equals("allow_empty")).findFirst().orElseThrow().group());
    }
}
