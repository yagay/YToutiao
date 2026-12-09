package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
public class HomeGptCleanupTest {
    @Test public void independentOptInAndDiagnostics(){
        String key=HomeGptCleanup.KEY;
        assertTrue(java.util.Arrays.asList(Rules.FLAGS).contains(key));
        assertTrue(SettingsSchema.CLEANUP.contains(key));
        assertTrue(SettingsSchema.visibleKeys().contains(key));
        assertTrue(ExtraCleanupCatalog.KEYS.contains(key));
        assertFalse(Rules.defaultFlag(key));
        assertEquals(java.util.List.of(key),DiagnosticCatalog.features(key+":init"));
        assertEquals(java.util.List.of(key),DiagnosticCatalog.features(key+":legacy:showGPTEntrance"));
        assertNotEquals(HomeLuckyCatCleanup.KEY,key);
        assertNull(HomeGptCleanup.refactored(new Object(),null));
        assertNull(HomeGptCleanup.fromBar(null));
        assertNull(HomeGptCleanup.legacy(new Object()));
    }
}
