package src;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Scanner;

public class Main {
    private static final String CAFES_FILE = "data/cafes.txt";
    private static final String REVIEWS_FILE = "data/reviews.txt";
    private static final String REPORT_FILE = "data/budget_report.txt";
    private static final String HIGH_ADMIN_USER = "highadmin";
    private static final String HIGH_ADMIN_PASS = "umadmin2026";
    private static final long MIN_STUDENT_MATRIC = 25000000L;
    private static final long MAX_STUDENT_MATRIC = 26999999L;
    private static final int MAX_CAFES = 60;

    private static final String[] cafeNames = new String[MAX_CAFES];
    private static final String[] cafeLocations = new String[MAX_CAFES];
    private static final double[] cafeMinPrices = new double[MAX_CAFES];
    private static final double[] cafeMaxPrices = new double[MAX_CAFES];
    private static final String[] cafeTypes = new String[MAX_CAFES];
    private static final String[] cafeStatuses = new String[MAX_CAFES];
    private static final String[] cafeNotes = new String[MAX_CAFES];
    private static final String[] cafeMenus = new String[MAX_CAFES];
    private static final String[] cafeAdminUsers = new String[MAX_CAFES];
    private static final String[] cafeAdminPasses = new String[MAX_CAFES];
    private static int cafeCount = 0;

    public static void main(String[] args) throws IOException {
        loadCafesFromFile();

        int port = 8080;
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.trim().isEmpty()) {
            try {
                port = Integer.parseInt(envPort.trim());
            } catch (NumberFormatException ignored) {
            }
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/api/login", Main::handleLogin);
        server.createContext("/api/status", Main::handleStatus);
        server.createContext("/api/cafes", Main::handleCafesList);
        server.createContext("/api/recommend", Main::handleRecommend);
        server.createContext("/api/saveReport", Main::handleSaveReport);
        server.createContext("/api/reviews", Main::handleGetReviews);
        server.createContext("/api/addReview", Main::handleAddReview);
        server.createContext("/api/admin/status", Main::handleAdminStatus);
        server.createContext("/api/admin/menu/add", Main::handleAdminMenuAdd);
        server.createContext("/api/admin/menu/delete", Main::handleAdminMenuDelete);
        server.createContext("/api/admin/add", Main::handleAdminAddCafe);
        server.createContext("/api/admin/delete", Main::handleAdminDeleteCafe);

        // Admin AI Endpoints
        server.createContext("/api/admin/ai/reviews", Main::handleAdminAiReviews);
        server.createContext("/api/admin/ai/pricing", Main::handleAdminAiPricing);
        server.createContext("/api/admin/ai/notice", Main::handleAdminAiNotice);
        server.createContext("/api/admin/ai/campus-insights", Main::handleHighAdminCampusInsights);
        server.createContext("/api/admin/ai/suggest-menu", Main::handleHighAdminSuggestMenu);

        server.createContext("/", Main::handleStaticFiles);

        server.setExecutor(null);
        server.start();
        System.out.println("KafeCompass server running on port " + port);
    }

    private static void recalculatePriceRange(int idx) {
        String menuStr = cafeMenus[idx];
        if (menuStr == null || menuStr.trim().isEmpty()) {
            cafeMinPrices[idx] = 0.0;
            cafeMaxPrices[idx] = 0.0;
            return;
        }

        String[] items = menuStr.split(",");
        double min = Double.MAX_VALUE;
        double max = 0.0;
        boolean foundAny = false;

        for (int i = 0; i < items.length; i++) {
            String entry = items[i].trim();
            if (entry.isEmpty()) continue;

            int colonIdx = entry.lastIndexOf(':');
            if (colonIdx != -1 && colonIdx < entry.length() - 1) {
                try {
                    double price = Double.parseDouble(entry.substring(colonIdx + 1).trim());
                    if (price < min) min = price;
                    if (price > max) max = price;
                    foundAny = true;
                } catch (NumberFormatException ignored) {
                }
            }
        }

        if (foundAny) {
            cafeMinPrices[idx] = min;
            cafeMaxPrices[idx] = max;
        } else {
            cafeMinPrices[idx] = 0.0;
            cafeMaxPrices[idx] = 0.0;
        }
    }

    private static String formatCleanMenuList(String rawMenu) {
        if (rawMenu == null || rawMenu.trim().isEmpty()) {
            return "     • No menu items listed";
        }
        String[] parts = rawMenu.split(",");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String entry = parts[i].trim();
            if (entry.isEmpty()) continue;
            if (sb.length() > 0) sb.append("\n");

            int colonIdx = entry.lastIndexOf(':');
            if (colonIdx != -1 && colonIdx < entry.length() - 1) {
                String dish = entry.substring(0, colonIdx).trim();
                String priceStr = entry.substring(colonIdx + 1).trim();
                try {
                    double p = Double.parseDouble(priceStr);
                    sb.append(String.format(Locale.US, "     • %s — RM%.2f", dish, p));
                } catch (NumberFormatException e) {
                    sb.append("     • ").append(entry);
                }
            } else {
                sb.append("     • ").append(entry);
            }
        }
        return sb.toString();
    }

    private static String formatCompactMenuForAI(String rawMenu) {
        if (rawMenu == null || rawMenu.trim().isEmpty()) return "No items listed";
        String[] parts = rawMenu.split(",");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String entry = parts[i].trim();
            if (entry.isEmpty()) continue;
            if (sb.length() > 0) sb.append(", ");

            int colonIdx = entry.lastIndexOf(':');
            if (colonIdx != -1 && colonIdx < entry.length() - 1) {
                String dish = entry.substring(0, colonIdx).trim();
                String priceStr = entry.substring(colonIdx + 1).trim();
                try {
                    double p = Double.parseDouble(priceStr);
                    sb.append(dish).append(String.format(Locale.US, " (RM%.2f)", p));
                } catch (NumberFormatException e) {
                    sb.append(entry);
                }
            } else {
                sb.append(entry);
            }
        }
        return sb.toString();
    }

    private static synchronized void loadCafesFromFile() {
        cafeCount = 0;
        File file = new File(CAFES_FILE);
        if (!file.exists()) {
            return;
        }

        try (Scanner scanner = new Scanner(file, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine() && cafeCount < MAX_CAFES) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty()) continue;

                String[] p = line.split("\\|");
                if (p.length >= 10) {
                    cafeNames[cafeCount] = p[0].trim();
                    cafeLocations[cafeCount] = p[1].trim();
                    cafeMinPrices[cafeCount] = parseDoubleSafe(p[2], 5.0);
                    cafeMaxPrices[cafeCount] = parseDoubleSafe(p[3], 10.0);
                    cafeTypes[cafeCount] = p[4].trim();
                    cafeStatuses[cafeCount] = p[5].trim();
                    cafeNotes[cafeCount] = p[6].trim();
                    cafeMenus[cafeCount] = p[7].trim();
                    cafeAdminUsers[cafeCount] = p[8].trim();
                    cafeAdminPasses[cafeCount] = p[9].trim();
                    recalculatePriceRange(cafeCount);
                    cafeCount++;
                } else if (p.length >= 9) {
                    cafeNames[cafeCount] = p[0].trim();
                    cafeLocations[cafeCount] = p[1].trim();
                    double singlePrice = parseDoubleSafe(p[2], 6.0);
                    cafeMinPrices[cafeCount] = singlePrice;
                    cafeMaxPrices[cafeCount] = singlePrice;
                    cafeTypes[cafeCount] = p[3].trim();
                    cafeStatuses[cafeCount] = p[4].trim();
                    cafeNotes[cafeCount] = p[5].trim();
                    cafeMenus[cafeCount] = p[6].trim();
                    cafeAdminUsers[cafeCount] = p[7].trim();
                    cafeAdminPasses[cafeCount] = p[8].trim();
                    cafeCount++;
                }
            }
        } catch (Exception e) {
            System.err.println("Error loading cafes.txt: " + e.getMessage());
        }
    }

    private static synchronized void saveCafesToFile() {
        File file = new File(CAFES_FILE);
        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }
        try (PrintWriter out = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8, false))) {
            for (int i = 0; i < cafeCount; i++) {
                out.printf(Locale.US, "%s|%s|%.2f|%.2f|%s|%s|%s|%s|%s|%s%n",
                        cafeNames[i],
                        cafeLocations[i],
                        cafeMinPrices[i],
                        cafeMaxPrices[i],
                        cafeTypes[i],
                        cafeStatuses[i],
                        cafeNotes[i],
                        cafeMenus[i],
                        cafeAdminUsers[i],
                        cafeAdminPasses[i]);
            }
        } catch (IOException e) {
            System.err.println("Error saving cafes.txt: " + e.getMessage());
        }
    }

    private static int findCafeIndexByName(String name) {
        if (name == null) return -1;
        for (int i = 0; i < cafeCount; i++) {
            if (cafeNames[i].equalsIgnoreCase(name.trim())) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isValidStudentMatric(String matric) {
        if (matric == null || !matric.matches("\\d{8}")) {
            return false;
        }
        try {
            long id = Long.parseLong(matric);
            return id >= MIN_STUDENT_MATRIC && id <= MAX_STUDENT_MATRIC;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static void handleLogin(HttpExchange ex) throws IOException {
        String query = ex.getRequestURI().getRawQuery();
        String matric = getParam(query, "matric");
        String password = getParam(query, "password");

        if (matric.isEmpty()) {
            sendText(ex, 200, "ERR|Please enter a valid UM matric number (25000000-26999999) or admin username.");
            return;
        }

        if (matric.equalsIgnoreCase(HIGH_ADMIN_USER)) {
            if (password.isEmpty()) {
                sendText(ex, 200, "NEED_PASSWORD|High Admin Account");
            } else if (password.equals(HIGH_ADMIN_PASS)) {
                sendText(ex, 200, "OK|HIGH_ADMIN|ALL");
            } else {
                sendText(ex, 200, "ERR|Invalid High Admin password.");
            }
            return;
        }

        for (int i = 0; i < cafeCount; i++) {
            if (matric.equalsIgnoreCase(cafeAdminUsers[i])) {
                if (password.isEmpty()) {
                    sendText(ex, 200, "NEED_PASSWORD|" + cafeNames[i] + " Admin");
                } else if (password.equals(cafeAdminPasses[i])) {
                    sendText(ex, 200, "OK|CAFE_ADMIN|" + cafeNames[i]);
                } else {
                    sendText(ex, 200, "ERR|Invalid password for " + cafeNames[i] + ".");
                }
                return;
            }
        }

        if (isValidStudentMatric(matric)) {
            sendText(ex, 200, "OK|STUDENT|NONE");
        } else {
            sendText(ex, 200, "ERR|Invalid ID. Student matric number must be between 25000000 and 26999999.");
        }
    }

    private static void handleStatus(HttpExchange ex) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cafeCount; i++) {
            if (i > 0) sb.append("\n");
            sb.append(String.format(Locale.US, "%s|%s|%.2f|%.2f|%s|%s|%s|%s",
                    cafeNames[i],
                    cafeLocations[i],
                    cafeMinPrices[i],
                    cafeMaxPrices[i],
                    cafeTypes[i],
                    cafeStatuses[i],
                    cafeNotes[i],
                    cafeMenus[i]));
        }
        sendText(ex, 200, sb.toString());
    }

    private static void handleCafesList(HttpExchange ex) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cafeCount; i++) {
            if (i > 0) sb.append("|");
            sb.append(cafeNames[i]);
        }
        sendText(ex, 200, sb.toString());
    }

    private static String getReviewSummaryForCafe(String targetCafe) {
        File file = new File(REVIEWS_FILE);
        if (!file.exists()) {
            return "No reviews yet";
        }

        int totalStars = 0;
        int count = 0;
        String latestComment = "";

        try (Scanner scanner = new Scanner(file, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty()) continue;

                String[] parts = line.split("\\|", 4);
                if (parts.length >= 4 && parts[0].trim().equalsIgnoreCase(targetCafe.trim())) {
                    int stars = (int) parseDoubleSafe(parts[2], 0);
                    if (stars >= 1 && stars <= 5) {
                        totalStars += stars;
                        count++;
                        latestComment = parts[3].trim();
                    }
                }
            }
        } catch (Exception ignored) {
        }

        if (count == 0) {
            return "No reviews yet";
        }
        double avg = (double) totalStars / count;
        if (!latestComment.isEmpty()) {
            return String.format(Locale.US, "%.1f/5 stars (%d review%s, latest: \"%s\")",
                    avg, count, count > 1 ? "s" : "", latestComment);
        }
        return String.format(Locale.US, "%.1f/5 stars (%d review%s)",
                avg, count, count > 1 ? "s" : "");
    }

    // Collects all individual student reviews for a specific cafe from data/reviews.txt
    private static String getAllReviewsTextForCafe(String targetCafe) {
        File file = new File(REVIEWS_FILE);
        if (!file.exists()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        int idx = 0;
        try (Scanner scanner = new Scanner(file, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty()) continue;

                String[] parts = line.split("\\|", 4);
                if (parts.length >= 4 && parts[0].trim().equalsIgnoreCase(targetCafe.trim())) {
                    idx++;
                    sb.append(String.format(Locale.US, "%d) Student %s rated %s/5: \"%s\"\n",
                            idx, parts[1].trim(), parts[2].trim(), parts[3].trim()));
                }
            }
        } catch (Exception ignored) {
        }
        return sb.toString().trim();
    }

    // Summarizes student weekly budgets and food preferences from data/budget_report.txt
    private static String getRecentDemandSummary() {
        File file = new File(REPORT_FILE);
        if (!file.exists()) {
            return "No saved student weekly budget reports yet (typical UM student target is RM90-RM110/week, RM6.50-RM7.50/meal).";
        }

        StringBuilder sb = new StringBuilder();
        int count = 0;
        try (Scanner scanner = new Scanner(file, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.startsWith("Weekly Budget:")) {
                    count++;
                    if (count <= 15) {
                        sb.append("- ").append(line).append("\n");
                    }
                }
            }
        } catch (Exception ignored) {
        }

        if (count == 0) {
            return "No saved student weekly budget reports yet (typical UM student target is RM90-RM110/week, RM6.50-RM7.50/meal).";
        }
        return "Total saved student search logs: " + count + "\nRecent student budget & food searches:\n" + sb.toString().trim();
    }

    private static void handleRecommend(HttpExchange ex) throws IOException {
        String query = ex.getRequestURI().getRawQuery();
        String matric = getParam(query, "matric");
        double weeklyBudget = parseDoubleSafe(getParam(query, "weeklyBudget"), 105.0);
        int mealsPerDay = (int) parseDoubleSafe(getParam(query, "mealsPerDay"), 2);
        if (mealsPerDay < 1) mealsPerDay = 1;
        String preference = getParam(query, "preference").toLowerCase();

        double maxPerMeal = weeklyBudget / (mealsPerDay * 7.0);

        StringBuilder matchedDisplay = new StringBuilder();
        StringBuilder aiCafeContext = new StringBuilder();
        int matchCount = 0;

        for (int i = 0; i < cafeCount; i++) {
            if (!"OPEN".equalsIgnoreCase(cafeStatuses[i])) continue;
            if (cafeMinPrices[i] > maxPerMeal) continue;

            if (!preference.isEmpty()) {
                String combined = (cafeNames[i] + " " + cafeLocations[i] + " " + cafeMenus[i] + " " + cafeTypes[i]).toLowerCase();
                if (!combined.contains(preference)) {
                    continue;
                }
            }

            matchCount++;
            String cleanMenuBullets = formatCleanMenuList(cafeMenus[i]);
            String compactMenuAI = formatCompactMenuForAI(cafeMenus[i]);
            String reviewSummary = getReviewSummaryForCafe(cafeNames[i]);

            if (matchCount > 1) {
                matchedDisplay.append("\n");
            }
            matchedDisplay.append(String.format(Locale.US,
                    "%d. %s [%s]\n   Budget Range : RM%.2f - RM%.2f\n   Rating       : %s\n   Menu Items   :\n%s\n",
                    matchCount, cafeNames[i], cafeTypes[i], cafeMinPrices[i], cafeMaxPrices[i], reviewSummary, cleanMenuBullets));

            aiCafeContext.append(String.format(Locale.US,
                    "- %s (%s, %s) | Budget Range: RM%.2f - RM%.2f | Student Reviews: %s | Priced Menu: %s\n",
                    cafeNames[i], cafeTypes[i], cafeLocations[i], cafeMinPrices[i], cafeMaxPrices[i], reviewSummary, compactMenuAI));
        }

        if (matchCount == 0) {
            sendText(ex, 200, String.format(Locale.US,
                    "NONE###SPLIT###No open UM cafes matched your RM%.2f per-meal budget%s.",
                    maxPerMeal,
                    preference.isEmpty() ? "" : " and preference '" + preference + "'"));
            return;
        }

        String prompt = String.format(Locale.US,
                "Student ID: %s\nWeekly Budget: RM%.2f (%d meals/day -> max RM%.2f per meal)\nFood Preference: %s\n\nMatching Open UM Cafes:\n%s",
                matric,
                weeklyBudget,
                mealsPerDay,
                maxPerMeal,
                preference.isEmpty() ? "Any" : preference,
                aiCafeContext.toString());

        String aiReply;
        try {
            aiReply = AIHelper.ask(prompt);
        } catch (AIServiceException e) {
            aiReply = String.format(Locale.US,
                    "Offline Fallback (%s): Choose any of the open UM cafes listed above to stay within your RM%.2f per-meal limit.",
                    e.getMessage(), maxPerMeal);
        }

        sendText(ex, 200, "OK###SPLIT###" + matchedDisplay.toString().trim() + "###SPLIT###" + aiReply);
    }

    private static void handleSaveReport(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String matric = getParam(body, "matric");
        String weeklyBudget = getParam(body, "weeklyBudget");
        String mealsPerDay = getParam(body, "mealsPerDay");
        String preference = getParam(body, "preference");
        String matched = getParam(body, "matched");
        String advice = getParam(body, "advice");

        File file = new File(REPORT_FILE);
        if (file.getParentFile() != null) file.getParentFile().mkdirs();

        try (PrintWriter out = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8, true))) {
            String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
            out.println("=== KafeCompass Weekly Budget Report (" + ts + ") ===");
            out.println("Student Matric: " + matric);
            out.println("Weekly Budget: RM" + weeklyBudget + " | Meals/Day: " + mealsPerDay + " | Preference: " + (preference.isEmpty() ? "Any" : preference));
            out.println("\nMatching Open Cafes:\n" + matched);
            out.println("\nAI Advisor Recommendation:\n" + advice);
            out.println("========================================================\n");
            sendText(ex, 200, "OK");
        } catch (IOException e) {
            sendText(ex, 200, "Failed to save report: " + e.getMessage());
        }
    }

    private static void handleGetReviews(HttpExchange ex) throws IOException {
        File file = new File(REVIEWS_FILE);
        if (!file.exists()) {
            sendText(ex, 200, "");
            return;
        }

        StringBuilder sb = new StringBuilder();
        try (Scanner scanner = new Scanner(file, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty()) continue;

                String[] parts = line.split("\\|", 4);
                if (parts.length >= 4) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(parts[0].trim()).append("|")
                      .append(parts[1].trim()).append("|")
                      .append(parts[2].trim()).append("|")
                      .append(parts[3].trim());
                }
            }
        }
        sendText(ex, 200, sb.toString());
    }

    private static synchronized void handleAddReview(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe").replace("|", " ").trim();
        String matric = getParam(body, "matric").replace("|", " ").trim();
        int rating = (int) parseDoubleSafe(getParam(body, "rating"), 5);
        if (rating < 1) rating = 1;
        if (rating > 5) rating = 5;
        String comment = getParam(body, "comment").replace("|", " ").replace("\n", " ").replace("\r", " ").trim();

        if (cafe.isEmpty() || comment.isEmpty()) {
            sendText(ex, 200, "Please select a cafe and enter a review comment.");
            return;
        }

        File file = new File(REVIEWS_FILE);
        if (file.getParentFile() != null) file.getParentFile().mkdirs();

        boolean needsLeadingNewline = false;
        if (file.exists() && file.length() > 0) {
            byte[] existing = Files.readAllBytes(file.toPath());
            byte lastByte = existing[existing.length - 1];
            if (lastByte != '\n' && lastByte != '\r') {
                needsLeadingNewline = true;
            }
        }

        try (PrintWriter out = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8, true))) {
            if (needsLeadingNewline) {
                out.println();
            }
            out.printf("%s|%s|%d|%s%n", cafe, matric, rating, comment);
            sendText(ex, 200, "OK");
        } catch (IOException e) {
            sendText(ex, 200, "Error saving review: " + e.getMessage());
        }
    }

    private static synchronized void handleAdminStatus(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String status = getParam(body, "status").toUpperCase();
        String note = getParam(body, "note");
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        int idx = findCafeIndexByName(cafe);
        if (idx == -1) {
            sendText(ex, 200, "Cafe not found.");
            return;
        }
        if (!adminUser.equalsIgnoreCase(cafeAdminUsers[idx]) || !adminPass.equals(cafeAdminPasses[idx])) {
            sendText(ex, 200, "Unauthorized admin credentials for " + cafe);
            return;
        }

        cafeStatuses[idx] = status;
        cafeNotes[idx] = note;
        saveCafesToFile();
        sendText(ex, 200, "OK");
    }

    private static synchronized void handleAdminMenuAdd(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String item = getParam(body, "item").replace(",", " ").replace(":", " ").replace("|", " ").trim();
        double price = parseDoubleSafe(getParam(body, "price"), -1.0);
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        int idx = findCafeIndexByName(cafe);
        if (idx == -1) {
            sendText(ex, 200, "Cafe not found.");
            return;
        }
        if (!adminUser.equalsIgnoreCase(cafeAdminUsers[idx]) || !adminPass.equals(cafeAdminPasses[idx])) {
            sendText(ex, 200, "Unauthorized admin credentials.");
            return;
        }
        if (item.isEmpty() || price <= 0) {
            sendText(ex, 200, "Please enter a valid dish name and price greater than RM0.00.");
            return;
        }

        String formattedEntry = String.format(Locale.US, "%s:%.2f", item, price);
        if (cafeMenus[idx].isEmpty()) {
            cafeMenus[idx] = formattedEntry;
        } else {
            cafeMenus[idx] = cafeMenus[idx] + "," + formattedEntry;
        }

        recalculatePriceRange(idx);
        saveCafesToFile();
        sendText(ex, 200, String.format(Locale.US, "OK|%.2f|%.2f", cafeMinPrices[idx], cafeMaxPrices[idx]));
    }

    private static synchronized void handleAdminMenuDelete(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String targetEntry = getParam(body, "item").trim();
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        int idx = findCafeIndexByName(cafe);
        if (idx == -1) {
            sendText(ex, 200, "Cafe not found.");
            return;
        }
        if (!adminUser.equalsIgnoreCase(cafeAdminUsers[idx]) || !adminPass.equals(cafeAdminPasses[idx])) {
            sendText(ex, 200, "Unauthorized admin credentials.");
            return;
        }

        String[] currentItems = cafeMenus[idx].split(",");
        if (currentItems.length <= 1) {
            sendText(ex, 200, "Cannot delete the last remaining menu item. Add another dish first.");
            return;
        }

        StringBuilder updatedMenu = new StringBuilder();
        boolean removed = false;
        for (int i = 0; i < currentItems.length; i++) {
            String entry = currentItems[i].trim();
            if (entry.isEmpty()) continue;
            if (!removed && entry.equalsIgnoreCase(targetEntry)) {
                removed = true;
                continue;
            }
            if (updatedMenu.length() > 0) updatedMenu.append(",");
            updatedMenu.append(entry);
        }

        cafeMenus[idx] = updatedMenu.toString();
        recalculatePriceRange(idx);
        saveCafesToFile();
        sendText(ex, 200, String.format(Locale.US, "OK|%.2f|%.2f", cafeMinPrices[idx], cafeMaxPrices[idx]));
    }

    private static synchronized void handleAdminAddCafe(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        if (!adminUser.equalsIgnoreCase(HIGH_ADMIN_USER) || !adminPass.equals(HIGH_ADMIN_PASS)) {
            sendText(ex, 200, "Unauthorized: High Admin credentials required.");
            return;
        }
        if (cafeCount >= MAX_CAFES) {
            sendText(ex, 200, "Maximum cafe capacity reached.");
            return;
        }

        String name = getParam(body, "name").replace("|", " ").trim();
        String location = getParam(body, "location").replace("|", " ").trim();
        double defaultPrice = parseDoubleSafe(getParam(body, "price"), 6.50);
        String type = getParam(body, "type").toUpperCase();
        String rawMenu = getParam(body, "menu").replace("|", " ").trim();
        String note = getParam(body, "note").replace("|", " ").trim();
        String newAdminUser = getParam(body, "newAdminUser").replace("|", "").trim();
        String newAdminPass = getParam(body, "newAdminPass").replace("|", "").trim();

        String[] menuParts = rawMenu.split(",");
        StringBuilder pricedMenu = new StringBuilder();
        for (int i = 0; i < menuParts.length; i++) {
            String m = menuParts[i].trim();
            if (m.isEmpty()) continue;
            if (pricedMenu.length() > 0) pricedMenu.append(",");
            if (m.contains(":")) {
                pricedMenu.append(m);
            } else {
                pricedMenu.append(String.format(Locale.US, "%s:%.2f", m, defaultPrice));
            }
        }

        cafeNames[cafeCount] = name;
        cafeLocations[cafeCount] = location;
        cafeTypes[cafeCount] = type;
        cafeStatuses[cafeCount] = "OPEN";
        cafeNotes[cafeCount] = note;
        cafeMenus[cafeCount] = pricedMenu.toString();
        cafeAdminUsers[cafeCount] = newAdminUser;
        cafeAdminPasses[cafeCount] = newAdminPass;
        recalculatePriceRange(cafeCount);
        cafeCount++;

        saveCafesToFile();
        sendText(ex, 200, "OK");
    }

    private static synchronized void handleAdminDeleteCafe(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        if (!adminUser.equalsIgnoreCase(HIGH_ADMIN_USER) || !adminPass.equals(HIGH_ADMIN_PASS)) {
            sendText(ex, 200, "Unauthorized: High Admin credentials required.");
            return;
        }

        String target = getParam(body, "cafe");
        int idx = findCafeIndexByName(target);
        if (idx == -1) {
            sendText(ex, 200, "Cafe not found.");
            return;
        }

        for (int i = idx; i < cafeCount - 1; i++) {
            cafeNames[i] = cafeNames[i + 1];
            cafeLocations[i] = cafeLocations[i + 1];
            cafeMinPrices[i] = cafeMinPrices[i + 1];
            cafeMaxPrices[i] = cafeMaxPrices[i + 1];
            cafeTypes[i] = cafeTypes[i + 1];
            cafeStatuses[i] = cafeStatuses[i + 1];
            cafeNotes[i] = cafeNotes[i + 1];
            cafeMenus[i] = cafeMenus[i + 1];
            cafeAdminUsers[i] = cafeAdminUsers[i + 1];
            cafeAdminPasses[i] = cafeAdminPasses[i + 1];
        }
        cafeCount--;

        saveCafesToFile();
        sendText(ex, 200, "OK");
    }

    // =========================================================================
    // ADMIN AI FEATURE 1: Student Review Sentiment & Action Advisor (Cafe Admin)
    // =========================================================================
    private static void handleAdminAiReviews(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        int idx = findCafeIndexByName(cafe);
        if (idx == -1) {
            sendText(ex, 200, "ERR|Cafe not found.");
            return;
        }
        if (!adminUser.equalsIgnoreCase(cafeAdminUsers[idx]) || !adminPass.equals(cafeAdminPasses[idx])) {
            sendText(ex, 200, "ERR|Unauthorized admin credentials.");
            return;
        }

        String allReviews = getAllReviewsTextForCafe(cafeNames[idx]);
        if (allReviews.isEmpty()) {
            sendText(ex, 200, "OK|No student reviews recorded yet for " + cafeNames[idx] + ".\n\n"
                    + "Quick Tips to Attract Your First Reviews:\n"
                    + "• Offer a clear RM5.00 - RM6.00 student budget combo during lunch peak hours.\n"
                    + "• Keep your Live Status Note updated daily so students know when fresh dishes are ready.");
            return;
        }

        String sysPrompt = "You are KafeCompass Stall Coach, an advisor for Universiti Malaya residential and faculty cafe operators. "
                + "Do NOT use markdown asterisks (*) or hashes (#). Use plain text with clean bullet points (•). "
                + "Analyze the student reviews for this cafe and structure your response into three short sections:\n\n"
                + "What Students Love\n"
                + "• [1-2 short bullets summarizing positive feedback]\n\n"
                + "Areas to Improve\n"
                + "• [1-2 short bullets highlighting complaints, crowding, or missing options—or note zero complaints if all ratings are 4-5 stars]\n\n"
                + "Recommended Action Plan\n"
                + "• [2 concrete, low-cost actions the cafe manager can take this week]";

        String userPrompt = String.format(Locale.US,
                "Cafe Name: %s (%s)\nCurrent Menu: %s\nSummary: %s\n\nIndividual Student Reviews:\n%s",
                cafeNames[idx], cafeTypes[idx], formatCompactMenuForAI(cafeMenus[idx]),
                getReviewSummaryForCafe(cafeNames[idx]), allReviews);

        try {
            String reply = AIHelper.ask(sysPrompt, userPrompt);
            sendText(ex, 200, "OK|" + reply);
        } catch (AIServiceException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    // =========================================================================
    // ADMIN AI FEATURE 2: Budget-Menu & Pricing Optimizer (Cafe Admin)
    // =========================================================================
    private static void handleAdminAiPricing(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        int idx = findCafeIndexByName(cafe);
        if (idx == -1) {
            sendText(ex, 200, "ERR|Cafe not found.");
            return;
        }
        if (!adminUser.equalsIgnoreCase(cafeAdminUsers[idx]) || !adminPass.equals(cafeAdminPasses[idx])) {
            sendText(ex, 200, "ERR|Unauthorized admin credentials.");
            return;
        }

        String demandContext = getRecentDemandSummary();
        String sysPrompt = "You are KafeCompass Menu & Pricing Strategist for Universiti Malaya campus cafes. "
                + "Do NOT use markdown asterisks (*) or hashes (#). Use plain text with clean bullet points (•). "
                + "Analyze the cafe's current menu prices and budget range against UM student budget trends. "
                + "Structure your reply into three short sections:\n\n"
                + "Current Price Competitiveness\n"
                + "• [1-2 bullets evaluating whether their minimum and maximum dish prices fit typical RM6.00 - RM7.50 student meal limits]\n\n"
                + "Suggested New Student Combos\n"
                + "• [Suggest 2 specific Malaysian campus dishes in Malay (English) format with exact RM prices to add to their menu]\n\n"
                + "Margin & Portion Tip\n"
                + "• [1 practical tip to keep food costs sustainable while attracting repeat student buyers]";

        String userPrompt = String.format(Locale.US,
                "Cafe: %s (%s, %s)\nCurrent Auto Budget Range: RM%.2f - RM%.2f\nCurrent Priced Menu: %s\nStudent Rating: %s\n\nCampus Student Budget Demand Data:\n%s",
                cafeNames[idx], cafeTypes[idx], cafeLocations[idx],
                cafeMinPrices[idx], cafeMaxPrices[idx],
                formatCompactMenuForAI(cafeMenus[idx]),
                getReviewSummaryForCafe(cafeNames[idx]),
                demandContext);

        try {
            String reply = AIHelper.ask(sysPrompt, userPrompt);
            sendText(ex, 200, "OK|" + reply);
        } catch (AIServiceException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    // =========================================================================
    // ADMIN AI FEATURE 3: Smart Notice & Promo Drafter (Cafe Admin)
    // =========================================================================
    private static void handleAdminAiNotice(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String scenario = getParam(body, "scenario");
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        int idx = findCafeIndexByName(cafe);
        if (idx == -1) {
            sendText(ex, 200, "ERR|Cafe not found.");
            return;
        }
        if (!adminUser.equalsIgnoreCase(cafeAdminUsers[idx]) || !adminPass.equals(cafeAdminPasses[idx])) {
            sendText(ex, 200, "ERR|Unauthorized admin credentials.");
            return;
        }

        String sysPrompt = "You write short, clear, friendly live status notices for Universiti Malaya campus cafes. "
                + "Return ONLY a single sentence (maximum 18 words) with NO quotes, NO markdown, and NO prefixes. "
                + "Make it helpful and specific to the cafe's menu or situation.";

        String userPrompt = String.format(Locale.US,
                "Cafe: %s\nMenu: %s\nScenario: %s\nWrite a 1-sentence live status notice for students.",
                cafeNames[idx], formatCompactMenuForAI(cafeMenus[idx]), scenario);

        try {
            String reply = AIHelper.ask(sysPrompt, userPrompt).replace("\n", " ").trim();
            sendText(ex, 200, "OK|" + reply);
        } catch (AIServiceException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    // =========================================================================
    // ADMIN AI FEATURE 4: Campus-Wide Dining Gap & Demand Analyzer (High Admin)
    // =========================================================================
    private static void handleHighAdminCampusInsights(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        if (!adminUser.equalsIgnoreCase(HIGH_ADMIN_USER) || !adminPass.equals(HIGH_ADMIN_PASS)) {
            sendText(ex, 200, "ERR|Unauthorized: High Admin credentials required.");
            return;
        }

        StringBuilder directorySummary = new StringBuilder();
        for (int i = 0; i < cafeCount; i++) {
            directorySummary.append(String.format(Locale.US,
                    "- %s [%s] at %s | Range: RM%.2f-RM%.2f | Status: %s | Reviews: %s\n",
                    cafeNames[i], cafeTypes[i], cafeLocations[i],
                    cafeMinPrices[i], cafeMaxPrices[i], cafeStatuses[i],
                    getReviewSummaryForCafe(cafeNames[i])));
        }

        String sysPrompt = "You are KafeCompass Campus Dining Strategist advising Universiti Malaya student welfare administrators. "
                + "Do NOT use markdown asterisks (*) or hashes (#). Use plain text with clean bullet points (•). "
                + "Analyze all registered UM cafes and student budget reports, then output three concise sections:\n\n"
                + "Residential vs Faculty Price & Coverage Gaps\n"
                + "• [2 bullets comparing pricing and availability across residential colleges and academic faculties]\n\n"
                + "Student Demand & Rating Highlights\n"
                + "• [2 bullets summarizing student budget pressure and top/lowest rated areas]\n\n"
                + "Recommended Campus Actions\n"
                + "• [2 concrete recommendations for onboarding new stalls or adjusting meal subsidies]";

        String userPrompt = "Total Registered UM Eateries: " + cafeCount + "\n\n"
                + "Directory & Reviews:\n" + directorySummary.toString()
                + "\n" + getRecentDemandSummary();

        try {
            String reply = AIHelper.ask(sysPrompt, userPrompt);
            sendText(ex, 200, "OK|" + reply);
        } catch (AIServiceException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    // =========================================================================
    // ADMIN AI FEATURE 5: AI New Cafe Onboarding Assistant (High Admin)
    // =========================================================================
    private static void handleHighAdminSuggestMenu(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        if (!adminUser.equalsIgnoreCase(HIGH_ADMIN_USER) || !adminPass.equals(HIGH_ADMIN_PASS)) {
            sendText(ex, 200, "ERR|Unauthorized: High Admin credentials required.");
            return;
        }

        String name = getParam(body, "name");
        String location = getParam(body, "location");
        String type = getParam(body, "type");
        double basePrice = parseDoubleSafe(getParam(body, "price"), 6.50);

        if (name.isEmpty() || location.isEmpty()) {
            sendText(ex, 200, "ERR|Enter the new Cafe Name and Campus Location first so AI can tailor the menu.");
            return;
        }

        String sysPrompt = "You generate starter menus for new Universiti Malaya campus cafes. "
                + "Return ONLY two lines separated by a newline, with NO markdown, NO extra commentary, and NO pipe symbols (|):\n"
                + "Line 1: Exactly 5 realistic Malaysian student dishes formatted strictly as Malay Name (English Name):Price, Malay Name (English Name):Price (for example: Nasi Goreng Ayam (Chicken Fried Rice):6.50, Teh Ais (Iced Milk Tea):2.50).\n"
                + "Line 2: A short, welcoming 1-sentence initial status note (max 12 words).";

        String userPrompt = String.format(Locale.US,
                "New Cafe Name: %s\nLocation: %s\nCategory: %s\nTarget Average Dish Price: RM%.2f",
                name, location, type, basePrice);

        try {
            String reply = AIHelper.ask(sysPrompt, userPrompt).trim();
            String[] lines = reply.split("\n");
            String suggestedMenu = lines[0].replace("|", "").trim();
            String suggestedNote = (lines.length > 1 && !lines[1].trim().isEmpty())
                    ? lines[1].replace("|", "").trim()
                    : "Open for students with affordable daily sets";
            sendText(ex, 200, "OK|" + suggestedMenu + "|" + suggestedNote);
        } catch (AIServiceException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    private static void handleStaticFiles(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/") || path.isEmpty()) {
            path = "/index.html";
        }

        if (path.contains("..")) {
            sendText(ex, 403, "Forbidden");
            return;
        }

        File file = new File("public" + path);
        if (!file.exists() || file.isDirectory()) {
            sendText(ex, 404, "Not Found");
            return;
        }

        String contentType = "text/plain; charset=utf-8";
        if (path.endsWith(".html")) contentType = "text/html; charset=utf-8";
        else if (path.endsWith(".css")) contentType = "text/css; charset=utf-8";
        else if (path.endsWith(".js")) contentType = "application/javascript; charset=utf-8";
        else if (path.endsWith(".jpeg") || path.endsWith(".jpg")) contentType = "image/jpeg";
        else if (path.endsWith(".png")) contentType = "image/png";

        byte[] bytes = Files.readAllBytes(file.toPath());
        ex.getResponseHeaders().set("Content-Type", contentType);
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String getParam(String data, String key) {
        if (data == null || data.isEmpty()) return "";
        String[] pairs = data.split("&");
        for (int i = 0; i < pairs.length; i++) {
            int eq = pairs[i].indexOf('=');
            if (eq != -1) {
                String k = URLDecoder.decode(pairs[i].substring(0, eq), StandardCharsets.UTF_8);
                if (k.equals(key)) {
                    return URLDecoder.decode(pairs[i].substring(eq + 1), StandardCharsets.UTF_8);
                }
            }
        }
        return "";
    }

    private static double parseDoubleSafe(String val, double fallback) {
        try {
            return Double.parseDouble(val.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static void sendText(HttpExchange ex, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}