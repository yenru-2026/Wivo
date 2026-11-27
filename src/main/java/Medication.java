/**
 * One medicine prescribed for a patient.
 * Owner: Member 3 (Data, files and alerts).
 * File format (medicines.txt):
 * medicineId|patientId|name|dose|time|days|stock|remarks
 */
public class Medication {

    public static final int LOW_STOCK_LIMIT = 5;

    private String id;        //medicine id
    private String patientId;
    private String name;
    private String dose;      // e.g. 500mg
    private String time;      // HH:mm, e.g. 08:00
    private String days;      // DAILY or a list like MON,WED,FRI
    private int stock;        // pills left
    private String remarks;   // side-effect notes typed by the caregiver
    
    //other classes cannot directly modify these fields without using getters/setters(getStock)

    public Medication(String id, String patientId, String name, String dose,
                      String time, String days, int stock, String remarks) {
        this.id = id;
        this.patientId = patientId;
        this.name = name;
        this.dose = dose;
        this.time = time;
        this.days = days;
        this.stock = stock;
        this.remarks = remarks;
    }
/*private + constructor + getters/setters (called Encapsulation) 
is how you protect your class's data from accidental bugs written by other teammates
and it is almost always graded in Java OOP assignments. */
    
    public String getId() { return id; }
    public String getPatientId() { return patientId; }
    public String getName() { return name; }
    public String getDose() { return dose; }
    public String getTime() { return time; }
    public String getDays() { return days; }
    public int getStock() { return stock; }
    public String getRemarks() { return remarks; }

    public void setStock(int stock) { this.stock = stock; }
    public void setRemarks(String remarks) { this.remarks = remarks; }

    /** Reduces stock by one pill (never below zero). */
    public void deductStock() {
        if (stock > 0) {
            stock--;
        }
    }

    /** True when fewer than 5 pills are left. */
    public boolean isLowStock() {
        return stock < LOW_STOCK_LIMIT;
    }

    /** True if this medicine must be taken on the given day (MON, TUE, ...). */
    public boolean runsOn(String day) {
        return days.equals("DAILY") || days.contains(day);
    }

    /** Converts this object to one line for medicines.txt. */
    public String toLine() {
        return id + "|" + patientId + "|" + name + "|" + dose + "|" + time + "|"
                + days + "|" + stock + "|" + remarks;
    }

    /** Builds a Medication from one line of medicines.txt. Returns null if the line is bad. */
    public static Medication fromLine(String line) {
        String[] p = line.split("\\|", -1);
        if (p.length < 8) {
            return null;
        }
        try {
            return new Medication(p[0], p[1], p[2], p[3], p[4], p[5],
                    Integer.parseInt(p[6].trim()), p[7]);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

/*Why -1? If remarks at the end is empty ("...|6|"), normal split() throws away 
the empty spot at the end, leaving only 7 pieces. -1 forces Java to keep all 8 
pieces even if the last one is blank.*/
/*
Integer.parseInt(...) converts "6" into 6
try ... catch (NumberFormatException e): 
If p[6] is not a valid number (corrupted file data), 
it catches the error cleanly and returns null instead of crashing the program.
*/