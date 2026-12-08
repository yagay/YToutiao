package com.yagay.ytoutiao;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class NativePageCleanupTest {
    @Test public void apkRowsHaveUniqueIdsAndRegisteredKeys(){
        Set<Integer> ids=new HashSet<>();
        for(var row:NativePageCleanup.ROWS){
            assertTrue(ids.add(row.id()));
            assertTrue(Arrays.asList(Rules.FLAGS).contains(row.key()));
            assertEquals(row.key(),NativePageCleanup.settingRole(row.title()));
            assertFalse(Rules.defaultFlag(row.key()));
        }
        assertEquals(48,ids.size());
    }
    @Test public void exactRoleResolutionDoesNotMatchSubstringsOrNavigation(){
        assertEquals("settings_playback",NativePageCleanup.settingRole("播放与网络设置"));
        assertEquals("settings_quick_comment",NativePageCleanup.settingRole("评论区显示一键发评"));
        assertNull(NativePageCleanup.settingRole("设置"));
        assertNull(NativePageCleanup.settingRole("返回"));
        assertNull(NativePageCleanup.settingRole("关于头条的介绍"));
    }
}
