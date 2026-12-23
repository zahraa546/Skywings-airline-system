package airlinesystem.utils;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * Reads a photo of a passport's data page using Gemini's vision-capable API
 * and extracts the printed fields as structured data.
 *
 * This is the ONLY AI feature in the application - used from the New
 * Booking screen's optional "Extract from Passport Photo" button. If an
 * employee never clicks that button, this class is never called and every
 * field is filled in by hand exactly as before.
 *
 * Uses java.net.http.HttpClient (built into the JDK since 11), so no extra
 * library is needed. Requires a free Gemini API key in AiConfig.java.
 */
public final class PassportOcrService {

    private static final String API_URL_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent?key=%s";

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    private PassportOcrService() {}

    /** Whatever could be read off the passport photo. Any field may be null if it wasn't legible or wasn't present. */
    public static final class ExtractedPassport {
        public String firstName;
        public String lastName;
        public String fatherName;
        public String nationality;
        public String sex;              // "Male" or "Female"
        public String dateOfBirth;      // yyyy-MM-dd
        public String placeOfBirth;
        public String passportNumber;
        public String issuanceDate;     // yyyy-MM-dd
        public String expiryDate;       // yyyy-MM-dd
    }

    /**
     * Sends the given image file to Gemini and returns the extracted fields.
     * Makes a blocking network call - always call this from a background
     * thread, never the JavaFX Application Thread.
     */
    public static ExtractedPassport extract(File imageFile) throws Exception {
        if (AiConfig.API_KEY == null || AiConfig.API_KEY.isBlank() || AiConfig.API_KEY.startsWith("your-")) {
            throw new IllegalStateException("AiConfig.API_KEY is not set. Get a free key from aistudio.google.com.");
        }

        byte[] bytes = shrinkForUpload(imageFile);
        String base64 = Base64.getEncoder().encodeToString(bytes);
        // shrinkForUpload always re-encodes as JPEG (see below), regardless of the original format.
        String mimeType = "image/jpeg";

        String prompt =
                "This image shows the data page of a passport. Read the printed text carefully and respond " +
                "with ONLY a single JSON object - no Markdown, no code fences, no extra commentary - with " +
                "exactly these keys: firstName, lastName, fatherName, nationality, sex (\"Male\" or " +
                "\"Female\"), dateOfBirth (format yyyy-MM-dd), placeOfBirth, passportNumber, issuanceDate " +
                "(format yyyy-MM-dd), expiryDate (format yyyy-MM-dd). If a field is not visible or not present " +
                "on this document, use null for that key. Do not guess or invent a value for any field you " +
                "cannot actually read.";

        String body = "{"
                + "\"generationConfig\":{\"maxOutputTokens\":" + AiConfig.MAX_OUTPUT_TOKENS + "},"
                + "\"contents\":[{\"role\":\"user\",\"parts\":["
                + "{\"text\":\"" + escapeJson(prompt) + "\"},"
                + "{\"inline_data\":{\"mime_type\":\"" + mimeType + "\",\"data\":\"" + base64 + "\"}}"
                + "]}]"
                + "}";

        String url = String.format(API_URL_TEMPLATE, AiConfig.MODEL,
                URLEncoder.encode(AiConfig.API_KEY, StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(90))
                .header("content-type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        Object parsed = MiniJson.parse(response.body());

        if (response.statusCode() != 200) {
            String errorMessage = MiniJson.digString(parsed, "error", "message");
            throw new RuntimeException("Gemini API error (HTTP " + response.statusCode() + "): " +
                    (errorMessage != null ? errorMessage : response.body()));
        }

        String answerText = MiniJson.extractFirstText(parsed);
        if (answerText == null || answerText.isBlank()) {
            throw new RuntimeException("Unexpected response from Gemini API: " + response.body());
        }

        // The model may still wrap its JSON in a code fence despite instructions not to - strip it defensively.
        String cleaned = answerText.trim();
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst("^```[a-zA-Z]*", "").trim();
            if (cleaned.endsWith("```")) {
                cleaned = cleaned.substring(0, cleaned.length() - 3).trim();
            }
        }

        Object fields = MiniJson.parse(cleaned);
        if (!(fields instanceof Map)) {
            throw new RuntimeException("The assistant's response wasn't valid JSON: " + answerText);
        }
        return toExtractedPassport((Map<String, Object>) fields);
    }

    @SuppressWarnings("unchecked")
    private static ExtractedPassport toExtractedPassport(Map<String, Object> map) {
        ExtractedPassport result = new ExtractedPassport();
        result.firstName = str(map.get("firstName"));
        result.lastName = str(map.get("lastName"));
        result.fatherName = str(map.get("fatherName"));
        result.nationality = str(map.get("nationality"));
        result.sex = str(map.get("sex"));
        result.dateOfBirth = str(map.get("dateOfBirth"));
        result.placeOfBirth = str(map.get("placeOfBirth"));
        result.passportNumber = str(map.get("passportNumber"));
        result.issuanceDate = str(map.get("issuanceDate"));
        result.expiryDate = str(map.get("expiryDate"));
        return result;
    }

    private static String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    /**
     * Resizes the image down to a reasonable max dimension and re-encodes it
     * as JPEG before upload. A photo straight from a phone camera can be
     * 5-15 MB, which - once base64-encoded and uploaded - can genuinely take
     * over a minute on an ordinary connection and cause a timeout. Text on a
     * passport is easily legible at 1600px, so this makes uploads much
     * faster (and cheaper, and less likely to hit Gemini's own upload size
     * limits) with no real loss of read accuracy.
     */
    private static byte[] shrinkForUpload(File imageFile) throws Exception {
        BufferedImage original = ImageIO.read(imageFile);
        if (original == null) {
            throw new IllegalArgumentException("Couldn't read that file as an image - is it a valid photo (JPG/PNG)?");
        }

        int maxDimension = 1600;
        int width = original.getWidth();
        int height = original.getHeight();
        BufferedImage toEncode = original;

        if (width > maxDimension || height > maxDimension) {
            double scale = Math.min((double) maxDimension / width, (double) maxDimension / height);
            int newWidth = Math.max(1, (int) Math.round(width * scale));
            int newHeight = Math.max(1, (int) Math.round(height * scale));

            Image scaled = original.getScaledInstance(newWidth, newHeight, Image.SCALE_SMOOTH);
            BufferedImage resized = new BufferedImage(newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
            resized.getGraphics().drawImage(scaled, 0, 0, null);
            toEncode = resized;
        }

        // JPEG doesn't support transparency - flatten onto white first if the
        // source had an alpha channel (e.g. a PNG), or the encoder would fail.
        if (toEncode.getColorModel().hasAlpha()) {
            BufferedImage flattened = new BufferedImage(toEncode.getWidth(), toEncode.getHeight(), BufferedImage.TYPE_INT_RGB);
            flattened.getGraphics().drawImage(toEncode, 0, 0, java.awt.Color.WHITE, null);
            toEncode = flattened;
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam params = writer.getDefaultWriteParam();
        params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        params.setCompressionQuality(0.85f);
        writer.setOutput(new MemoryCacheImageOutputStream(out));
        writer.write(null, new IIOImage(toEncode, null, null), params);
        writer.dispose();

        return out.toByteArray();
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': out.append("\\\""); break;
                case '\\': out.append("\\\\"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
            }
        }
        return out.toString();
    }
}