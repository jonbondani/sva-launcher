package com.sva.launcher;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public final class RecentAppsTest {
    @Test public void newestFirstWithoutDuplicates() {
        String list = RecentApps.add("", "tv.maxplayer.android", 1000);
        list = RecentApps.add(list, "es.plus.yomvi", 2000);
        list = RecentApps.add(list, "tv.maxplayer.android", 3000);
        List<RecentApps.Entry> entries = RecentApps.parse(list);
        assertEquals(2, entries.size());
        assertEquals("tv.maxplayer.android", entries.get(0).packageName);
        assertEquals(3000, entries.get(0).at);
        assertEquals("es.plus.yomvi", entries.get(1).packageName);
    }

    @Test public void keepsAtMostEight() {
        String list = "";
        for (int i = 0; i < 12; i++) list = RecentApps.add(list, "app" + i, i);
        List<RecentApps.Entry> entries = RecentApps.parse(list);
        assertEquals(RecentApps.MAX, entries.size());
        assertEquals("app11", entries.get(0).packageName);
    }

    @Test public void ignoresBrokenParts() {
        List<RecentApps.Entry> entries = RecentApps.parse("a|1;;broken;b|x;|5;c|3");
        assertEquals(2, entries.size());
        assertEquals("a", entries.get(0).packageName);
        assertEquals("c", entries.get(1).packageName);
    }

    @Test public void rewritesOnlyForAnotherAppOrAMinuteLater() {
        String list = RecentApps.add("", "tv.maxplayer.android", 10_000);
        assertFalse(RecentApps.needsWrite(list, "tv.maxplayer.android", 30_000));
        assertTrue(RecentApps.needsWrite(list, "tv.maxplayer.android", 70_000));
        assertTrue(RecentApps.needsWrite(list, "es.plus.yomvi", 11_000));
        assertTrue(RecentApps.needsWrite("", "x", 0));
    }

    @Test public void skipsLaunchersSettingsAndItself() {
        assertTrue(RecentApps.skipped("com.amazon.tv.launcher", "com.sva.launcher"));
        assertTrue(RecentApps.skipped("com.amazon.tv.settings.v2", "com.sva.launcher"));
        assertTrue(RecentApps.skipped("com.sva.launcher", "com.sva.launcher"));
        assertTrue(RecentApps.skipped(null, "com.sva.launcher"));
        assertFalse(RecentApps.skipped("tv.maxplayer.android", "com.sva.launcher"));
    }

    @Test public void saysHowLongAgo() {
        long now = 10L * 24 * 3_600_000L;
        assertEquals("Ahora", RecentApps.ago(now - 60_000L, now));
        assertEquals("Hace 25 min", RecentApps.ago(now - 25 * 60_000L, now));
        assertEquals("Hace 3 h", RecentApps.ago(now - 3 * 3_600_000L, now));
        assertEquals("Ayer", RecentApps.ago(now - 30 * 3_600_000L, now));
        assertEquals("Hace 4 días", RecentApps.ago(now - 4 * 24 * 3_600_000L, now));
        assertEquals("Ahora", RecentApps.ago(now + 5_000L, now));
    }
}
