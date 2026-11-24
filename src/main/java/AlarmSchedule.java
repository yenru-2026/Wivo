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

    /** Returns the medicines due on the given day and time (HH:mm). May be an empty array. */
    public Medication[] checkDue(String day, String time) {
        Compartment c = getCompartment(day);
        if (c == null) {
            return new Medication[0];
        }
        int count = 0;
        for (int i = 0; i < c.getMedCount(); i++) {
            if (c.getMedication(i).getTime().equals(time)) {
                count++;
            }
        }
        Medication[] due = new Medication[count];
        int index = 0;
        for (int i = 0; i < c.getMedCount(); i++) {
            if (c.getMedication(i).getTime().equals(time)) {
                due[index] = c.getMedication(i);
                index++;
            }
        }
        return due;
    }
}
