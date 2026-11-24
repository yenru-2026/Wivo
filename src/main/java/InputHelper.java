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
}
