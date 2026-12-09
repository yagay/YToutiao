package com.yagay.ytoutiao;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public class NativePageCleanupTest {
    @Test public void apkRowsHaveUniqueResourceNamesAndRegisteredKeys(){
        Set<String> entries=new HashSet<>();
        for(var row:NativePageCleanup.ROWS){
            assertTrue("Resource entry must be nonempty",row.entry()!=null&&!row.entry().isBlank());
            assertTrue("Duplicate resource entry: "+row.entry(),entries.add(row.entry()));
            assertTrue(Arrays.asList(Rules.FLAGS).contains(row.key()));
            assertEquals(row.key(),NativePageCleanup.settingRole(row.title()));
            assertFalse(Rules.defaultFlag(row.key()));
        }
        assertEquals(48,entries.size());
    }
    @Test public void exactRoleResolutionDoesNotMatchSubstringsOrNavigation(){
        assertEquals("settings_playback",NativePageCleanup.settingRole("播放与网络设置"));
        assertEquals("settings_quick_comment",NativePageCleanup.settingRole("评论区显示一键发评"));
        assertNull(NativePageCleanup.settingRole("设置"));
        assertNull(NativePageCleanup.settingRole("返回"));
        assertNull(NativePageCleanup.settingRole("关于头条的介绍"));
    }
}
