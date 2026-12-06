package ma.nabta.sahara.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PlotAccessTest {

    @Test
    void ownerCanDoEverything() {
        assertTrue(PlotAccess.canView(PlotAccess.OWNER));
        assertTrue(PlotAccess.canEdit(PlotAccess.OWNER));
        assertTrue(PlotAccess.canLogIrrigation(PlotAccess.OWNER));
        assertTrue(PlotAccess.canDeleteRecords(PlotAccess.OWNER));
    }

    @Test
    void workerViewsAndLogsButDoesNotEditOrDelete() {
        assertTrue(PlotAccess.canView(PlotAccess.WORKER));
        assertTrue(PlotAccess.canLogIrrigation(PlotAccess.WORKER));
        assertFalse(PlotAccess.canEdit(PlotAccess.WORKER));
        assertFalse(PlotAccess.canDeleteRecords(PlotAccess.WORKER));
    }

    @Test
    void technicianOnlyViews() {
        assertTrue(PlotAccess.canView(PlotAccess.TECHNICIAN));
        assertFalse(PlotAccess.canLogIrrigation(PlotAccess.TECHNICIAN));
        assertFalse(PlotAccess.canEdit(PlotAccess.TECHNICIAN));
    }

    @Test
    void strangersAndUnknownLevelsGetNothing() {
        for (String level : new String[] {PlotAccess.NONE, null, "ADMIN", "owner"}) {
            assertFalse(PlotAccess.canView(level));
            assertFalse(PlotAccess.canEdit(level));
            assertFalse(PlotAccess.canLogIrrigation(level));
            assertFalse(PlotAccess.canDeleteRecords(level));
        }
    }

    @Test
    void memberRolesAreNormalizedAndOwnerCannotBeGranted() {
        assertEquals(PlotAccess.WORKER, PlotAccess.normalizeMemberRole(" worker "));
        assertEquals(PlotAccess.TECHNICIAN, PlotAccess.normalizeMemberRole("TECHNICIAN"));
        assertEquals(PlotAccess.NONE, PlotAccess.normalizeMemberRole("OWNER"));
        assertEquals(PlotAccess.NONE, PlotAccess.normalizeMemberRole(null));
    }
}
