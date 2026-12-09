package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class ExtraCleanupCatalogTest {
    @Test public void everyNewKeyIsRegisteredVisibleAndOptIn(){
        for(String key:ExtraCleanupCatalog.KEYS){
            assertTrue(Arrays.asList(Rules.FLAGS).contains(key));
            assertTrue(SettingsSchema.CLEANUP.contains(key));
            assertTrue(SettingsSchema.visibleKeys().contains(key));
            assertFalse(Rules.defaultFlag(key));
            assertEquals(key,DiagnosticCatalog.effectFeature(key+":hidden"));
        }
    }
    @Test public void feedRolesUseExistingFlagsAndAdPolicy(){
        for(String key:ExtraCleanupCatalog.MODELS.values())assertTrue(key,Arrays.asList(Rules.FLAGS).contains(key));
        assertTrue(Rules.CONTENT_TYPES.containsAll(ExtraCleanupCatalog.FEED_KEYS));
        assertTrue(ExtraCleanupCatalog.adRole("feed_ads"));
        assertFalse(ExtraCleanupCatalog.adRole("feed_hotboard"));
        assertFalse(Rules.effectiveFlag("feed_ads",true,true,false));
        assertNull(ExtraCleanupCatalog.popupRole(Object.class));
        assertNull(ExtraCleanupCatalog.modelRole(String.class));
    }
    @Test public void onlyExactExplicitPopupIdsAreSelected(){
        assertTrue(ExtraCleanupCatalog.popupSelected("holiday_campaign",Set.of("holiday_campaign")));
        assertFalse(ExtraCleanupCatalog.popupSelected("holiday_campaign_2",Set.of("holiday_campaign")));
        assertFalse(ExtraCleanupCatalog.popupSelected("https://example.com",Set.of("https://example.com")));
        assertFalse(ExtraCleanupCatalog.popupSelected("holiday_campaign",Set.of()));
        assertEquals(List.of("campaign_1","campaign_2"),RuntimeEvidence.parsePopupIds("report\n[popup-ids]\ncampaign_1\nhttps://example.com\ncampaign_2\ncampaign_1\n"));
    }
}
