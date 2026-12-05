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

    
}
