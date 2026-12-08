package com.yagay.ytoutiao;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class PageCleanupRulesTest {
    @Test public void exactLabelsOnly(){
        assertEquals("mine_orders",PageCleanupRules.mine("购物/订单"));
        assertEquals("mine_follow_count",PageCleanupRules.mine("10 关注"));
        assertEquals("mine_medals",PageCleanupRules.mine("已获得4枚勋章"));
        assertNull(PageCleanupRules.mine("今日评论精选"));
        assertEquals("settings_privacy",PageCleanupRules.settings("隐私设置",Set.of()));
        assertNull(PageCleanupRules.settings("设置",Set.of("设置")));
        assertNull(PageCleanupRules.settings("返回",Set.of("返回")));
        assertEquals("settings_custom",PageCleanupRules.settings("其他选项",Set.of("其他选项")));
    }
    @Test public void candidatesHaveDefaultOffKeys(){
        for(String k:PageCleanupRules.MINE_KEYS){assertTrue(Arrays.asList(Rules.FLAGS).contains(k));assertFalse(Rules.defaultFlag(k));}
        for(String k:PageCleanupRules.SETTINGS_KEYS){assertTrue(Arrays.asList(Rules.FLAGS).contains(k));assertFalse(Rules.defaultFlag(k));}
        assertTrue(PageCleanupRules.selection("mine_filter_all"));
    }
}
