import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.imageio.ImageIO;

/**
 * Persistence manager for the AI Traditional Chinese Medicine Assistant.
 *
 * Follows Wivo's existing FileManager conventions:
 * - Pipe-delimited text file at data/tcm_assessments/assessments.txt
 * - Atomic temporary-file replacement (.tmp -> rename) so data is never corrupted
 * - Private local image storage at data/tcm_assessments/images/ (never public URLs)
 * - Clean deletion of stored image files when an assessment is removed or reset
 * - Zero Java Collections (plain arrays + counters only)
 */
public class TCMFileManager {

    public static final String TCM_DATA_DIR = "data/tcm_assessments";
    public static final String TCM_RECORDS_FILE = "data/tcm_assessments/assessments.txt";
    public static final String TCM_IMAGES_DIR = "data/tcm_assessments/images";

    /**
     * Loads saved TCM assessments into the caller's plain array buffer.
     * Returns the number of valid records loaded.
     */
    public int loadAssessments(TCMAssessment[] buffer) {
        if (buffer == null || buffer.length == 0) {
            return 0;
        }
        File file = new File(TCM_RECORDS_FILE);
        if (!file.exists() || !file.isFile()) {
            return 0;
        }
        int count = 0;
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null && count < buffer.length) {
                TCMAssessment a = TCMAssessment.fromLine(line);
                if (a != null) {
                    buffer[count] = a;
                    count++;
                }
            }
        } catch (IOException e) {
            System.out.println("Error loading TCM assessments: " + e.getMessage());
        }
        return count;
    }

    /**
     * Saves all TCM assessments atomically to data/tcm_assessments/assessments.txt.
     */
    public void saveAssessments(TCMAssessment[] assessments, int count) {
        new File(TCM_DATA_DIR).mkdirs();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (assessments[i] != null) {
                sb.append(assessments[i].toLine()).append(System.lineSeparator());
            }
        }
        replaceFile(TCM_RECORDS_FILE, sb.toString());
    }

    /**
     * Saves a validated uploaded image to the private TCM images directory.
     * Only called when the patient explicitly saves an assessment and opts to
     * retain the image (avoiding unnecessary retention).
     *
     * Returns the safe relative path, or throws InvalidTCMImageException on failure.
     */
    public String saveAssessmentImage(TCMImageRecord imageRecord,
                                      String assessmentId,
                                      String patientId,
                                      TCMAssessmentType type) throws InvalidTCMImageException {
        if (imageRecord == null || imageRecord.getImage() == null) {
            throw new InvalidTCMImageException("No validated image to save.");
        }
        File dir = new File(TCM_IMAGES_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new InvalidTCMImageException("Could not create private TCM image storage folder.");
        }
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String safePid = sanitizeToken(patientId);
        String safeId = sanitizeToken(assessmentId);
        String ext = "png".equalsIgnoreCase(imageRecord.getExtension()) ? "png" : "jpg";
        String fileName = type.getCode().toLowerCase() + "_" + safePid + "_" + safeId
                + "_" + timestamp + "." + ext;
        String relativePath = TCM_IMAGES_DIR + "/" + fileName;
        File target = new File(relativePath);

        boolean written;
        try {
            BufferedImage img = imageRecord.getImage();
            if (!"png".equals(ext) && img.getColorModel().hasAlpha()) {
                BufferedImage rgb = new BufferedImage(
                        img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
                java.awt.Graphics2D g2 = rgb.createGraphics();
                g2.setColor(java.awt.Color.WHITE);
                g2.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
                g2.drawImage(img, 0, 0, null);
                g2.dispose();
                img = rgb;
            }
            written = ImageIO.write(img, "png".equals(ext) ? "png" : "jpeg", target);
        } catch (IOException e) {
            written = false;
        }
        if (!written || !target.exists() || target.length() == 0) {
            if (target.exists()) {
                target.delete();
            }
            throw new InvalidTCMImageException("Could not save the assessment image safely to disk.");
        }
        imageRecord.setStoredPath(relativePath);
        return relativePath;
    }

    /**
     * Deletes a stored image file if its path is safely within TCM_IMAGES_DIR.
     * Returns true if no file existed or if the file was successfully deleted.
     */
    public boolean deleteStoredImage(String imagePath) {
        if (!TCMImageRecord.isValidStoredPath(imagePath)) {
            return true;
        }
        File f = new File(imagePath);
        if (!f.exists()) {
            return true;
        }
        return f.delete();
    }

    /**
     * Clears all TCM assessment records and private images (called during full
     * application data reset so reused patient IDs never inherit old data).
     */
    public void resetAllTCMData() {
        File records = new File(TCM_RECORDS_FILE);
        if (records.exists()) {
            replaceFile(TCM_RECORDS_FILE, "");
        }
        File imgDir = new File(TCM_IMAGES_DIR);
        if (imgDir.exists() && imgDir.isDirectory()) {
            File[] files = imgDir.listFiles();
            if (files != null) {
                for (int i = 0; i < files.length; i++) {
                    String lower = files[i].getName().toLowerCase();
                    if (files[i].isFile()
                            && (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png"))) {
                        files[i].delete();
                    }
                }
            }
        }
    }

    private static String sanitizeToken(String s) {
        if (s == null || s.isEmpty()) {
            return "unknown";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '_' || c == '-') {
                sb.append(Character.toLowerCase(c));
            }
        }
        return sb.length() == 0 ? "unknown" : sb.toString();
    }

    /** Atomic file replacement matching FileManager's reliability pattern. */
    private void replaceFile(String path, String content) {
        File tmp = new File(path + ".tmp");
        File target = new File(path);
        try (FileWriter fw = new FileWriter(tmp)) {
            fw.write(content);
        } catch (IOException e) {
            System.out.println("Could not write " + tmp.getName() + ". " + path + " was NOT updated.");
            return;
        }
        if (target.exists() && !target.delete()) {
            System.out.println("Could not replace " + path + " (old file locked?).");
            tmp.delete();
            return;
        }
        if (!tmp.renameTo(target)) {
            System.out.println("Could not finish saving " + path + ".");
        }
    }
}
