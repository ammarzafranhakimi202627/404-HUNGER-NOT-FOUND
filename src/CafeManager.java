package src;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Manages CampusEatery[] and Review[] plain arrays with integer counters,
 * strict role-based admin access control, and .txt file persistence.
 */
public class CafeManager {
    public static final String HIGH_ADMIN_USER = "highadmin";
    public static final String HIGH_ADMIN_PASS = "admin123";

    private static final int MAX_EATERIES = 50;
    private CampusEatery[] eateries = new CampusEatery[MAX_EATERIES];
    private int eateryCount = 0;

    private static final int MAX_REVIEWS = 100;
    private Review[] reviews = new Review[MAX_REVIEWS];
    private int reviewCount = 0;

    private static final int MAX_MENU_ITEMS = 30;

    private String cafeFilePath;
    private String reviewFilePath;

    public CafeManager(String cafeFilePath, String reviewFilePath) {
        this.cafeFilePath = cafeFilePath;
        this.reviewFilePath = reviewFilePath;
        loadCafes();
        loadReviews();
    }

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
                if (parts.length == 9) {
                    String name = parts[0].trim();
                    String location = parts[1].trim();
                    double price = Double.parseDouble(parts[2].trim());
                    String menu = parts[3].trim();
                    String type = parts[4].trim();
                    boolean isOpen = parts[5].trim().equalsIgnoreCase("OPEN");
                    String statusNote = parts[6].trim();
                    String adminUser = parts[7].trim();
                    String adminPass = parts[8].trim();

                    if (type.equalsIgnoreCase("RESIDENTIAL")) {
                        eateries[eateryCount] = new ResidentialCafe(
                                name, location, price, menu, isOpen, statusNote, adminUser, adminPass
                        );
                    } else {
                        eateries[eateryCount] = new FacultyCafe(
                                name, location, price, menu, isOpen, statusNote, adminUser, adminPass
                        );
                    }
                    eateryCount++;
                }
            }
        } catch (IOException e) {
            System.out.println("Error loading cafes: " + e.getMessage());
        }
    }

    private synchronized void saveCafes() {
        try (PrintWriter out = new PrintWriter(new FileWriter(cafeFilePath, StandardCharsets.UTF_8, false))) {
            for (int i = 0; i < eateryCount; i++) {
                out.println(eateries[i].toFileString());
            }
        } catch (IOException e) {
            System.out.println("Error saving cafes: " + e.getMessage());
        }
    }

    private void loadReviews() {
        reviewCount = 0;
        File file = new File(reviewFilePath);
        if (!file.exists()) return;

        try (Scanner scanner = new Scanner(file, StandardCharsets.UTF_8)) {
            while (scanner.hasNextLine() && reviewCount < MAX_REVIEWS) {
                String line = scanner.nextLine().trim();
                if (line.isEmpty()) continue;

                String[] parts = line.split("\\|");
                if (parts.length == 4) {
                    String cafe = parts[0].trim();
                    String matric = parts[1].trim();
                    int rating = Integer.parseInt(parts[2].trim());
                    String comment = parts[3].trim();
                    reviews[reviewCount] = new Review(cafe, matric, rating, comment);
                    reviewCount++;
                }
            }
        } catch (IOException e) {
            System.out.println("Error loading reviews: " + e.getMessage());
        }
    }

    /**
     * Step 1 of login: Checks if input is a valid Student Matric (25000000 - 26000000)
     * or a recognized Admin username (which requires a password next).
     */
    public String identifyLoginAccount(String rawId) throws InvalidMatricException {
        if (rawId == null || rawId.trim().isEmpty()) {
            throw new InvalidMatricException("Please enter your UM Matric Number or Admin Username.");
        }
        String clean = rawId.trim();

        if (clean.equalsIgnoreCase(HIGH_ADMIN_USER)) {
            return "NEED_PASSWORD|High Admin (Super Admin)";
        }

        for (int i = 0; i < eateryCount; i++) {
            if (clean.equalsIgnoreCase(eateries[i].getAdminUsername())) {
                String roleLabel = getAdminCategoryLabel(eateries[i]);
                return "NEED_PASSWORD|" + roleLabel + " (" + eateries[i].getName() + ")";
            }
        }

        try {
            int matric = Integer.parseInt(clean);
            if (matric >= 25000000 && matric <= 26000000) {
                return "STUDENT|" + clean;
            }
            throw new InvalidMatricException("Access denied: UM Matric Number must be between 25000000 and 26000000.");
        } catch (NumberFormatException e) {
            throw new InvalidMatricException("Unrecognized Student ID or Admin Username.");
        }
    }

    /**
     * Step 2 of login for Admins: Verifies username + password and returns role & assigned cafe.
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
            throw new InvalidMatricException("Incorrect password for High Admin.");
        }

        for (int i = 0; i < eateryCount; i++) {
            if (user.equalsIgnoreCase(eateries[i].getAdminUsername())) {
                if (pass.equals(eateries[i].getAdminPassword())) {
                    return "CAFE_ADMIN|" + eateries[i].getName();
                }
                throw new InvalidMatricException("Incorrect password for '" + user + "'.");
            }
        }

        throw new InvalidMatricException("Admin username '" + user + "' not found.");
    }

    private String getAdminCategoryLabel(CampusEatery eatery) {
        if (eatery.getName().toLowerCase().contains("kps")) {
            return "Kompleks Perdanasiswa Admin";
        }
        if ("RESIDENTIAL".equalsIgnoreCase(eatery.getEateryType())) {
            return "Residential Cafe Admin";
        }
        return "Faculty Cafe Admin";
    }

    public double calculateMaxMealPrice(double weeklyBudget, int mealsPerDay) throws InvalidBudgetException {
        if (weeklyBudget <= 0 || weeklyBudget > 5000) {
            throw new InvalidBudgetException("Weekly food budget must be greater than RM0.00 and at most RM5000.00.");
        }
        if (mealsPerDay < 1 || mealsPerDay > 6) {
            throw new InvalidBudgetException("Meals per day must be between 1 and 6.");
        }
        return weeklyBudget / (mealsPerDay * 7.0);
    }

    public String filterOpenCafes(double maxMealPrice, String preference) throws CafeNotFoundException {
        StringBuilder matches = new StringBuilder();
        String keyword = (preference == null) ? "" : preference.toLowerCase().trim();

        for (int i = 0; i < eateryCount; i++) {
            CampusEatery cafe = eateries[i];
            if (!cafe.isOpen()) {
                continue;
            }

            boolean withinBudget = cafe.getAveragePrice() <= maxMealPrice;
            boolean matchesKeyword = keyword.isEmpty()
                    || cafe.getMenuItems().toLowerCase().contains(keyword)
                    || cafe.getName().toLowerCase().contains(keyword)
                    || cafe.getLocation().toLowerCase().contains(keyword)
                    || cafe.getEateryType().toLowerCase().contains(keyword);

            if (withinBudget && matchesKeyword) {
                matches.append(cafe.toDisplayString()).append("\n");
            }
        }

        if (matches.length() == 0) {
            throw new CafeNotFoundException(
                    "No open UM cafes matched a max meal price of RM" + String.format("%.2f", maxMealPrice)
                    + (keyword.isEmpty() ? "." : " with preference '" + preference.trim() + "'.")
            );
        }
        return matches.toString();
    }

    public String getCafeNamesList() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < eateryCount; i++) {
            sb.append(eateries[i].getName());
            if (i < eateryCount - 1) sb.append("|");
        }
        return sb.toString();
    }

    public String getLiveStatusBoard() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < eateryCount; i++) {
            CampusEatery c = eateries[i];
            sb.append(c.getName()).append("|")
              .append(c.getLocation()).append("|")
              .append(String.format("%.2f", c.getAveragePrice())).append("|")
              .append(c.getEateryType()).append("|")
              .append(c.isOpen() ? "OPEN" : "CLOSED").append("|")
              .append(c.getStatusNote()).append("|")
              .append(c.getMenuItems());
            if (i < eateryCount - 1) sb.append("\n");
        }
        return sb.toString();
    }

    /**
     * High Admin ONLY: Adds a new campus eatery into the plain array and saves to cafes.txt.
     */
    public synchronized void addEatery(
            String name,
            String location,
            double price,
            String menu,
            String type,
            String note,
            String newAdminUser,
            String newAdminPass,
            String requesterUser,
            String requesterPass
    ) throws InvalidMatricException, InvalidBudgetException {
        String auth = authenticateAdmin(requesterUser, requesterPass);
        if (!auth.startsWith("HIGH_ADMIN|")) {
            throw new InvalidMatricException("Access denied: Only High Admin can add new campus eateries.");
        }

        if (eateryCount >= MAX_EATERIES) {
            throw new InvalidBudgetException("Maximum eatery storage limit (" + MAX_EATERIES + ") reached.");
        }
        if (name == null || name.trim().isEmpty() || location == null || location.trim().isEmpty()) {
            throw new InvalidBudgetException("Cafe name and location cannot be empty.");
        }
        if (price <= 0) {
            throw new InvalidBudgetException("Average meal price must be greater than RM0.00.");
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

        String cleanName = name.replace("|", "-").trim();
        String cleanLoc = location.replace("|", "-").trim();
        String cleanMenu = (menu == null || menu.trim().isEmpty()) ? "Mixed Rice, Drinks" : menu.replace("|", "-").trim();
        String cleanNote = (note == null || note.trim().isEmpty()) ? "Open for students" : note.replace("|", "-").trim();
        String cleanPass = newAdminPass.replace("|", "").trim();

        if ("RESIDENTIAL".equalsIgnoreCase(type)) {
            eateries[eateryCount] = new ResidentialCafe(
                    cleanName, cleanLoc, price, cleanMenu, true, cleanNote, cleanUser, cleanPass
            );
        } else {
            eateries[eateryCount] = new FacultyCafe(
                    cleanName, cleanLoc, price, cleanMenu, true, cleanNote, cleanUser, cleanPass
            );
        }
        eateryCount++;
        saveCafes();
    }

    /**
     * Regular Cafe Admin ONLY: Updates OPEN/CLOSED status & notice exclusively for their own cafe.
     */
    public synchronized void updateShopStatus(
            String cafeName,
            boolean isOpen,
            String statusNote,
            String requesterUser,
            String requesterPass
    ) throws InvalidMatricException, CafeNotFoundException {
        String auth = authenticateAdmin(requesterUser, requesterPass);

        for (int i = 0; i < eateryCount; i++) {
            if (eateries[i].getName().equalsIgnoreCase(cafeName.trim())) {
                boolean isAssignedOwner = auth.equalsIgnoreCase("CAFE_ADMIN|" + eateries[i].getName());
                if (!isAssignedOwner) {
                    throw new InvalidMatricException(
                            "Access denied: Only the assigned cafe admin for '" + eateries[i].getName() + "' can update its Open/Closed status."
                    );
                }

                eateries[i].setOpen(isOpen);
                String cleanNote = (statusNote == null || statusNote.trim().isEmpty())
                        ? (isOpen ? "Open for business" : "Closed temporarily")
                        : statusNote.replace("|", "-").trim();
                eateries[i].setStatusNote(cleanNote);
                saveCafes();
                return;
            }
        }
        throw new CafeNotFoundException("Cafe '" + cafeName + "' was not found in the campus directory.");
    }

    /**
     * Regular Cafe Admin ONLY: Adds a new menu item to their assigned cafe using a plain String[] array.
     */
    public synchronized void addMenuItem(
            String cafeName,
            String newItem,
            String requesterUser,
            String requesterPass
    ) throws InvalidMatricException, InvalidBudgetException, CafeNotFoundException {
        String auth = authenticateAdmin(requesterUser, requesterPass);
        if (newItem == null || newItem.trim().isEmpty()) {
            throw new InvalidBudgetException("New menu item cannot be empty.");
        }

        String cleanNewItem = newItem.replace("|", "-").replace(",", " ").trim();
        if (cleanNewItem.isEmpty()) {
            throw new InvalidBudgetException("Please enter a valid food or drink name.");
        }

        for (int i = 0; i < eateryCount; i++) {
            if (eateries[i].getName().equalsIgnoreCase(cafeName.trim())) {
                if (!auth.equalsIgnoreCase("CAFE_ADMIN|" + eateries[i].getName())) {
                    throw new InvalidMatricException("Access denied: You can only edit the menu for your own cafe.");
                }

                String[] existing = eateries[i].getMenuItems().split(",");
                String[] menuArray = new String[MAX_MENU_ITEMS];
                int menuCount = 0;

                for (int k = 0; k < existing.length && menuCount < MAX_MENU_ITEMS; k++) {
                    String trimmed = existing[k].trim();
                    if (!trimmed.isEmpty()) {
                        if (trimmed.equalsIgnoreCase(cleanNewItem)) {
                            throw new InvalidBudgetException("'" + cleanNewItem + "' is already on your menu.");
                        }
                        menuArray[menuCount] = trimmed;
                        menuCount++;
                    }
                }

                if (menuCount >= MAX_MENU_ITEMS) {
                    throw new InvalidBudgetException("Maximum of " + MAX_MENU_ITEMS + " menu items reached.");
                }

                menuArray[menuCount] = cleanNewItem;
                menuCount++;

                eateries[i].setMenuItems(joinMenuArray(menuArray, menuCount));
                saveCafes();
                return;
            }
        }
        throw new CafeNotFoundException("Cafe '" + cafeName + "' not found.");
    }

    /**
     * Regular Cafe Admin ONLY: Deletes an existing menu item from their assigned cafe using plain array shifting.
     */
    public synchronized void deleteMenuItem(
            String cafeName,
            String targetItem,
            String requesterUser,
            String requesterPass
    ) throws InvalidMatricException, InvalidBudgetException, CafeNotFoundException {
        String auth = authenticateAdmin(requesterUser, requesterPass);
        if (targetItem == null || targetItem.trim().isEmpty()) {
            throw new InvalidBudgetException("Please select a menu item to delete.");
        }

        String cleanTarget = targetItem.trim();

        for (int i = 0; i < eateryCount; i++) {
            if (eateries[i].getName().equalsIgnoreCase(cafeName.trim())) {
                if (!auth.equalsIgnoreCase("CAFE_ADMIN|" + eateries[i].getName())) {
                    throw new InvalidMatricException("Access denied: You can only edit the menu for your own cafe.");
                }

                String[] existing = eateries[i].getMenuItems().split(",");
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
                    throw new InvalidBudgetException("Cannot delete the last menu item. Add another item first.");
                }

                int removeIdx = -1;
                for (int k = 0; k < menuCount; k++) {
                    if (menuArray[k].equalsIgnoreCase(cleanTarget)) {
                        removeIdx = k;
                        break;
                    }
                }

                if (removeIdx == -1) {
                    throw new InvalidBudgetException("Menu item '" + cleanTarget + "' was not found.");
                }

                // Shift remaining menu items left in the plain array
                for (int j = removeIdx; j < menuCount - 1; j++) {
                    menuArray[j] = menuArray[j + 1];
                }
                menuArray[menuCount - 1] = null;
                menuCount--;

                eateries[i].setMenuItems(joinMenuArray(menuArray, menuCount));
                saveCafes();
                return;
            }
        }
        throw new CafeNotFoundException("Cafe '" + cafeName + "' not found.");
    }

    private String joinMenuArray(String[] menuArray, int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(menuArray[i]);
            if (i < count - 1) {
                sb.append(", ");
            }
        }
        return sb.toString();
    }

    /**
     * High Admin ONLY: Removes a permanently closed eatery from the plain array.
     */
    public synchronized void deleteEatery(String cafeName, String requesterUser, String requesterPass)
            throws InvalidMatricException, CafeNotFoundException {
        String auth = authenticateAdmin(requesterUser, requesterPass);
        if (!auth.startsWith("HIGH_ADMIN|")) {
            throw new InvalidMatricException("Access denied: Only High Admin can remove campus eateries.");
        }

        int foundIndex = -1;
        for (int i = 0; i < eateryCount; i++) {
            if (eateries[i].getName().equalsIgnoreCase(cafeName.trim())) {
                foundIndex = i;
                break;
            }
        }

        if (foundIndex == -1) {
            throw new CafeNotFoundException("Cannot delete: Cafe '" + cafeName + "' not found.");
        }

        for (int j = foundIndex; j < eateryCount - 1; j++) {
            eateries[j] = eateries[j + 1];
        }
        eateries[eateryCount - 1] = null;
        eateryCount--;
        saveCafes();
    }

    public synchronized String addReview(String cafeName, String matric, int rating, String comment) {
        if (reviewCount >= MAX_REVIEWS) {
            return "Review storage limit reached.";
        }
        if (comment == null || comment.trim().isEmpty()) {
            return "Review comment cannot be empty.";
        }

        String cleanCafe = cafeName.replace("|", "-").trim();
        String cleanComment = comment.replace("|", "-").replace("\n", " ").trim();
        Review newReview = new Review(cleanCafe, matric, rating, cleanComment);

        reviews[reviewCount] = newReview;
        reviewCount++;

        try (PrintWriter out = new PrintWriter(new FileWriter(reviewFilePath, StandardCharsets.UTF_8, true))) {
            out.println(newReview.toFileString());
            return "OK";
        } catch (IOException e) {
            return "Error saving review: " + e.getMessage();
        }
    }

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
}