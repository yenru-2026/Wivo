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
    
    public Medication(String id, String patientId, String name, String dose,
                      String time, String days, int stock, String remarks) {
        this.id = id;
        this.patientId = patientId;
        this.name = name;
        this.dose = dose;
        this.time = time;
        this.days = days;
        this.stock = Math.max(0, stock);
        this.remarks = (remarks == null) ? "" : remarks;
    }

    public String getId() { return id; }
    public String getPatientId() { return patientId; }
    public String getName() { return name; }
    public String getDose() { return dose; }
    public String getTime() { return time; }
    public String getDays() { return days; }
    public int getStock() { return stock; }
    public String getRemarks() { return remarks; }

    public void setStock(int stock) { this.stock = Math.max(0, stock); }
    public void setRemarks(String remarks) { this.remarks = (remarks == null) ? "" : remarks; }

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
        if (day == null || day.isEmpty() || days == null) {
            return false;
        }
        return days.equals("DAILY") || days.contains(day);
    }

    /** Converts this object to one line for medicines.txt. */
    public String toLine() {
        return id + "|" + patientId + "|" + name + "|" + dose + "|" + time + "|"
                + days + "|" + stock + "|" + remarks;
    }

    /** Builds a Medication from one line of medicines.txt. Returns null if the line is bad. */
    public static Medication fromLine(String line) {
        if (line == null || line.trim().isEmpty()) {
            return null;
        }
        String[] p = line.split("\\|", -1);
        if (p.length < 8 || p[0].trim().isEmpty() || p[1].trim().isEmpty() || p[2].trim().isEmpty()) {
            return null;
        }
        try {
            int parsedStock = Integer.parseInt(p[6].trim());
            if (parsedStock < 0) {
                return null;
            }
            return new Medication(p[0].trim(), p[1].trim(), p[2].trim(), p[3].trim(),
                    p[4].trim(), p[5].trim(), parsedStock, p[7]);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}