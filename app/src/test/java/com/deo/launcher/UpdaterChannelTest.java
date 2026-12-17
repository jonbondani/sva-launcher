package com.sva.launcher;

import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

public final class UpdaterChannelTest {
    @Test public void readsTheTestBuildNumber() {
        assertEquals(62, Updater.testBuild("4.0.1-test.62"));
        assertEquals(-1, Updater.testBuild("4.0.1-firetv.15"));
        assertEquals(-1, Updater.testBuild(null));
    }

    @Test public void aLaterTestBuildWithTheSameCodeIsNewer() {
        assertTrue(Updater.isNewer(131, "4.0.1-test.64", 131, "4.0.1-test.62"));
        assertFalse(Updater.isNewer(131, "4.0.1-test.62", 131, "4.0.1-test.62"));
        assertFalse(Updater.isNewer(131, "4.0.1-test.60", 131, "4.0.1-test.62"));
    }

    @Test public void theNextStableReplacesATestBuild() {
        assertTrue(Updater.isNewer(132, "4.0.1-firetv.16", 131, "4.0.1-test.70"));
        assertFalse(Updater.isNewer(130, "4.0.1-firetv.15", 131, "4.0.1-test.70"));
    }

    @Test public void aTestBuildIsNewerThanTheStableItSitsOn() {
        assertTrue(Updater.isNewer(131, "4.0.1-test.70", 130, "4.0.1-firetv.15"));
    }

    @Test public void newestPicksTheLaterOfStableAndTest() throws Exception {
        Updater.Release stable = Updater.parse("{\"versionCode\": 130, \"versionName\": \"4.0.1-firetv.15\"}");
        Updater.Release test = Updater.parse("{\"versionCode\": 131, \"versionName\": \"4.0.1-test.70\"}",
                Updater.TEST_RELEASE + "sva-firetv-test.apk");
        assertSame(test, Updater.newest(stable, test));
        assertTrue(Updater.newest(stable, test).apk.endsWith("firetv-test/sva-firetv-test.apk"));
        Updater.Release later = new Updater.Release(132, "4.0.1-firetv.16", Collections.emptyList());
        assertSame(later, Updater.newest(later, test));
        assertSame(stable, Updater.newest(stable, null));
    }

    @Test public void stableReleasesDownloadTheStableApk() throws Exception {
        assertTrue(Updater.parse("{\"versionCode\": 130}").apk.endsWith("firetv-latest/sva-firetv.apk"));
    }
}
