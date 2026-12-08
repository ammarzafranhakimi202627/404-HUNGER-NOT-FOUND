package src;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Generates and persists formatted weekly meal allowance reports to data/budget_report.txt.
 */
public class ReportGenerator {
    public static String saveWeeklyReport(
            String filePath,
            String matric,
            double weeklyBudget,
            int mealsPerDay,
            double maxMealPrice,
            String preference,
            String matchedCafes,
            String aiAdvice
    ) throws IOException {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        String prefLabel = (preference == null || preference.trim().isEmpty()) ? "None" : preference.trim();

        String report = "==================================================\n"
                + "KAFECOMPASS WEEKLY MEAL BUDGET REPORT\n"
                + "Generated On : " + timestamp + "\n"
                + "Student ID   : " + matric + "\n"
                + "Weekly Budget: RM" + String.format("%.2f", weeklyBudget) + "\n"
                + "Meals / Day  : " + mealsPerDay + " meals (" + (mealsPerDay * 7) + " meals/week)\n"
                + "Max Per Meal : RM" + String.format("%.2f", maxMealPrice) + "\n"
                + "Preference   : " + prefLabel + "\n"
                + "--------------------------------------------------\n"
                + "MATCHED OPEN UM CAFES:\n" + matchedCafes.trim() + "\n"
                + "--------------------------------------------------\n"
                + "ADVISOR SUMMARY:\n" + aiAdvice.trim() + "\n"
                + "==================================================\n";

        try (PrintWriter out = new PrintWriter(new FileWriter(filePath, StandardCharsets.UTF_8, true))) {
            out.println(report);
        }

        return report;
    }
}
