import java.util.Scanner;

/**
 * Safe keyboard input so wrong typing never crashes the program.
 * Owner: Member 2 (Users and menus). Everyone should use this instead of
 * creating their own Scanner.
 */
public class InputHelper {

    private static final Scanner SC = new Scanner(System.in);

    /** Prints the prompt and returns the trimmed line the user typed. */
    public static String readLine(String prompt) {
        System.out.print(prompt);
        if (!SC.hasNextLine()) {
            return "";
        }
        return SC.nextLine().trim();
    }

    /** Keeps asking until the user types something that is not empty and has no '|'. */
    public static String readNonEmpty(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (s.isEmpty()) {
                System.out.println("Input cannot be empty.");
            } else if (s.indexOf('|') >= 0) {
                System.out.println("The '|' character is not allowed.");
            } else {
                return s;
            }
        }
    }

    /** Keeps asking until the user types a whole number between min and max. */
    public static int readInt(String prompt, int min, int max) {
        while (true) {
            String s = readLine(prompt);
            try {
                int value = Integer.parseInt(s);
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.println("Please enter a number from " + min + " to " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("Please enter a number.");
            }
        }
    }
    /** Keeps asking until the user types y/yes or n/no. */
    public static boolean readYesNo(String prompt) {
        while (true) {
            String s = readLine(prompt + " (y/n): ").toLowerCase();
            if (s.equals("y") || s.equals("yes")) return true;
            if (s.equals("n") || s.equals("no")) return false;
            System.out.println("Please type y or n.");
        }
    }

    /** Keeps asking until the user types a valid phone number. */
    public static String readPhone(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (isValidPhone(s)) return s;
            System.out.println("Phone must look like 012-3456789.");
        }
    }

    // ---------- validation helpers ----------

    /** Id must be 3 to 10 letters or digits only, e.g. P002. */
    public static boolean isValidId(String id) {
        return id != null && id.matches("[A-Za-z0-9]{3,10}");
    }

    /** Name must not be empty and must not contain the '|' separator. */
    public static boolean isValidName(String name) {
        return name != null && !name.trim().isEmpty() && name.indexOf('|') < 0;
    }

    /** Password must be at least 4 characters and must not contain '|'. */
    public static boolean isValidPassword(String pw) {
        return pw != null && pw.length() >= 4 && pw.indexOf('|') < 0;
    }

    /** Malaysian style phone, e.g. 012-3456789 or 0123456789. */
    public static boolean isValidPhone(String phone) {
        return phone != null && phone.matches("01[0-9]-?[0-9]{7,8}");
    }
}
