package com.yagay.ytoutiao;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class NavigationColdStartTest {
    @Test public void filtersInitialListAndPreservesCoreAndCurrent(){
        List<String> raw=List.of("tab_stream","tab_video","tab_novel","tab_mine");
        assertEquals(List.of("tab_stream","tab_mine"),NavigationRules.tabs(raw,Set.of("tab_video","tab_novel","tab_mine","tab_stream"),""));
        assertEquals(List.of("tab_stream","tab_video","tab_mine"),NavigationRules.tabs(raw,Set.of("tab_video","tab_novel"),"tab_video"));
        assertEquals(4,raw.size());
    }
    @Test public void onlyResizeVerifiedEmptyIndicatorArrays(){
        assertTrue(NavigationColdStart.canResize(new Object[4],4,2));
        assertTrue(NavigationColdStart.canResize(new Object[2],4,2));
        assertFalse(NavigationColdStart.canResize(new Object[]{new Object(),null,null,null},4,2));
        assertFalse(NavigationColdStart.canResize(new Object[3],4,2));
        assertFalse(NavigationColdStart.canResize(new Object[4],4,0));
        assertNull(NavigationColdStart.ids(List.of("tab_video","tab_video")));
        assertNull(NavigationColdStart.ids(List.of(1,2)));
        assertTrue(NavigationColdStart.verified(List.of("tab_stream","tab_mine"),List.of("tab_stream","tab_mine")));
        assertFalse(NavigationColdStart.verified(List.of("tab_stream","tab_mine"),List.of("tab_stream","tab_video","tab_mine")));
    }
}
