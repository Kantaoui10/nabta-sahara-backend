package ma.nabta.sahara.service;

/**
 * Pure access rules for a plot, kept free of the database so they can be unit tested.
 * "Level" is how the user relates to the plot: OWNER, WORKER, TECHNICIAN or NONE.
 */
public final class PlotAccess {

    public static final String OWNER = "OWNER";
    public static final String WORKER = "WORKER";
    public static final String TECHNICIAN = "TECHNICIAN";
    public static final String NONE = "NONE";

    private PlotAccess() { }

    /** Owner, worker and technician can see the plot, its irrigation records and its recommendations. */
    public static boolean canView(String level) {
        return OWNER.equals(level) || WORKER.equals(level) || TECHNICIAN.equals(level);
    }

    /** Only the owner edits or deletes the plot and manages its team and water allowance. */
    public static boolean canEdit(String level) {
        return OWNER.equals(level);
    }

    /** The owner and workers log irrigations; a technician advises but does not log. */
    public static boolean canLogIrrigation(String level) {
        return OWNER.equals(level) || WORKER.equals(level);
    }

    /** Only the owner may delete irrigation records (workers can add, not erase history). */
    public static boolean canDeleteRecords(String level) {
        return OWNER.equals(level);
    }

    /** Unknown or missing roles never grant access. */
    public static String normalizeMemberRole(String role) {
        if (role == null) return NONE;
        String r = role.trim().toUpperCase(java.util.Locale.ROOT);
        return WORKER.equals(r) || TECHNICIAN.equals(r) ? r : NONE;
    }
}
