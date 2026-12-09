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
}
