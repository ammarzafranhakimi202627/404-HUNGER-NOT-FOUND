package src;

import java.io.BufferedReader;
import java.io.File;

import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

/**
 * Handles all communication with the ILMU AI API using HttpURLConnection,
 * String-based JSON parsing (indexOf/substring), config.txt key loading, and ai_log.txt logging.
 */
public class AIHelper {
    private static final String API_URL = "https://api.ilmu.ai/v1/chat/completions";
    private static final String MODEL = "ilmu-mini-v3.3";
    private static final String CONFIG_PATH = "config.txt";
    private static final String LOG_PATH = "data/ai_log.txt";

    /**
     * Sends a prompt to ILMU Mini v3.3 and returns the plain-text response.
     * Throws AIServiceException if config.txt is missing/invalid or network fails.
     */
    public static String ask(String prompt) throws AIServiceException {
        String apiKey = loadApiKey();

        try {
            String jsonPayload = "{"
                    + "\"model\": \"" + MODEL + "\","
                    + "\"messages\": [{\"role\": \"user\", \"content\": \"" + escapeJson(prompt) + "\"}]"
                    + "}";

            URL url = URI.create(API_URL).toURL();
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(20000);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            conn.setDoOutput(true);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonPayload.getBytes(StandardCharsets.UTF_8));
            }

            int status = conn.getResponseCode();
            BufferedReader reader = new BufferedReader(new InputStreamReader(
                    status >= 200 && status < 300 ? conn.getInputStream() : conn.getErrorStream(),
                    StandardCharsets.UTF_8
            ));

            StringBuilder response = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                response.append(line);
            }
            reader.close();

            if (status < 200 || status >= 300) {
                throw new AIServiceException("ILMU API returned HTTP " + status + ".");
            }

            String reply = extractContent(response.toString()).trim();
            if (reply.isEmpty()) {
                throw new AIServiceException("ILMU API returned an empty response.");
            }

            logReply(prompt, reply);
            return reply;

        } catch (AIServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new AIServiceException("Unable to connect to ILMU AI service: " + e.getMessage(), e);
        }
    }

    private static String loadApiKey() throws AIServiceException {
        // Check environment variable first (for cloud hosting), then config.txt
        String envKey = System.getenv("ILMU_API_KEY");
        if (envKey != null && !envKey.trim().isEmpty()) {
            return envKey.trim();
        }

        File configFile = new File(CONFIG_PATH);
        if (!configFile.exists()) {
            throw new AIServiceException("config.txt not found. Please configure your ILMU API key.");
        }

        try (Scanner scanner = new Scanner(configFile, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.startsWith("API_KEY=")) {
                    String key = line.substring("API_KEY=".length()).trim();
                    if (key.isEmpty() || key.equals("PASTE_YOUR_ILMU_API_KEY_HERE")) {
                        throw new AIServiceException("API_KEY in config.txt is blank or still set to placeholder.");
                    }
                    return key;
                }
            }
        } catch (IOException e) {
            throw new AIServiceException("Unable to open config.txt.", e);
        }

         throw new AIServiceException("API_KEY entry missing inside config.txt.");
    }

    private static void logReply(String prompt, String reply) {
        try (PrintWriter out = new PrintWriter(new FileWriter(LOG_PATH, StandardCharsets.UTF_8, true))) {
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            out.println("[" + timestamp + "]");
            out.println("PROMPT: " + prompt.replace("\n", " "));
            out.println("AI REPLY: " + reply.replace("\n", " "));
            out.println("--------------------------------------------------");
        } catch (IOException ignored) {
        }
    }

     private static String escapeJson(String text) {
        return text.replace("\\", "\\\\")
                   .replace("\"", "\\\"")
                   .replace("\n", "\\n")
                   .replace("\r", "");
    }

      /**
     * Parses the assistant's "content" field using String indexOf and substring only.
     */
    private static String extractContent(String json) {
        int contentKeyIndex = json.indexOf("\"content\"");
        if (contentKeyIndex == -1) {
            return json;
        }

        int colonIndex = json.indexOf(":", contentKeyIndex + 9);
        if (colonIndex == -1) {
            return json;
        }

        int startQuote = json.indexOf("\"", colonIndex + 1);
        if (startQuote == -1) {
            return json;
        }
        
        int endQuote = startQuote + 1;
        while (endQuote < json.length()) {
            endQuote = json.indexOf("\"", endQuote);
            if (endQuote == -1) {
                return json.substring(startQuote + 1);
            }
            int backslashCount = 0;
            int check = endQuote - 1;
            while (check > startQuote && json.charAt(check) == '\\') {
                backslashCount++;
                check--;
            }
             if (backslashCount % 2 == 0) {
                break;
            }
            endQuote++;
        }

         String extracted = json.substring(startQuote + 1, endQuote);
        return extracted.replace("\\n", "\n")
                        .replace("\\r", "")
                        .replace("\\t", "\t")
                        .replace("\\\"", "\"")
                        .replace("\\\\", "\\");
    }
}
        
          

                
        
        
