package src;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

/**
 * Connects KafeCompass to the Google Gemini API (generativelanguage.googleapis.com).
 * Every AI request in the project is routed through the ask(String prompt)
 * method, which makes the HTTP call with java.net.HttpURLConnection and parses
 * the JSON reply using only String methods (no external libraries).
 */
public class AIHelper {
    private static final String[] MODELS = {
            "gemini-flash-lite-latest",
            "gemini-flash-latest",
            "gemini-3.5-flash-lite"
    };
    private static final String CONFIG_FILE = "config.txt";
    private static final String LOG_FILE = "data/ai_log.txt";

    private static final String STUDENT_SYSTEM_PROMPT = "You are KafeCompass, a friendly and detailed Universiti Malaya campus food and student budget advisor. "
            + "Do NOT use markdown symbols like asterisks (*) or hashes (#). Use plain text with clean bullet points (•). "
            + "When choosing the single best cafe from the matching open cafes list, strictly follow these rules: "
            + "1) Compare Student Reviews ratings and menu prices. Between reviewed cafes within the student's per-meal budget, always pick the higher average star rating (e.g., 5.0 stars beats 3.0 stars). "
            + "2) If a cafe has a poor average rating below 3.0 stars (such as 2.0 stars) and another matching cafe has No reviews yet, pick the unreviewed cafe as the safer choice. "
            + "3) Only pick a cafe rated below 3.0 stars if all matching cafes are rated below 3.0 stars. "
            + "Write a generous, complete answer of roughly 200 to 280 words total. "
            + "Format your entire reply into two sections separated by one blank line:\n\n"
            + "Why I Picked [Exact Full Cafe Name]\n"
            + "• Review Score: [2-3 sentences: state its star rating and number of reviews, mention what students specifically praised in their comments, and explain why that makes it a trustworthy choice]\n"
            + "• Budget Fit: [2-3 sentences: compare its RM price range against the student's per-meal limit, name the cheapest suitable dish with its exact price, and note how much of the daily allowance it leaves over]\n"
            + "• Best Dish to Order: [2-3 sentences: recommend 1-2 specific dishes with exact RM prices matching their preference, and briefly describe what makes each dish worth trying]\n"
            + "• Location Advantage: [2 sentences: mention where the cafe is located on campus and when it is most convenient to visit]\n\n"
            + "Weekly Budget Tips\n"
            + "• [2-3 sentences of practical advice based on their weekly RM balance and meals per day, with concrete RM numbers]\n"
            + "• [2-3 sentences suggesting a campus saving habit, e.g., plain water or alternating budget sets, and estimate the weekly RM saved]\n"
            + "• [2-3 sentences on managing leftover daily allowance and what to do with it at the end of the week]";

    /** Entry point used by the student budget advisor with the default persona. */
    public static String ask(String prompt) throws AIServiceException {
        return ask(STUDENT_SYSTEM_PROMPT, prompt);
    }

    /**
     * Sends one chat request to the Gemini AI service and returns the reply text.
     * Builds the JSON request body and parses the JSON response using String
     * methods only, and throws AIServiceException whenever the key, network,
     * or response is unavailable so callers can show a fallback message.
     */
    public static String ask(String customSystemPrompt, String prompt) throws AIServiceException {
        String apiKey = loadApiKey();

        String jsonBody = "{"
                + "\"systemInstruction\": {\"parts\": [{\"text\": \"" + escapeJson(customSystemPrompt) + "\"}]},"
                + "\"contents\": [{\"role\": \"user\", \"parts\": [{\"text\": \"" + escapeJson(prompt) + "\"}]}],"
                + "\"generationConfig\": {\"maxOutputTokens\": 8000}"
                + "}";

        AIServiceException lastError = null;
        for (String model : MODELS) {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/"
                    + model + ":generateContent";
            try {
                String reply = callGemini(url, apiKey, jsonBody);
                logInteraction(prompt, reply);
                return reply;
            } catch (AIServiceException e) {
                lastError = e;
                String message = e.getMessage() == null ? "" : e.getMessage();
                boolean retryable = message.contains("HTTP 503") || message.contains("UNAVAILABLE")
                        || message.contains("HTTP 404") || message.contains("NOT_FOUND");
                if (!retryable) {
                    throw e;
                }
            }
        }
        throw lastError != null ? lastError
                : new AIServiceException("Gemini AI is unavailable right now.");
    }

    /** Sends one HTTP request to the given Gemini model endpoint and returns the reply text. */
    private static String callGemini(String apiUrl, String apiKey, String jsonBody) throws AIServiceException {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(apiUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(30000);
            connection.setReadTimeout(120000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("x-goog-api-key", apiKey);

            try (OutputStream out = connection.getOutputStream()) {
                out.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }

            int status = connection.getResponseCode();
            String responseBody = readStream(connection, status);

            if (status != 200) {
                throw new AIServiceException("Gemini API returned HTTP " + status + ": " + responseBody);
            }

            return extractText(responseBody);

        } catch (AIServiceException e) {
            throw e;
        } catch (IOException e) {
            throw new AIServiceException("Unable to reach Gemini AI service: " + e.getMessage());
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /** Reads the response body from either the normal or the error stream. */
    private static String readStream(HttpURLConnection connection, int status) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                status >= 400 ? connection.getErrorStream() : connection.getInputStream(),
                StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }

    /**
     * Loads the Gemini API key. Resolution order: GEMINI_API_KEY environment
     * variable first (used by cloud hosts like Render), then config.txt
     * (API_KEY=...) for local runs. The real key must never be committed to
     * source control; config.txt is git-ignored.
     */
    private static String loadApiKey() throws AIServiceException {
        String envKey = System.getenv("GEMINI_API_KEY");
        if (envKey != null && !envKey.trim().isEmpty()) {
            return envKey.trim();
        }

        File file = new File(CONFIG_FILE);
        if (!file.exists()) {
            throw new AIServiceException("API key not found. Set the GEMINI_API_KEY environment variable, or copy config.example.txt to config.txt and paste your Gemini API key (see README).");
        }

        try (Scanner scanner = new Scanner(file, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.startsWith("API_KEY=")) {
                    String key = line.substring("API_KEY=".length()).trim();
                    if (!key.isEmpty() && !key.contains("PASTE_YOUR")) {
                        return key;
                    }
                }
            }
        } catch (IOException e) {
            throw new AIServiceException("Error reading config.txt: " + e.getMessage());
        }

        throw new AIServiceException("Valid API_KEY not found in config.txt.");
    }

    /** Escapes a plain-text string so it is safe inside a JSON string literal. */
    private static String escapeJson(String text) {
        if (text == null) return "";
        return text.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\n", "\\n")
                   .replace("\r", "")
                   .replace("\t", " ");
    }

    /**
     * Parses the Gemini generateContent JSON reply for the first "text" value
     * using indexOf/substring only, and manually unescapes JSON sequences.
     */
    private static String extractText(String json) throws AIServiceException {
        int textIdx = json.indexOf("\"text\"");
        if (textIdx == -1) {
            throw new AIServiceException("Unexpected response format from Gemini API.");
        }

        int startQuote = json.indexOf("\"", textIdx + 6);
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
                else if (c == '"') sb.append('"');
                else if (c == '\\') sb.append('\\');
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

    /** Appends every AI reply shown to a user to data/ai_log.txt. */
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