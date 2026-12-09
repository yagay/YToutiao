package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
public class HomeLuckyCatCleanupTest {
    @Test public void rewardRoutesReuseExistingPromotionFlag(){
        assertEquals("home_promotion",HomeLuckyCatCleanup.KEY);
        assertTrue(SettingsSchema.CLEANUP.contains(HomeLuckyCatCleanup.KEY));
        assertEquals(java.util.List.of(HomeLuckyCatCleanup.KEY),DiagnosticCatalog.features("home_promotion:luckycat-init"));
        assertEquals(java.util.List.of(HomeLuckyCatCleanup.KEY),DiagnosticCatalog.features("home_promotion:luckycat:tryShowLuckyCatLayout"));
        assertFalse(Rules.defaultFlag(HomeLuckyCatCleanup.KEY));
        assertNull(HomeLuckyCatCleanup.root(new Object(),null));
        assertNull(HomeLuckyCatCleanup.fromBar(null));
    }
}
