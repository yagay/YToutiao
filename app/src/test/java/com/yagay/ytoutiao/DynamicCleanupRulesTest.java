package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
public class DynamicCleanupRulesTest {
    @Test public void stableActionSurvivesTitleChange(){
        assertEquals("mine_messages",MineShortcutRules.role("新的活动名称","msg_notification"));
        assertEquals("mine_history",MineShortcutRules.role("最新动态","my_read_history"));
        assertEquals("mine_comments",MineShortcutRules.role("消息私信","my_comments"));
    }
    @Test public void nativeBannerListNotTitleClassifiesPromotion(){
        assertEquals("mine_banner",MineShortcutRules.role("任意运营活动","new_dynamic_id",true));
        assertEquals("mine_messages",MineShortcutRules.role("任意运营活动","private_letter",true));
        assertNull(MineShortcutRules.role("未知活动","unknown",false));
    }
    @Test public void gameToggleRegisteredAndOffByDefault(){
        assertTrue(java.util.Arrays.asList(Rules.FLAGS).contains("mine_games"));
        assertTrue(SettingsSchema.CLEANUP.contains("mine_games"));
        assertFalse(Rules.defaultFlag("mine_games"));
    }
}
