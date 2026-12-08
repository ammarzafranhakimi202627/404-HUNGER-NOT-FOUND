package src;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Scanner;

/**
 * KafeCompass main entry point.
 * Starts the Java backend HTTP server, which the HTML/JS web GUI talks to.
 * ALL business logic, plain-array storage, custom exceptions and file I/O
 * live in CafeManager; this class only translates between HTTP requests and
 * CafeManager method calls.
 */
public class Main {
    private static final String CAFES_FILE = "data/cafes.txt";
    private static final String REVIEWS_FILE = "data/reviews.txt";
    private static final String REPORT_FILE = "data/budget_report.txt";

    /** Single shared manager holding the plain CampusEatery[] and Review[] arrays. */
    private static final CafeManager manager = new CafeManager(CAFES_FILE, REVIEWS_FILE);

    public static void main(String[] args) throws IOException {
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
        System.out.println("Open the GUI at http://localhost:" + port);
    }

    // =========================================================================
    // LOGIN
    // =========================================================================

    /** Handles student and admin login via CafeManager, catching InvalidMatricException. */
    private static void handleLogin(HttpExchange ex) throws IOException {
        String query = ex.getRequestURI().getRawQuery();
        String matric = getParam(query, "matric");
        String password = getParam(query, "password");

        try {
            String result = manager.login(matric, password);
            if (result.startsWith("STUDENT|")) {
                sendText(ex, 200, "OK|STUDENT|NONE");
            } else if (result.startsWith("CAFE_ADMIN|") || result.startsWith("HIGH_ADMIN|")) {
                sendText(ex, 200, "OK|" + result);
            } else {
                sendText(ex, 200, result);
            }
        } catch (InvalidMatricException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    // =========================================================================
    // PUBLIC QUERIES
    // =========================================================================

    /** Returns the live status board of all cafes (delegates to CafeManager). */
    private static void handleStatus(HttpExchange ex) throws IOException {
        sendText(ex, 200, manager.getLiveStatusBoard());
    }

    /** Returns all cafe names for the frontend dropdowns. */
    private static void handleCafesList(HttpExchange ex) throws IOException {
        sendText(ex, 200, manager.getCafeNamesList());
    }

    /**
     * Budget advisor: enforces budget rules through CafeManager custom
     * exceptions, then asks the AI via AIHelper with an offline fallback.
     */
    private static void handleRecommend(HttpExchange ex) throws IOException {
        String query = ex.getRequestURI().getRawQuery();
        String matric = getParam(query, "matric");
        double weeklyBudget = parseDoubleSafe(getParam(query, "weeklyBudget"), 105.0);
        int mealsPerDay = (int) parseDoubleSafe(getParam(query, "mealsPerDay"), 2);
        String preference = getParam(query, "preference").toLowerCase();
        String drinkPreference = getParam(query, "drink").toLowerCase();

        try {
            double maxPerMeal = manager.calculateMaxMealPrice(weeklyBudget, mealsPerDay);
            String matchedDisplay = manager.filterOpenCafes(maxPerMeal, preference);
            String aiCafeContext = manager.buildAiCafeContext(maxPerMeal, preference);

            if (aiCafeContext.isEmpty()) {
                sendText(ex, 200, String.format(Locale.US,
                        "NONE###SPLIT###No open UM cafes matched your RM%.2f per-meal budget%s.",
                        maxPerMeal, preference.isEmpty() ? "" : " and preference '" + preference + "'"));
                return;
            }

            String prompt = String.format(Locale.US,
                    "Student ID: %s\nWeekly Budget: RM%.2f (%d meals/day -> max RM%.2f per meal)\nFood Preference: %s\nDrinks Preference: %s\n\nMatching Open UM Cafes:\n%s",
                    matric, weeklyBudget, mealsPerDay, maxPerMeal,
                    preference.isEmpty() ? "Any" : preference,
                    drinkPreference.isEmpty() ? "Any" : drinkPreference,
                    aiCafeContext);

            String aiReply;
            try {
                aiReply = AIHelper.ask(prompt);
            } catch (AIServiceException e) {
                aiReply = String.format(Locale.US,
                        "Offline Fallback (%s): Choose any of the open UM cafes listed above to stay within your RM%.2f per-meal limit.",
                        e.getMessage(), maxPerMeal);
            }

            sendText(ex, 200, "OK###SPLIT###" + matchedDisplay + "###SPLIT###" + aiReply);

        } catch (InvalidBudgetException | CafeNotFoundException e) {
            sendText(ex, 200, "NONE###SPLIT###" + e.getMessage());
        }
    }

    // =========================================================================
    // REPORT & REVIEWS
    // =========================================================================

    /** Saves a formatted weekly budget report through ReportGenerator. */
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

        try {
            ReportGenerator.saveWeeklyReport(REPORT_FILE, matric,
                    parseDoubleSafe(weeklyBudget, 0), (int) parseDoubleSafe(mealsPerDay, 2),
                    0, preference, matched, advice);
            sendText(ex, 200, "OK");
        } catch (IOException e) {
            sendText(ex, 200, "Failed to save report: " + e.getMessage());
        }
    }

    /** Returns all student reviews as raw pipe lines (from the Review[] array). */
    private static void handleGetReviews(HttpExchange ex) throws IOException {
        sendText(ex, 200, manager.getRawReviews());
    }

    /** Adds a student review through CafeManager (plain Review[] array + file). */
    private static void handleAddReview(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String matric = getParam(body, "matric");
        int rating = (int) parseDoubleSafe(getParam(body, "rating"), 5);
        String comment = getParam(body, "comment");

        String result = manager.addReview(cafe, matric, rating, comment);
        sendText(ex, 200, result);
    }

    // =========================================================================
    // ADMIN OPERATIONS (each maps CafeManager custom exceptions to replies)
    // =========================================================================

    /** Cafe Admin: update OPEN/CLOSED status and live note of their own cafe. */
    private static void handleAdminStatus(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        boolean isOpen = "OPEN".equalsIgnoreCase(getParam(body, "status").trim());
        String note = getParam(body, "note");
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        try {
            manager.updateShopStatus(cafe, isOpen, note, adminUser, adminPass);
            sendText(ex, 200, "OK");
        } catch (InvalidMatricException | CafeNotFoundException e) {
            sendText(ex, 200, e.getMessage());
        }
    }

    /** Cafe Admin: add a priced menu item to their own cafe. */
    private static void handleAdminMenuAdd(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String item = getParam(body, "item");
        double price = parseDoubleSafe(getParam(body, "price"), -1.0);
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        try {
            double[] range = manager.addMenuItem(cafe, item, price, adminUser, adminPass);
            sendText(ex, 200, String.format(Locale.US, "OK|%.2f|%.2f", range[0], range[1]));
        } catch (InvalidMatricException | InvalidBudgetException | CafeNotFoundException e) {
            sendText(ex, 200, e.getMessage());
        }
    }

    /** Cafe Admin: delete a menu item from their own cafe. */
    private static void handleAdminMenuDelete(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String item = getParam(body, "item");
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        try {
            double[] range = manager.deleteMenuItem(cafe, item, adminUser, adminPass);
            sendText(ex, 200, String.format(Locale.US, "OK|%.2f|%.2f", range[0], range[1]));
        } catch (InvalidMatricException | InvalidBudgetException | CafeNotFoundException e) {
            sendText(ex, 200, e.getMessage());
        }
    }

    /** High Admin: add a new campus eatery (ResidentialCafe or FacultyCafe object). */
    private static void handleAdminAddCafe(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String name = getParam(body, "name");
        String location = getParam(body, "location");
        String type = getParam(body, "type").toUpperCase();
        String rawMenu = getParam(body, "menu");
        double defaultPrice = parseDoubleSafe(getParam(body, "price"), 6.50);
        String note = getParam(body, "note");
        String newAdminUser = getParam(body, "newAdminUser");
        String newAdminPass = getParam(body, "newAdminPass");
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        try {
            manager.addEatery(name, location, type, rawMenu, defaultPrice, note,
                    newAdminUser, newAdminPass, adminUser, adminPass);
            sendText(ex, 200, "OK");
        } catch (InvalidMatricException | InvalidBudgetException e) {
            sendText(ex, 200, e.getMessage());
        }
    }

    /** High Admin: remove an eatery from the plain array. */
    private static void handleAdminDeleteCafe(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String target = getParam(body, "cafe");
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        try {
            manager.deleteEatery(target, adminUser, adminPass);
            sendText(ex, 200, "OK");
        } catch (InvalidMatricException | CafeNotFoundException e) {
            sendText(ex, 200, e.getMessage());
        }
    }

    // =========================================================================
    // ADMIN AI FEATURE 1: Student Review Sentiment & Action Advisor
    // =========================================================================

    /** Cafe Admin AI: analyzes their own cafe's reviews and suggests actions. */
    private static void handleAdminAiReviews(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        try {
            manager.authenticateAdmin(adminUser, adminPass);
            int idx = manager.findEateryIndexByName(cafe);
            if (idx == -1) {
                sendText(ex, 200, "ERR|Cafe not found.");
                return;
            }

            var eatery = manager.getEatery(idx);
            String allReviews = manager.getAllReviewsTextForCafe(eatery.getName());
            if (allReviews.isEmpty()) {
                sendText(ex, 200, "OK|No student reviews recorded yet for " + eatery.getName() + ".\n\n"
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
                    eatery.getName(), eatery.getEateryType(),
                    CafeManager.formatCompactMenuForAI(eatery.getMenuItems()),
                    manager.getReviewSummaryForCafe(eatery.getName()), allReviews);

            sendText(ex, 200, "OK|" + AIHelper.ask(sysPrompt, userPrompt));
        } catch (InvalidMatricException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        } catch (AIServiceException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    // =========================================================================
    // ADMIN AI FEATURE 2: Budget-Menu & Pricing Optimizer
    // =========================================================================

    /** Cafe Admin AI: pricing advice based on their menu and campus demand data. */
    private static void handleAdminAiPricing(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String cafe = getParam(body, "cafe");
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        try {
            manager.authenticateAdmin(adminUser, adminPass);
            int idx = manager.findEateryIndexByName(cafe);
            if (idx == -1) {
                sendText(ex, 200, "ERR|Cafe not found.");
                return;
            }

            var eatery = manager.getEatery(idx);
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
                    eatery.getName(), eatery.getEateryType(), eatery.getLocation(),
                    eatery.getMinPrice(), eatery.getMaxPrice(),
                    CafeManager.formatCompactMenuForAI(eatery.getMenuItems()),
                    manager.getReviewSummaryForCafe(eatery.getName()),
                    CafeManager.getRecentDemandSummary(REPORT_FILE));

            sendText(ex, 200, "OK|" + AIHelper.ask(sysPrompt, userPrompt));
        } catch (InvalidMatricException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        } catch (AIServiceException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    // =========================================================================
    // ADMIN AI FEATURE 3: Smart Notice & Promo Drafter
    // =========================================================================

    /** Cafe Admin AI: drafts a one-sentence live status notice for students. */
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

        try {
            manager.authenticateAdmin(adminUser, adminPass);
            int idx = manager.findEateryIndexByName(cafe);
            if (idx == -1) {
                sendText(ex, 200, "ERR|Cafe not found.");
                return;
            }

            var eatery = manager.getEatery(idx);
            String sysPrompt = "You write short, clear, friendly live status notices for Universiti Malaya campus cafes. "
                    + "The admin may type their idea in Malay or English. You MUST return the notice in BOTH languages: "
                    + "first the English version, then the Malay (Bahasa Melayu) version on a second line. "
                    + "Each version must be a single sentence (maximum 18 words) with NO quotes, NO markdown, NO numbering and NO prefixes. "
                    + "Make it helpful and specific to the cafe's menu or situation. "
                    + "Example output format:\nSold out for dinner today, reopening tomorrow at 8 AM.\nHabis untuk makan malam hari ini, buka semula esok pukul 8 pagi.";

            String userPrompt = String.format(Locale.US,
                    "Cafe: %s\nMenu: %s\nAdmin's idea (Malay or English): %s\nWrite the live status notice for students in both English and Malay.",
                    eatery.getName(), CafeManager.formatCompactMenuForAI(eatery.getMenuItems()), scenario);

            String reply = AIHelper.ask(sysPrompt, userPrompt).trim();
            sendText(ex, 200, "OK|" + reply);
        } catch (InvalidMatricException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        } catch (AIServiceException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    // =========================================================================
    // ADMIN AI FEATURE 4: Campus-Wide Dining Gap & Demand Analyzer (High Admin)
    // =========================================================================

    /** High Admin AI: analyzes the whole campus directory and demand data. */
    private static void handleHighAdminCampusInsights(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");

        try {
            String auth = manager.authenticateAdmin(adminUser, adminPass);
            if (!auth.startsWith("HIGH_ADMIN|")) {
                sendText(ex, 200, "ERR|Unauthorized: High Admin credentials required.");
                return;
            }

            StringBuilder directorySummary = new StringBuilder();
            for (int i = 0; i < manager.getEateryCount(); i++) {
                var c = manager.getEatery(i);
                directorySummary.append(String.format(Locale.US,
                        "- %s [%s] at %s | Range: RM%.2f-RM%.2f | Status: %s | Reviews: %s%n",
                        c.getName(), c.getEateryType(), c.getLocation(),
                        c.getMinPrice(), c.getMaxPrice(), c.isOpen() ? "OPEN" : "CLOSED",
                        manager.getReviewSummaryForCafe(c.getName())));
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

            String userPrompt = "Total Registered UM Eateries: " + manager.getEateryCount() + "\n\n"
                    + "Directory & Reviews:\n" + directorySummary
                    + "\n" + CafeManager.getRecentDemandSummary(REPORT_FILE);

            sendText(ex, 200, "OK|" + AIHelper.ask(sysPrompt, userPrompt));
        } catch (InvalidMatricException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        } catch (AIServiceException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    // =========================================================================
    // ADMIN AI FEATURE 5: AI New Cafe Onboarding Assistant (High Admin)
    // =========================================================================

    /** High Admin AI: suggests a starter menu and status note for a new eatery. */
    private static void handleHighAdminSuggestMenu(HttpExchange ex) throws IOException {
        if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
            sendText(ex, 405, "Method Not Allowed");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String adminUser = getParam(body, "adminUser");
        String adminPass = getParam(body, "adminPass");
        String name = getParam(body, "name");
        String location = getParam(body, "location");
        String type = getParam(body, "type");
        double basePrice = parseDoubleSafe(getParam(body, "price"), 6.50);

        try {
            String auth = manager.authenticateAdmin(adminUser, adminPass);
            if (!auth.startsWith("HIGH_ADMIN|")) {
                sendText(ex, 200, "ERR|Unauthorized: High Admin credentials required.");
                return;
            }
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

            String reply = AIHelper.ask(sysPrompt, userPrompt).trim();
            String[] lines = reply.split("\n");
            String suggestedMenu = lines[0].replace("|", "").trim();
            String suggestedNote = (lines.length > 1 && !lines[1].trim().isEmpty())
                    ? lines[1].replace("|", "").trim()
                    : "Open for students with affordable daily sets";
            sendText(ex, 200, "OK|" + suggestedMenu + "|" + suggestedNote);
        } catch (InvalidMatricException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        } catch (AIServiceException e) {
            sendText(ex, 200, "ERR|" + e.getMessage());
        }
    }

    // =========================================================================
    // STATIC FILE SERVING & SMALL UTILITIES
    // =========================================================================

    /** Serves the HTML/CSS/JS frontend from the public folder. */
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

    /** Extracts a URL-decoded key=value parameter from a query string or body. */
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

    /** Parses a double, returning the fallback when the input is invalid. */
    private static double parseDoubleSafe(String val, double fallback) {
        try {
            return Double.parseDouble(val.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    /** Sends a plain-text HTTP response in UTF-8. */
    private static void sendText(HttpExchange ex, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
