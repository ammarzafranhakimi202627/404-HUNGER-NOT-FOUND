package src;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Scanner;

/**
 * Central business-logic manager for KafeCompass.
 * Stores CampusEatery objects in a plain Java array with an integer counter
 * (no Java Collections), enforces role-based admin access control with custom
 * exceptions, and persists everything to cafes.txt and reviews.txt.
 */
public class CafeManager {
    public static final String HIGH_ADMIN_USER = "highadmin";
    public static final String HIGH_ADMIN_PASS = "umadmin2026";
    public static final long MIN_STUDENT_MATRIC = 25000000L;
    public static final long MAX_STUDENT_MATRIC = 26999999L;

    private static final int MAX_EATERIES = 60;
    private static final int MAX_REVIEWS = 200;
    private static final int MAX_MENU_ITEMS = 30;

    private final CampusEatery[] eateries = new CampusEatery[MAX_EATERIES];
    private int eateryCount = 0;

    private final Review[] reviews = new Review[MAX_REVIEWS];
    private int reviewCount = 0;

    private final String cafeFilePath;
    private final String reviewFilePath;

    /**
     * Constructs the manager and reloads both data files so the program
     * restores its state after a restart.
     */
    public CafeManager(String cafeFilePath, String reviewFilePath) {
        this.cafeFilePath = cafeFilePath;
        this.reviewFilePath = reviewFilePath;
        loadCafes();
        loadReviews();
    }

    // =========================================================================
    // FILE I/O: save to and reload from plain .txt files
    // =========================================================================

    /**
     * Reloads every eatery line from cafes.txt into the plain CampusEatery[]
     * array, creating the matching ResidentialCafe or FacultyCafe subclass
     * object depending on the stored type (polymorphism).
     */
    private void loadCafes() {
        eateryCount = 0;
        File file = new File(cafeFilePath);
        if (!file.exists()) {
            System.out.println("Warning: Cafe data file not found at " + file.getAbsolutePath());
            return;
        }

        try (Scanner scanner = new Scanner(file, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine() && eateryCount < MAX_EATERIES) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty()) continue;

                String[] parts = line.split("\\|");
                if (parts.length >= 10) {
                    String name = parts[0].trim();
                    String location = parts[1].trim();
                    double minPrice = parseDoubleSafe(parts[2], 5.0);
                    double maxPrice = parseDoubleSafe(parts[3], 10.0);
                    String type = parts[4].trim();
                    boolean isOpen = "OPEN".equalsIgnoreCase(parts[5].trim());
                    String statusNote = parts[6].trim();
                    String menu = parts[7].trim();
                    String adminUser = parts[8].trim();
                    String adminPass = parts[9].trim();
                    double averagePrice = (minPrice + maxPrice) / 2.0;

                    if ("RESIDENTIAL".equalsIgnoreCase(type)) {
                        eateries[eateryCount] = new ResidentialCafe(
                                name, location, averagePrice, menu, isOpen, statusNote, adminUser, adminPass);
                    } else {
                        eateries[eateryCount] = new FacultyCafe(
                                name, location, averagePrice, menu, isOpen, statusNote, adminUser, adminPass);
                    }
                    // Keep the file's exact price range if the menu strings differ
                    eateries[eateryCount].setAveragePrice(averagePrice);
                    eateryCount++;
                }
            }
        } catch (IOException e) {
            System.out.println("Error loading cafes: " + e.getMessage());
        }
    }

    /** Overwrites cafes.txt with the current state of the plain array. */
    private synchronized void saveCafes() {
        File file = new File(cafeFilePath);
        if (file.getParentFile() != null) {
            file.getParentFile().mkdirs();
        }
        try (PrintWriter out = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8, false))) {
            for (int i = 0; i < eateryCount; i++) {
                out.println(eateries[i].toFileString());
            }
        } catch (IOException e) {
            System.out.println("Error saving cafes: " + e.getMessage());
        }
    }

    /** Reloads every review line from reviews.txt into the plain Review[] array. */
    private void loadReviews() {
        reviewCount = 0;
        File file = new File(reviewFilePath);
        if (!file.exists()) return;

        try (Scanner scanner = new Scanner(file, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine() && reviewCount < MAX_REVIEWS) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty()) continue;

                String[] parts = line.split("\\|", 4);
                if (parts.length == 4) {
                    reviews[reviewCount] = new Review(
                            parts[0].trim(), parts[1].trim(),
                            parseIntegerSafe(parts[2], 5), parts[3].trim());
                    reviewCount++;
                }
            }
        } catch (IOException e) {
            System.out.println("Error loading reviews: " + e.getMessage());
        }
    }

    // =========================================================================
    // LOGIN & ACCESS CONTROL (custom InvalidMatricException)
    // =========================================================================

    /**
     * Step 1 of login: recognises the High Admin username, a cafe admin
     * username (needs a password next), or a valid student matric number.
     */
    public String identifyLoginAccount(String rawId) throws InvalidMatricException {
        if (rawId == null || rawId.trim().isEmpty()) {
            throw new InvalidMatricException("Please enter a valid UM matric number (25000000-26999999) or admin username.");
        }
        String clean = rawId.trim();

        if (clean.equalsIgnoreCase(HIGH_ADMIN_USER)) {
            return "NEED_PASSWORD|High Admin Account";
        }

        for (int i = 0; i < eateryCount; i++) {
            if (clean.equalsIgnoreCase(eateries[i].getAdminUsername())) {
                return "NEED_PASSWORD|" + getAdminCategoryLabel(eateries[i]);
            }
        }

        if (isValidStudentMatric(clean)) {
            return "STUDENT|NONE";
        }
        throw new InvalidMatricException("Invalid ID. Student matric number must be between 25000000 and 26999999, or enter a recognized admin username.");
    }

    /**
     * Step 2 of login: verifies an admin's password and returns the role plus
     * the assigned cafe name (or ALL for the High Admin).
     */
    public String authenticateAdmin(String rawUser, String rawPass) throws InvalidMatricException {
        if (rawUser == null || rawUser.trim().isEmpty()) {
            throw new InvalidMatricException("Admin username cannot be empty.");
        }
        if (rawPass == null || rawPass.trim().isEmpty()) {
            throw new InvalidMatricException("Please enter your admin password.");
        }

        String user = rawUser.trim();
        String pass = rawPass.trim();

        if (user.equalsIgnoreCase(HIGH_ADMIN_USER)) {
            if (pass.equals(HIGH_ADMIN_PASS)) {
                return "HIGH_ADMIN|ALL";
            }
            throw new InvalidMatricException("Invalid High Admin password.");
        }

        for (int i = 0; i < eateryCount; i++) {
            if (user.equalsIgnoreCase(eateries[i].getAdminUsername())) {
                if (pass.equals(eateries[i].getAdminPassword())) {
                    return "CAFE_ADMIN|" + eateries[i].getName();
                }
                throw new InvalidMatricException("Invalid password for " + eateries[i].getName() + ".");
            }
        }

        throw new InvalidMatricException("Admin username '" + user + "' not found.");
    }

    /** Combined login entry point used by the web and console frontends. */
    public String login(String rawId, String password) throws InvalidMatricException {
        if (password == null || password.trim().isEmpty()) {
            return identifyLoginAccount(rawId);
        }
        return authenticateAdmin(rawId, password);
    }

    /** Checks that a matric number is an 8-digit number in the student range. */
    public boolean isValidStudentMatric(String matric) {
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

    private String getAdminCategoryLabel(CampusEatery eatery) {
        if (eatery.getName().toLowerCase().contains("perdanasiswa") || eatery.getName().toLowerCase().contains("kps")) {
            return "Kompleks Perdanasiswa Admin";
        }
        if ("RESIDENTIAL".equalsIgnoreCase(eatery.getEateryType())) {
            return eatery.getName() + " Admin";
        }
        return eatery.getName() + " Admin";
    }

    // =========================================================================
    // QUERIES used by the frontend
    // =========================================================================

    /**
     * Builds the live status board line for each eatery in the exact
     * 8-field pipe format the web frontend parses.
     */
    public String getLiveStatusBoard() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < eateryCount; i++) {
            CampusEatery c = eateries[i];
            if (i > 0) sb.append("\n");
            sb.append(String.format(Locale.US, "%s|%s|%.2f|%.2f|%s|%s|%s|%s",
                    c.getName(), c.getLocation(), c.getMinPrice(), c.getMaxPrice(),
                    c.getEateryType(), c.isOpen() ? "OPEN" : "CLOSED",
                    c.getStatusNote(), c.getMenuItems()));
        }
        return sb.toString();
    }

    /** Returns all cafe names joined by pipes for the frontend dropdowns. */
    public String getCafeNamesList() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < eateryCount; i++) {
            if (i > 0) sb.append("|");
            sb.append(eateries[i].getName());
        }
        return sb.toString();
    }

    /** Finds a cafe's index in the plain array by name (case-insensitive), or -1. */
    public int findEateryIndexByName(String name) {
        if (name == null) return -1;
        for (int i = 0; i < eateryCount; i++) {
            if (eateries[i].getName().equalsIgnoreCase(name.trim())) {
                return i;
            }
        }
        return -1;
    }

    public CampusEatery getEatery(int index) {
        if (index < 0 || index >= eateryCount) return null;
        return eateries[index];
    }

    public int getEateryCount() {
        return eateryCount;
    }

    // =========================================================================
    // BUDGET ADVISOR BUSINESS RULES (custom InvalidBudgetException / CafeNotFoundException)
    // =========================================================================

    /**
     * Business rule: converts the weekly budget and meals per day into the
     * maximum affordable price per meal, validating both inputs.
     */
    public double calculateMaxMealPrice(double weeklyBudget, int mealsPerDay) throws InvalidBudgetException {
        if (weeklyBudget <= 0 || weeklyBudget > 5000) {
            throw new InvalidBudgetException("Weekly food budget must be greater than RM0.00 and at most RM5000.00.");
        }
        if (mealsPerDay < 1 || mealsPerDay > 6) {
            throw new InvalidBudgetException("Meals per day must be between 1 and 6.");
        }
        return weeklyBudget / (mealsPerDay * 7.0);
    }

    /**
     * Loops through the plain eatery array and returns the formatted list of
     * open cafes whose minimum dish price fits within the per-meal budget and
     * whose name/menu/location/type contains the preference keyword.
     * Throws CafeNotFoundException when nothing matches.
     */
    public String filterOpenCafes(double maxMealPrice, String preference) throws CafeNotFoundException {
        StringBuilder matches = new StringBuilder();
        String keyword = (preference == null) ? "" : preference.toLowerCase().trim();

        for (int i = 0; i < eateryCount; i++) {
            CampusEatery cafe = eateries[i];
            if (!cafe.isOpen() || cafe.getMinPrice() > maxMealPrice) {
                continue;
            }

            boolean matchesKeyword = keyword.isEmpty()
                    || (cafe.getName() + " " + cafe.getLocation() + " " + cafe.getMenuItems() + " " + cafe.getEateryType())
                        .toLowerCase().contains(keyword);

            if (matchesKeyword) {
                matches.append(cafe.toDisplayString()).append("\n");
            }
        }

        if (matches.length() == 0) {
            throw new CafeNotFoundException(
                    "No open UM cafes matched a max meal price of RM" + String.format(Locale.US, "%.2f", maxMealPrice)
                    + (keyword.isEmpty() ? "." : " and preference '" + keyword + "'."));
        }
        return matches.toString();
    }

    /**
     * Builds the pipe-delimited context of matching cafes that is fed to the
     * AI advisor. Returns an empty string when nothing matches.
     */
    public String buildAiCafeContext(double maxMealPrice, String preference) {
        StringBuilder context = new StringBuilder();
        String keyword = (preference == null) ? "" : preference.toLowerCase().trim();

        for (int i = 0; i < eateryCount; i++) {
            CampusEatery cafe = eateries[i];
            if (!cafe.isOpen() || cafe.getMinPrice() > maxMealPrice) {
                continue;
            }

            boolean matchesKeyword = keyword.isEmpty()
                    || (cafe.getName() + " " + cafe.getLocation() + " " + cafe.getMenuItems() + " " + cafe.getEateryType())
                        .toLowerCase().contains(keyword);

            if (matchesKeyword) {
                context.append(String.format(Locale.US,
                        "- %s (%s, %s) | Budget Range: RM%.2f - RM%.2f | Student Reviews: %s | Priced Menu: %s%n",
                        cafe.getName(), cafe.getEateryType(), cafe.getLocation(),
                        cafe.getMinPrice(), cafe.getMaxPrice(),
                        getReviewSummaryForCafe(cafe.getName()), formatCompactMenuForAI(cafe.getMenuItems())));
            }
        }
        return context.toString();
    }

    /** Formats a priced menu string into compact "Dish (RMx.xx)" pairs for AI prompts. */
    public static String formatCompactMenuForAI(String rawMenu) {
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
                try {
                    double p = Double.parseDouble(entry.substring(colonIdx + 1).trim());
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

    // =========================================================================
    // ADMIN OPERATIONS (each enforces role rules via custom

    exceptions)
    // =========================================================================

    /**
     * Cafe Admin ONLY: updates the OPEN/CLOSED status and live note of their
     * own cafe, then saves to cafes.txt.
     */
    public synchronized void updateShopStatus(String cafeName, boolean isOpen, String statusNote,
                                              String requesterUser, String requesterPass)
            throws InvalidMatricException, CafeNotFoundException {
        authenticateAdmin(requesterUser, requesterPass);

        int idx = findEateryIndexByName(cafeName);
        if (idx == -1) {
            throw new CafeNotFoundException("Cafe '" + cafeName + "' was not found in the campus directory.");
        }
        if (!requesterUser.trim().equalsIgnoreCase(eateries[idx].getAdminUsername())) {
            throw new InvalidMatricException("Unauthorized admin credentials for " + cafeName + ".");
        }

        eateries[idx].setOpen(isOpen);
        String cleanNote = (statusNote == null || statusNote.trim().isEmpty())
                ? (isOpen ? "Open for business" : "Closed temporarily")
                : statusNote.replace("|", "-").trim();
        eateries[idx].setStatusNote(cleanNote);
        saveCafes();
    }

    /**
     * Cafe Admin ONLY: adds a priced menu item ("Dish:Price") to their own
     * cafe's menu string and recalculates the price range.
     * Returns the updated [minPrice, maxPrice].
     */
    public synchronized double[] addMenuItem(String cafeName, String item, double price,
                                             String requesterUser, String requesterPass)
            throws InvalidMatricException, InvalidBudgetException, CafeNotFoundException {
        authenticateAdmin(requesterUser, requesterPass);

        String cleanItem = (item == null) ? "" : item.replace(",", " ").replace(":", " ").replace("|", " ").trim();
        if (cleanItem.isEmpty() || price <= 0) {
            throw new InvalidBudgetException("Please enter a valid dish name and price greater than RM0.00.");
        }

        int idx = findEateryIndexByName(cafeName);
        if (idx == -1) {
            throw new CafeNotFoundException("Cafe '" + cafeName + "' was not found in the campus directory.");
        }
        if (!requesterUser.trim().equalsIgnoreCase(eateries[idx].getAdminUsername())) {
            throw new InvalidMatricException("Unauthorized admin credentials.");
        }

        String[] existing = eateries[idx].getMenuItems().split(",");
        String[] menuArray = new String[MAX_MENU_ITEMS];
        int menuCount = 0;
        String formattedEntry = String.format(Locale.US, "%s:%.2f", cleanItem, price);

        for (int k = 0; k < existing.length && menuCount < MAX_MENU_ITEMS; k++) {
            String trimmed = existing[k].trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.equalsIgnoreCase(formattedEntry)) {
                throw new InvalidBudgetException("'" + cleanItem + "' is already on your menu.");
            }
            menuArray[menuCount] = trimmed;
            menuCount++;
        }
        if (menuCount >= MAX_MENU_ITEMS) {
            throw new InvalidBudgetException("Maximum of " + MAX_MENU_ITEMS + " menu items reached.");
        }

        menuArray[menuCount] = formattedEntry;
        menuCount++;

        eateries[idx].setMenuItems(joinMenuArray(menuArray, menuCount));
        saveCafes();
        return new double[]{eateries[idx].getMinPrice(), eateries[idx].getMaxPrice()};
    }

    /**
     * Cafe Admin ONLY: deletes a menu item from their own cafe using plain
     * array shifting. Returns the updated [minPrice, maxPrice].
     */
    public synchronized double[] deleteMenuItem(String cafeName, String targetEntry,
                                                String requesterUser, String requesterPass)
            throws InvalidMatricException, InvalidBudgetException, CafeNotFoundException {
        authenticateAdmin(requesterUser, requesterPass);

        if (targetEntry == null || targetEntry.trim().isEmpty()) {
            throw new InvalidBudgetException("Please select a menu item to delete.");
        }

        int idx = findEateryIndexByName(cafeName);
        if (idx == -1) {
            throw new CafeNotFoundException("Cafe '" + cafeName + "' was not found in the campus directory.");
        }
        if (!requesterUser.trim().equalsIgnoreCase(eateries[idx].getAdminUsername())) {
            throw new InvalidMatricException("Unauthorized admin credentials.");
        }

        String[] existing = eateries[idx].getMenuItems().split(",");
        String[] menuArray = new String[MAX_MENU_ITEMS];
        int menuCount = 0;
        for (int k = 0; k < existing.length && menuCount < MAX_MENU_ITEMS; k++) {
            String trimmed = existing[k].trim();
            if (!trimmed.isEmpty()) {
                menuArray[menuCount] = trimmed;
                menuCount++;
            }
        }

        if (menuCount <= 1) {
            throw new InvalidBudgetException("Cannot delete the last remaining menu item. Add another dish first.");
        }

        int removeIdx = -1;
        for (int k = 0; k < menuCount; k++) {
            if (menuArray[k].equalsIgnoreCase(targetEntry.trim())) {
                removeIdx = k;
                break;
            }
        }
        if (removeIdx == -1) {
            throw new InvalidBudgetException("Menu item '" + targetEntry.trim() + "' was not found.");
        }

        // Shift remaining menu items left in the plain array
        for (int j = removeIdx; j < menuCount - 1; j++) {
            menuArray[j] = menuArray[j + 1];
        }
        menuArray[menuCount - 1] = null;
        menuCount--;

        eateries[idx].setMenuItems(joinMenuArray(menuArray, menuCount));
        saveCafes();
        return new double[]{eateries[idx].getMinPrice(), eateries[idx].getMaxPrice()};
    }

    /**
     * High Admin ONLY: appends a new ResidentialCafe or FacultyCafe object to
     * the plain array and saves the directory to cafes.txt.
     */
    public synchronized void addEatery(String name, String location, String type, String rawMenu,
                                       double defaultPrice, String note, String newAdminUser, String newAdminPass,
                                       String requesterUser, String requesterPass)
            throws InvalidMatricException, InvalidBudgetException {
        String auth = authenticateAdmin(requesterUser, requesterPass);
        if (!auth.startsWith("HIGH_ADMIN|")) {
            throw new InvalidMatricException("Unauthorized: High Admin credentials required.");
        }
        if (eateryCount >= MAX_EATERIES) {
            throw new InvalidBudgetException("Maximum cafe capacity (" + MAX_EATERIES + ") reached.");
        }
        if (name == null || name.trim().isEmpty() || location == null || location.trim().isEmpty()) {
            throw new InvalidBudgetException("Cafe name and location cannot be empty.");
        }
        if (newAdminUser == null || newAdminUser.trim().isEmpty() || newAdminPass == null || newAdminPass.trim().isEmpty()) {
            throw new InvalidBudgetException("Please assign an admin username and password for the new cafe.");
        }

        String cleanUser = newAdminUser.replace("|", "").trim();
        for (int i = 0; i < eateryCount; i++) {
            if (eateries[i].getAdminUsername().equalsIgnoreCase(cleanUser) || cleanUser.equalsIgnoreCase(HIGH_ADMIN_USER)) {
                throw new InvalidBudgetException("Admin username '" + cleanUser + "' is already in use.");
            }
        }

        String cleanName = name.replace("|", " ").trim();
        String cleanLoc = location.replace("|", " ").trim();
        String cleanNote = (note == null || note.trim().isEmpty()) ? "Open for students" : note.replace("|", " ").trim();

        // Build the priced menu: entries without a price get the default price
        String[] menuParts = (rawMenu == null ? "" : rawMenu).split(",");
        StringBuilder pricedMenu = new StringBuilder();
        for (int i = 0; i < menuParts.length; i++) {
            String m =menuParts[i].trim();
            if (m.isEmpty()) continue;
            if (pricedMenu.length() > 0) pricedMenu.append(",");
            if (m.contains(":")) {
                pricedMenu.append(m);
            } else {
                pricedMenu.append(String.format(Locale.US, "%s:%.2f", m.replace("|", " "), defaultPrice));
            }
        }
        String menu = pricedMenu.length() > 0 ? pricedMenu.toString()
                : String.format(Locale.US, "Mixed Rice:%.2f, Teh Ais:%.2f", defaultPrice, 2.50);

        String cleanPass = newAdminPass.replace("|", "").trim();
        if ("RESIDENTIAL".equalsIgnoreCase(type)) {
            eateries[eateryCount] = new ResidentialCafe(
                    cleanName, cleanLoc, defaultPrice, menu, true, cleanNote, cleanUser, cleanPass);
        } else {
            eateries[eateryCount] = new FacultyCafe(
                    cleanName, cleanLoc, defaultPrice, menu, true, cleanNote, cleanUser, cleanPass);
        }
        eateryCount++;
        saveCafes();
    }

    /**
     * High Admin ONLY: removes an eatery from the plain array by shifting the
     * remaining elements left, then saves the directory.
     */
    public synchronized void deleteEatery(String cafeName, String requesterUser, String requesterPass)
            throws InvalidMatricException, CafeNotFoundException {
        String auth = authenticateAdmin(requesterUser, requesterPass);
        if (!auth.startsWith("HIGH_ADMIN|")) {
            throw new InvalidMatricException("Unauthorized: High Admin credentials required.");
        }

        int foundIndex = findEateryIndexByName(cafeName);
        if (foundIndex == -1) {
            throw new CafeNotFoundException("Cafe '" + cafeName + "' was not found in the campus directory.");
        }

        for (int j = foundIndex; j < eateryCount - 1; j++) {
            eateries[j] = eateries[j + 1];
        }
        eateries[eateryCount - 1] = null;
        eateryCount--;
        saveCafes();
    }

    private String joinMenuArray(String[] menuArray, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(menuArray[i]);
            if (i < count - 1) sb.append(",");
        }
        return sb.toString();
    }

    // =========================================================================
    // STUDENT REVIEWS (plain Review[] array + append-only file)
    // =========================================================================

    /**
     * Appends a new Review object to the plain array and its file line to
     * reviews.txt. Returns an error message or "OK".
     */
    public synchronized String addReview(String cafeName, String matric, int rating, String comment) {
        if (reviewCount >= MAX_REVIEWS) {
            return "Review storage limit reached.";
        }
        if (cafeName == null || cafeName.trim().isEmpty() || comment == null || comment.trim().isEmpty()) {
            return "Please select a cafe and enter a review comment.";
        }

        String cleanCafe = cafeName.replace("|", " ").trim();
        String cleanComment = comment.replace("|", " ").replace("\n", " ").replace("\r", " ").trim();
        int cleanRating = Math.max(1, Math.min(5, rating));
        Review newReview = new Review(cleanCafe, matric, cleanRating, cleanComment);

        reviews[reviewCount] = newReview;
        reviewCount++;

        File file = new File(reviewFilePath);
        if (file.getParentFile() != null) file.getParentFile().mkdirs();
        try (PrintWriter out = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8, true))) {
            out.println(newReview.toFileString());
            return "OK";
        } catch (IOException e) {
            return "Error saving review: " + e.getMessage();
        }
    }

    /** Returns all reviews as raw pipe lines for the web frontend. */
    public String getRawReviews() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < reviewCount; i++) {
            if (i > 0) sb.append("\n");sb.append(reviews[i].toFileString());
        }
        return sb.toString();
    }

    /** Returns all reviews in newest-first display format for the console menu. */
    public String getFormattedReviews() {
        if (reviewCount == 0) {
            return "No student reviews yet. Be the first to share feedback!";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = reviewCount - 1; i >= 0; i--) {
            sb.append(reviews[i].toDisplayString()).append("\n");
        }
        return sb.toString();
    }

    /** One-line rating summary used in cafe listings and AI prompts. */
    public String getReviewSummaryForCafe(String targetCafe) {
        if (targetCafe == null) return "No reviews yet";
        int totalStars = 0;
        int count = 0;
        String latestComment = "";

        for (int i = 0; i < reviewCount; i++) {
            if (reviews[i].getCafeName().equalsIgnoreCase(targetCafe.trim())) {
                totalStars += reviews[i].getRating();
                count++;
                latestComment = reviews[i].getComment();
            }
        }

        if (count == 0) {
            return "No reviews yet";
        }
        double avg = (double) totalStars / count;
        if (!latestComment.isEmpty()) {
            return String.format(Locale.US, "%.1f/5 stars (%d review%s, latest: \"%s\")",
                    avg, count, count > 1 ? "s" : "", latestComment);
        }
        return String.format(Locale.US, "%.1f/5 stars (%d review%s)", avg, count, count > 1 ? "s" : "");
    }

    /** All individual reviews of one cafe, numbered, for AI sentiment prompts. */
    public String getAllReviewsTextForCafe(String targetCafe) {
        if (targetCafe == null) return "";
        StringBuilder sb = new StringBuilder();
        int idx = 0;
        for (int i = 0; i < reviewCount; i++) {
            if (reviews[i].getCafeName().equalsIgnoreCase(targetCafe.trim())) {
                idx++;
                sb.append(String.format(Locale.US, "%d) Student %s rated %d/5: \"%s\"%n",
                        idx, reviews[i].getMatricNo(), reviews[i].getRating(), reviews[i].getComment()));
            }
        }
        return sb.toString().trim();
    }

    // =========================================================================
    // BUDGET REPORT DEMAND SUMMARY (reads budget_report.txt)
    // =========================================================================

    /** Summarizes saved student weekly budgets from budget_report.txt for AI prompts. */
    public static String getRecentDemandSummary(String reportFilePath) {
        File file = new File(reportFilePath);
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
        } catch (IOException ignored) {
        }

        if (count == 0) {
            return "No saved student weekly budget reports yet (typical UM student target is RM90-RM110/week, RM6.50-RM7.50/meal).";
        }
        return "Total saved student search logs: " + count + "\nRecent student budget & food searches:\n" + sb.toString().trim();
    }

    private static double parseDoubleSafe(String val, double fallback) {
        try {
            return Double.parseDouble(val.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static int parseIntegerSafe(String val, int fallback) {
        try {
            return Integer.parseInt(val.trim());
        } catch (Exception e) {
            returnfallback;
        }
    }
}
