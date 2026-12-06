package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
public class CommonOptionsTest {
    @Test public void adsMasterPreservesLegacyDefaultsAndIndependentContent(){
        assertTrue(Rules.defaultFlag("ads_master"));assertFalse(Rules.defaultFlag("enabled"));
        for(String key:Rules.AD_FLAGS){
            assertTrue(Rules.effectiveFlag(key,true,true,true));assertFalse(Rules.effectiveFlag(key,true,true,false));
        }
        assertTrue(Rules.effectiveFlag("live",true,true,false));
        assertTrue(Rules.effectiveFlag("mine_banner",true,true,false));
        assertFalse(Rules.effectiveFlag("live",false,true,true));
    }
    @Test public void defaultsCoverAllFeaturesAndRules(){
        Map<String,Object> defaults=SettingsTransfer.defaults();
        assertEquals(Rules.FLAGS.length+Rules.TEXT_KEYS.size(),defaults.size());
        assertEquals(true,defaults.get("ads_master"));assertEquals("1.0",defaults.get("default_speed"));
    }
    @Test public void transferRejectsInvalidTypesAndIgnoresInternalKeys(){
        assertEquals(Map.of("enabled",true),SettingsTransfer.validate(Map.of("enabled",true,"diagnostic_epoch","old","token","never")));
        assertThrows(IllegalArgumentException.class,()->SettingsTransfer.validate(Map.of("enabled","true")));
        assertThrows(IllegalArgumentException.class,()->SettingsTransfer.validate(Map.of("tabs","invalid id")));
        assertThrows(IllegalArgumentException.class,()->SettingsTransfer.validate(Map.of("default_speed","NaN")));
    }
}
