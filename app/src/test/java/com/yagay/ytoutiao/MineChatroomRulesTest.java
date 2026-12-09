package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
public class MineChatroomRulesTest {
    @Test public void nativeHeadingAndDecorations(){
        for(String s:new String[]{"头条聊天室","头条聊天室 ›","头条聊天室　＞","头条聊天室\u200B","头条聊天室 正在热聊中>","头条聊天室❯"})
            assertTrue(s,MineChatroomRules.matches(s));
    }
    @Test public void preserveOtherHotBoardContent(){
        for(String s:new String[]{"热点推荐","头条聊天室活动详情","今日头条聊天室新闻","每日评论 瓜分20万红包","聊天室",""})
            assertFalse(s,MineChatroomRules.matches(s));
        assertFalse(MineChatroomRules.matches(null));
    }
    @Test public void filterOnlyChatroomAndPreserveOtherPages(){
        var original=java.util.List.of("头条聊天室","其他活动","头条聊天室 ›","创作任务");
        assertEquals(java.util.List.of("其他活动","创作任务"),MineChatroomRules.filter(original,MineChatroomRules::matches,true,false));
        assertSame(original,MineChatroomRules.filter(original,MineChatroomRules::matches,false,false));
        assertEquals(4,original.size());
        assertTrue(MineChatroomRules.filter(original,MineChatroomRules::matches,false,true).isEmpty());
        assertTrue(MineChatroomRules.filter(java.util.List.of("头条聊天室"),MineChatroomRules::matches,true,false).isEmpty());
    }
    @Test public void actualAdapterMustExcludeChatroomAndEmptyContainerMustCollapse(){
        assertTrue(MineChatroomRules.confirmRemoval(3,3,0,true,false,false));
        assertFalse(MineChatroomRules.confirmRemoval(3,3,1,true,false,false));
        assertFalse(MineChatroomRules.confirmRemoval(3,4,0,true,false,false));
        assertFalse(MineChatroomRules.confirmRemoval(0,0,0,true,false,false));
        assertTrue(MineChatroomRules.confirmRemoval(0,0,0,true,false,true));
        assertFalse(MineChatroomRules.confirmRemoval(0,1,0,false,true,true));
    }
    @Test public void dynamicRegionIncludesAllCarouselContent(){
        assertTrue(MineChatroomRules.hideCarousel(true,false));
        assertTrue(MineChatroomRules.hideCarousel(false,true));
        assertTrue(MineChatroomRules.hideCarousel(true,true));
        assertFalse(MineChatroomRules.hideCarousel(false,false));
    }
}
