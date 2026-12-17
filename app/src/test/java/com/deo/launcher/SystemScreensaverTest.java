package com.sva.launcher;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class SystemScreensaverTest {
    @Test public void recognisesItsOwnScreensaver() {
        assertTrue(SystemScreensaver.isOurs("com.sva.launcher/.ScreensaverService", "com.sva.launcher"));
        assertTrue(SystemScreensaver.isOurs("com.sva.launcher/com.sva.launcher.ScreensaverService", "com.sva.launcher"));
        assertTrue(SystemScreensaver.isOurs("x/.Y, com.sva.launcher/.ScreensaverService", "com.sva.launcher"));
    }

    @Test public void othersAreNotOurs() {
        assertFalse(SystemScreensaver.isOurs(SystemScreensaver.AMAZON, "com.sva.launcher"));
        assertFalse(SystemScreensaver.isOurs("com.sva.launcher/.MainActivity", "com.sva.launcher"));
        assertFalse(SystemScreensaver.isOurs(null, "com.sva.launcher"));
        assertFalse(SystemScreensaver.isOurs("", "com.sva.launcher"));
    }

    @Test public void goesBackToAmazonWhenNothingWasSaved() {
        assertEquals(SystemScreensaver.AMAZON, SystemScreensaver.restoreValue(""));
        assertEquals(SystemScreensaver.AMAZON, SystemScreensaver.restoreValue(null));
        assertEquals("a/.B", SystemScreensaver.restoreValue(" a/.B "));
    }
}
