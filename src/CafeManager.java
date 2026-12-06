package src;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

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
}
