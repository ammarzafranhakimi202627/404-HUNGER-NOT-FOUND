package src;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

/**
 * Connects KafeCompass to the native Google Gemini API (gemini-3.5-flash-lite).
 * Supports both student cafe/budget recommendations and admin AI coaching tools.
 */
public class AIHelper {
    private static final String MODEL = "gemini-3.5-flash-lite";
    private static final String API_URL = "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL + ":generateContent";
    private static final String CONFIG_FILE = "config.txt";
    private static final String LOG_FILE = "data/ai_log.txt";

    private static final String STUDENT_SYSTEM_PROMPT = "You are KafeCompass, a concise Universiti Malaya campus food and student budget advisor. "
            + "Do NOT write long paragraphs and do NOT use markdown symbols like asterisks (*) or hashes (#). "
            + "When choosing the single best cafe from the matching open cafes list, strictly follow these rules: "
            + "1) Compare Student Reviews ratings and menu prices. Between reviewed cafes within the student's per-meal budget, always pick the higher average star rating (e.g., 5.0 stars beats 3.0 stars). "
            + "2) If a cafe has a poor average rating below 3.0 stars (such as 2.0 stars) and another matching cafe has No reviews yet, pick the unreviewed cafe as the safer choice. "
            + "3) Only pick a cafe rated below 3.0 stars if all matching cafes are rated below 3.0 stars. "
            + "Format your entire reply into two short, easy-to-scan bullet sections separated by one blank line:\n\n"
            + "Why I Picked [Exact Full Cafe Name]\n"
            + "• Review Score: [1 short sentence on its star rating or why unreviewed is safest]\n"
            + "• Budget Fit: [1 short sentence comparing its RM range against the student's per-meal limit]\n"
            + "• Best Dish to Order: [Name 1-2 specific dishes with exact RM prices matching their preference]\n\n"
            + "Weekly Budget Tips\n"
            + "• [1 short, practical tip based on their weekly RM balance and meals per day]\n"
            + "• [1 short, practical campus saving habit, e.g., plain water or alternating budget sets]\n"
            + "• [1 short tip on managing leftover daily allowance]";

    public static String ask(String prompt) throws AIServiceException {
        return ask(STUDENT_SYSTEM_PROMPT, prompt);
    }

    public static String ask(String customSystemPrompt, String prompt) throws AIServiceException {
        String apiKey = loadApiKey();

        String jsonBody = "{"
                + "\"systemInstruction\": {\"parts\": [{\"text\": \"" + escapeJson(customSystemPrompt) + "\"}]},"
                + "\"contents\": [{\"parts\": [{\"text\": \"" + escapeJson(prompt) + "\"}]}],"
                + "\"generationConfig\": {\"maxOutputTokens\": 750}"
                + "}";

        try {
            HttpClient client = HttpClient.newBuilder()
                    .version(HttpClient.Version.HTTP_1_1)
                    .connectTimeout(Duration.ofSeconds(30))
                    .build();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (response.statusCode() != 200) {
                throw new AIServiceException("Gemini API returned HTTP " + response.statusCode() + ": " + response.body());
            }

            String reply = extractText(response.body());
            logInteraction(prompt, reply);
            return reply;

        } catch (AIServiceException e) {
            throw e;
        } catch (Exception e) {
            String detail = (e.getMessage() != null) ? e.getMessage() : e.getClass().getSimpleName();
            if (e.getCause() != null && e.getCause().getMessage() != null) {
                detail += " (" + e.getCause().getMessage() + ")";
            }
            throw new AIServiceException("Unable to reach Gemini AI service: " + detail);
        }
    }

    private static String loadApiKey() throws AIServiceException {
        String envKey = System.getenv("API_KEY");
        if (envKey != null && !envKey.trim().isEmpty()) {
            return envKey.trim();
        }

        File file = new File(CONFIG_FILE);
        if (!file.exists()) {
            throw new AIServiceException("API_KEY environment variable not set and config.txt not found.");
        }

        try (Scanner scanner = new Scanner(file, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.startsWith("API_KEY=")) {
                    String key = line.substring("API_KEY=".length()).trim();
                    if (!key.isEmpty() && !key.equals("your_ilmu_api_key_here")) {
                        return key;
                    }
                }
            }
        } catch (IOException e) {
            throw new AIServiceException("Error reading config.txt: " + e.getMessage());
        }

        throw new AIServiceException("Valid API_KEY not found in environment or config.txt.");
    }

    private static String escapeJson(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\n", "\\n")
                   .replace("\r", "")
                   .replace("\t", " ");
    }

    private static String extractText(String json) throws AIServiceException {
        int textKeyIdx = json.indexOf("\"text\"");
        if (textKeyIdx == -1) {
            throw new AIServiceException("Unexpected response format from Gemini API.");
        }

        int colonIdx = json.indexOf(":", textKeyIdx);
        int startQuote = json.indexOf("\"", colonIdx + 1);
        if (startQuote == -1) {
            throw new AIServiceException("Empty text in Gemini API response.");
        }

        StringBuilder sb = new StringBuilder();
        boolean escaped = false;
        for (int i = startQuote + 1; i < json.length(); i++) {
            char c = json.charAt(i);
            if (escaped) {
                if (c == 'n') sb.append('\n');
                else if (c == 'r') { /* skip */ }
                else if (c == 't') sb.append('\t');
                else sb.append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
        }

        String result = sb.toString().trim();
        if (result.isEmpty()) {
            throw new AIServiceException("Gemini AI returned a blank message.");
        }
        return result;
    }

    private static void logInteraction(String prompt, String reply) {
        try {
            File logFile = new File(LOG_FILE);
            if (logFile.getParentFile() != null) {
                logFile.getParentFile().mkdirs();
            }
            try (PrintWriter out = new PrintWriter(new FileWriter(logFile, StandardCharsets.UTF_8, true))) {
                String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                out.println("[" + timestamp + "] PROMPT: " + prompt.replace("\n", " "));
                out.println("[" + timestamp + "] REPLY: " + reply.replace("\n", " "));
                out.println("--------------------------------------------------");
            }
        } catch (IOException ignored) {
        }
    }
}