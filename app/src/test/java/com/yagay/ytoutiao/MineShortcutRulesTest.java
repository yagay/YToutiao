package com.yagay.ytoutiao;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class MineShortcutRulesTest {
    @Test public void exactAndNativeIds(){
        assertEquals("mine_orders",MineShortcutRules.role("购物/订单",null));
        assertEquals("mine_history",MineShortcutRules.role("最近浏览","my_read_history"));
        assertEquals("mine_messages",MineShortcutRules.role("消息私信",null));
        assertEquals("mine_comments",MineShortcutRules.role(null,"my_comments"));
        assertEquals("mine_history",MineShortcutRules.role("评论","my_read_history"));
        assertNull(MineShortcutRules.role("收藏",null));
        assertNull(MineShortcutRules.role("设置","config"));
        assertEquals("mine_chatroom",MineShortcutRules.role("头条聊天室 ›",null));
        assertNull(MineShortcutRules.role("热点推荐",null));
    }
    @Test public void allSelectedCanEmptyShortcutSection(){
        List<String> input=List.of("购物/订单","消息私信","评论","创作中心","浏览历史","任务","书架","全部功能");
        var result=MineShortcutRules.filter(input,o->MineShortcutRules.role((String)o,null),k->true);
        assertTrue(result.items().isEmpty());assertEquals(8,result.removed().size());assertEquals(8,input.size());
    }
    @Test public void unknownEntriesAndOriginalOrderArePreserved(){
        List<String> input=List.of("任务","设置","评论","其他功能");
        var result=MineShortcutRules.filter(input,o->MineShortcutRules.role((String)o,null),k->k.equals("mine_tasks"));
        assertEquals(List.of("设置","评论","其他功能"),result.items());assertEquals(4,input.size());
        assertSame(input,MineShortcutRules.filter(input,o->MineShortcutRules.role((String)o,null),k->false).items());
    }
}
