/**
 * One day's compartment in the 7-day pill box.
 * Owner: Member 1 (Core and schedule).
 */
public class Compartment {

    /** Matches Patient.MAX_MEDS so a patient's full medicine list always fits
     *  in one day's compartment (design decision 3). */
    public static final int MAX_MEDS = 20;

    private String day;                       // MON, TUE, ...
    private Medication[] meds = new Medication[MAX_MEDS];
    private int medCount = 0;
    private boolean open = false;

    public Compartment(String day) {
        this.day = day;
    }

    public String getDay() { return day; }

    public int getMedCount() { return medCount; }

    public Medication getMedication(int index) { return meds[index]; }

    public boolean isOpen() { return open; }

    /** Adds a medicine to this day. Returns false if the compartment is full. */
    public boolean addMedication(Medication m) {
        if (medCount >= MAX_MEDS) {
            return false;
        }
        meds[medCount] = m;
        medCount++;
        return true;
    }

    /** Empties the compartment (used before rebuilding the weekly schedule). */
    public void clear() {
        for (int i = 0; i < medCount; i++) {
            meds[i] = null;
        }
        medCount = 0;
        open = false;
    }

    /** Simulates the lid opening at dose time. */
    public void openLid() { open = true; }

    /** Simulates the lid closing again. */
    public void closeLid() { open = false; }
}
