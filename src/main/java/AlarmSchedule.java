/**
 * Holds the 7 compartments (MON to SUN) and finds which doses are due.
 * Owner: Member 1 (Core and schedule).
 */
public class AlarmSchedule {

    public static final String[] DAYS = {"MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"};

    private Compartment[] week = new Compartment[7];

    public AlarmSchedule() {
        for (int i = 0; i < 7; i++) {
            week[i] = new Compartment(DAYS[i]);
        }
    }

    /** Returns the compartment for a day name such as "THU", or null if not found. */
    public Compartment getCompartment(String day) {
        for (int i = 0; i < 7; i++) {
            if (DAYS[i].equals(day)) {
                return week[i];
            }
        }
        return null;
    }

    /** Refills all 7 compartments from the patient's medicines (weekly update). */
    public void rebuild(Patient p) {
        for (int i = 0; i < 7; i++) {
            week[i].clear();
        }
        for (int m = 0; m < p.getMedCount(); m++) {
            Medication med = p.getMedication(m);
            for (int d = 0; d < 7; d++) {
                if (med.runsOn(DAYS[d])) {
                    week[d].addMedication(med);
                }
            }
        }
    }

    /** Minutes after the scheduled dose time during which the dose can still be confirmed. */
    public static final int WINDOW_MINUTES = 30;

    /**
     * Returns the medicines due on the given day and time (HH:mm). A dose is due
     * from its scheduled time until WINDOW_MINUTES later (the confirmation window).
     * May be an empty array.
     */
    public Medication[] checkDue(String day, String time) {
        Compartment c = getCompartment(day);
        if (c == null) {
            return new Medication[0];
        }
        int nowMinutes = toMinutes(time);
        if (nowMinutes < 0) {
            return new Medication[0];
        }
        int count = 0;
        for (int i = 0; i < c.getMedCount(); i++) {
            if (isDueAt(c.getMedication(i).getTime(), nowMinutes)) {
                count++;
            }
        }
        Medication[] due = new Medication[count];
        int index = 0;
        for (int i = 0; i < c.getMedCount(); i++) {
            if (isDueAt(c.getMedication(i).getTime(), nowMinutes)) {
                due[index] = c.getMedication(i);
                index++;
            }
        }
        return due;
    }

    // ---------- time helpers (shared with PillBoxController) ----------

    /** "HH:mm" converted to minutes since midnight, or -1 if the format is invalid. */
    static int toMinutes(String hhmm) {
        if (hhmm == null || hhmm.length() != 5 || hhmm.charAt(2) != ':') {
            return -1;
        }
        try {
            int h = Integer.parseInt(hhmm.substring(0, 2));
            int m = Integer.parseInt(hhmm.substring(3, 5));
            if (h < 0 || h > 23 || m < 0 || m > 59) {
                return -1;
            }
            return h * 60 + m;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Minutes since midnight converted back to "HH:mm". */
    static String minutesToTime(int minutes) {
        return String.format("%02d:%02d", minutes / 60, minutes % 60);
    }

    /** True if nowMinutes is inside the confirmation window [dose time, dose time + 30) of this medicine. */
    static boolean isDueAt(String doseTime, int nowMinutes) {
        int t = toMinutes(doseTime);
        return t >= 0 && nowMinutes >= t && nowMinutes < t + WINDOW_MINUTES;
    }

    /** True if the confirmation window of this dose has fully passed
     * (markMissedDoses records an unconfirmed dose as MISSED from this point on). */
    static boolean isPastWindow(String doseTime, int nowMinutes) {
        int t = toMinutes(doseTime);
        return t >= 0 && nowMinutes >= t + WINDOW_MINUTES;
    }
}
