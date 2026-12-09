import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * Represents and validates an image uploaded for AI TCM visual assessment
 * (Tongue, Facial Complexion, or Wound).
 *
 * Performs strict format, file-size, decode, dimension, and basic visual
 * quality checks (brightness / contrast) before any image is sent to the AI
 * or stored locally. Uses no Java Collections.
 */
public class TCMImageRecord {

    /** Maximum allowed upload size: 10 MB. */
    public static final long MAX_FILE_BYTES = 10L * 1024L * 1024L;
    /** Minimum allowed dimensions in pixels. */
    public static final int MIN_WIDTH = 50;
    public static final int MIN_HEIGHT = 50;
    /** Recommended minimum width/height for clearer AI visual analysis. */
    public static final int RECOMMENDED_MIN_DIM = 220;

    private final File sourceFile;
    private final BufferedImage image;
    private final String extension;     // "jpg" or "png"
    private final String mimeType;      // "image/jpeg" or "image/png"
    private final int width;
    private final int height;
    private final long fileSizeBytes;
    private final double averageBrightness; // 0..255
    private final double contrastStdDev;    // 0..128+
    private final String qualityWarning;    // "" if quality looks reasonable

    private String storedPath;          // set only if the user saves the image

    private TCMImageRecord(File sourceFile, BufferedImage image, String extension,
                           String mimeType, long fileSizeBytes,
                           double averageBrightness, double contrastStdDev,
                           String qualityWarning) {
        this.sourceFile = sourceFile;
        this.image = image;
        this.extension = extension;
        this.mimeType = mimeType;
        this.width = image.getWidth();
        this.height = image.getHeight();
        this.fileSizeBytes = fileSizeBytes;
        this.averageBrightness = averageBrightness;
        this.contrastStdDev = contrastStdDev;
        this.qualityWarning = qualityWarning;
        this.storedPath = "-";
    }

    /**
     * Validates and loads an uploaded image file.
     * Throws InvalidTCMImageException if the file does not exist, is not
     * JPG/JPEG/PNG, exceeds 10 MB, cannot be decoded, or is smaller than 50x50.
     */
    public static TCMImageRecord loadAndValidate(File file) throws InvalidTCMImageException {
        if (file == null || !file.exists() || !file.isFile()) {
            throw new InvalidTCMImageException("The selected image file could not be found.");
        }
        String lowerName = file.getName().toLowerCase();
        String ext;
        String mime;
        if (lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
            ext = "jpg";
            mime = "image/jpeg";
        } else if (lowerName.endsWith(".png")) {
            ext = "png";
            mime = "image/png";
        } else {
            throw new InvalidTCMImageException(
                    "Unsupported file format. Please upload a JPG, JPEG, or PNG image.");
        }

        long size = file.length();
        if (size <= 0) {
            throw new InvalidTCMImageException("The selected image file is empty.");
        }
        if (size > MAX_FILE_BYTES) {
            throw new InvalidTCMImageException(
                    "Image file is too large (maximum 10 MB). Please choose a smaller photo.");
        }

        BufferedImage img;
        try {
            img = ImageIO.read(file);
        } catch (IOException e) {
            throw new InvalidTCMImageException("Could not read the image file: " + e.getMessage());
        }
        if (img == null) {
            throw new InvalidTCMImageException(
                    "The file is not a valid image (corrupted or unsupported encoding).");
        }
        if (img.getWidth() < MIN_WIDTH || img.getHeight() < MIN_HEIGHT) {
            throw new InvalidTCMImageException(
                    "Image resolution is too small (" + img.getWidth() + "x" + img.getHeight()
                    + "). Please upload a clearer photo (at least 50x50 pixels).");
        }

        double[] stats = inspectLuminanceStats(img);
        double avgBright = stats[0];
        double stdDev = stats[1];
        String warning = buildQualityWarning(img.getWidth(), img.getHeight(), avgBright, stdDev);

        return new TCMImageRecord(file, img, ext, mime, size, avgBright, stdDev, warning);
    }

    /**
     * Samples up to a 64x64 grid of pixels to compute mean brightness (0-255)
     * and standard deviation (rough contrast/clarity indicator).
     */
    private static double[] inspectLuminanceStats(BufferedImage img) {
        int w = img.getWidth();
        int h = img.getHeight();
        int stepX = Math.max(1, w / 64);
        int stepY = Math.max(1, h / 64);

        double sum = 0.0;
        double sumSq = 0.0;
        int count = 0;

        for (int y = 0; y < h; y += stepY) {
            for (int x = 0; x < w; x += stepX) {
                Color c = new Color(img.getRGB(x, y));
                double lum = 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue();
                sum += lum;
                sumSq += lum * lum;
                count++;
            }
        }
        if (count == 0) {
            return new double[]{0.0, 0.0};
        }
        double mean = sum / count;
        double variance = Math.max(0.0, (sumSq / count) - (mean * mean));
        return new double[]{mean, Math.sqrt(variance)};
    }

    private static String buildQualityWarning(int w, int h, double avgBright, double stdDev) {
        StringBuilder sb = new StringBuilder();
        if (avgBright < 45.0) {
            sb.append("Photo appears very dark; natural, even lighting is recommended. ");
        } else if (avgBright > 235.0) {
            sb.append("Photo appears overexposed or washed out; softer natural lighting is recommended. ");
        }
        if (stdDev < 12.0) {
            sb.append("Image has very low contrast or may be blurry/blank, which limits visual observation. ");
        }
        if (w < RECOMMENDED_MIN_DIM || h < RECOMMENDED_MIN_DIM) {
            sb.append("Low resolution (" + w + "x" + h + "); a sharper, closer photo may improve accuracy.");
        }
        return sb.toString().trim();
    }

    /**
     * Validates that a persisted image path stays strictly inside the private
     * data/tcm_assessments/images/ directory (blocks path traversal and absolute paths).
     */
    public static boolean isValidStoredPath(String path) {
        if (path == null || path.isEmpty() || "-".equals(path)) {
            return false;
        }
        if (path.contains("..") || path.contains(":") || path.contains("\\")
                || path.startsWith("/") || !path.startsWith(TCMFileManager.TCM_IMAGES_DIR + "/")) {
            return false;
        }
        String lower = path.toLowerCase();
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png");
    }

    public File getSourceFile() { return sourceFile; }
    public BufferedImage getImage() { return image; }
    public String getExtension() { return extension; }
    public String getMimeType() { return mimeType; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public long getFileSizeBytes() { return fileSizeBytes; }
    public double getAverageBrightness() { return averageBrightness; }
    public double getContrastStdDev() { return contrastStdDev; }
    public String getQualityWarning() { return qualityWarning; }
    public boolean hasQualityWarning() { return qualityWarning != null && !qualityWarning.isEmpty(); }
    public String getStoredPath() { return storedPath; }
    public void setStoredPath(String storedPath) {
        this.storedPath = (storedPath == null || storedPath.trim().isEmpty()) ? "-" : storedPath.trim();
    }

    public String getSummaryMeta() {
        long kb = Math.max(1L, fileSizeBytes / 1024L);
        return width + "x" + height + " px, " + kb + " KB (" + extension.toUpperCase() + ")";
    }
}
