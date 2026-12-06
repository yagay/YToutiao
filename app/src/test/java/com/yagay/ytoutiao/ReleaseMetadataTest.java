package com.yagay.ytoutiao;
import org.junit.Test;
import static org.junit.Assert.*;
import com.yagay.common.CommonReleaseCheck;
public class ReleaseMetadataTest {
    @Test public void comparesOnlyRecognizedStableTags(){
        assertEquals(CommonReleaseCheck.Status.AVAILABLE,CommonReleaseCheck.compare("0.17.0-unified-ui","v0.18.0"));
        assertEquals(CommonReleaseCheck.Status.CURRENT,CommonReleaseCheck.compare("0.17.0","v0.16.9"));
        assertEquals(CommonReleaseCheck.Status.UNKNOWN_VERSION,CommonReleaseCheck.compare("0.17.0-unified-ui","v0.17.0"));
        assertEquals(CommonReleaseCheck.Status.UNKNOWN_VERSION,CommonReleaseCheck.compare("0.17.0","debug"));
    }
}
