package com.sva.launcher;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public final class AppOrderTest {
    private static final List<String> ROW = Arrays.asList("movistar", "disney", "dazn", "prime");

    @Test public void movesRightAndLeft() {
        assertEquals(Arrays.asList("disney", "movistar", "dazn", "prime"), AppOrder.move(ROW, "movistar", 1));
        assertEquals(Arrays.asList("movistar", "dazn", "disney", "prime"), AppOrder.move(ROW, "dazn", -1));
    }

    @Test public void staysPutAtTheEnds() {
        assertEquals(ROW, AppOrder.move(ROW, "movistar", -1));
        assertEquals(ROW, AppOrder.move(ROW, "prime", 1));
    }

    @Test public void unknownAppChangesNothing() {
        assertEquals(ROW, AppOrder.move(ROW, "netflix", 1));
    }

    @Test public void pinnedAppsMissingFromTheRowGoFirstInOrder() {
        assertEquals(Arrays.asList("movistar", "dazn", "netflix", "youtube"),
                AppOrder.withPinned(Arrays.asList("netflix", "youtube"), Arrays.asList("movistar", "dazn")));
    }

    @Test public void pinnedAppAlreadyMovedStaysWhereItIs() {
        assertEquals(Arrays.asList("movistar", "netflix", "dazn"),
                AppOrder.withPinned(Arrays.asList("netflix", "dazn"), Arrays.asList("movistar", "dazn")));
    }

    @Test public void nothingPinnedChangesNothing() {
        assertEquals(ROW, AppOrder.withPinned(ROW, Arrays.asList()));
        assertEquals(ROW, AppOrder.withPinned(ROW, ROW));
    }

    @Test public void pinnedAppsAreAddedOnceThenTheViewerDecides() {
        java.util.Set<String> seen = new java.util.HashSet<>();
        // First time: Movistar+ and DAZN go to the front.
        assertEquals(Arrays.asList("movistar", "dazn", "netflix"),
                AppOrder.withNewPinned(Arrays.asList("netflix"), Arrays.asList("movistar", "dazn"), seen));
        // The viewer removed DAZN and moved Movistar+ last: it stays that way.
        assertEquals(Arrays.asList("netflix", "movistar"),
                AppOrder.withNewPinned(Arrays.asList("netflix", "movistar"), Arrays.asList("movistar", "dazn"), seen));
        // A newly installed pinned app (Disney+) is still added once.
        assertEquals(Arrays.asList("disney", "netflix", "movistar"),
                AppOrder.withNewPinned(Arrays.asList("netflix", "movistar"), Arrays.asList("movistar", "dazn", "disney"), seen));
    }
}
