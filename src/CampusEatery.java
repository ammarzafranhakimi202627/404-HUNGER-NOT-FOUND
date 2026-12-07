package src;

import java.util.Locale;

/**
 * Abstract parent class representing any food outlet on the Universiti Malaya campus.
 * Stores shared cafe details along with each stall's dedicated admin username and password.
 * The menu is kept as a priced, comma-separated string of "Dish Name:Price" entries,
 * from which the minimum and maximum dish prices are recalculated.
 */
public abstract class CampusEatery {
    private String name;
    private String location;
    private double averagePrice;
    private double minPrice;
    private double maxPrice;
    private String menuItems;
    private boolean open;
    private String statusNote;
    private String adminUsername;
    private String adminPassword;

    public CampusEatery(
            String name,
            String location,
            double averagePrice,
            String menuItems,
            boolean open,
            String statusNote,
            String adminUsername,
            String adminPassword
    ) {
        this.name = name;
        this.location = location;
        this.averagePrice = averagePrice;
        this.menuItems = (menuItems == null) ? "" : menuItems;
        this.open = open;
        this.statusNote = statusNote;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        recalculatePriceRange();
    }

    public String getName() {
        return name;
    }

    public String getLocation() {
        return location;
    }

    public double getAveragePrice() {
        return averagePrice;
    }

    public void setAveragePrice(double averagePrice) {
        this.averagePrice = averagePrice;
    }

    public double getMinPrice() {
        return minPrice;
    }

    public double getMaxPrice() {
        return maxPrice;
    }

    public String getMenuItems() {
        return menuItems;
    }

    public void setMenuItems(String menuItems) {
        this.menuItems = (menuItems == null) ? "" : menuItems;
        recalculatePriceRange();
    }

    public boolean isOpen() {
        return open;
    }

    public void setOpen(boolean open) {
        this.open = open;
    }

    public String getStatusNote() {
        return statusNote;
    }

    public void setStatusNote(String statusNote) {
        this.statusNote = statusNote;
    }

    public String getAdminUsername() {
        return adminUsername;
    }

    public String getAdminPassword() {
        return adminPassword;
    }

    /**
     * Loops through the priced menu string and derives the lowest and highest
     * dish prices. Falls back to the stored average price when the menu has
     * no parseable "Dish:Price" entries.
     */
    public final void recalculatePriceRange() {
        String[] items = menuItems.split(",");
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
            minPrice = min;
            maxPrice = max;
            averagePrice = (min + max) / 2.0;
        } else {
            minPrice = averagePrice;
            maxPrice = averagePrice;
        }
    }

    // Abstract methods overridden by subclasses for polymorphic behavior
    public abstract String getEateryType();

    public abstract String getDiningAdvisory();

    /**
     * File line format (10 pipe-separated fields):
     * Name|Location|MinPrice|MaxPrice|TYPE|OPEN_or_CLOSED|StatusNote|PricedMenu|AdminUser|AdminPass
     */
    public String toFileString() {
        return name + "|" + location + "|"
                + String.format(Locale.US, "%.2f", minPrice) + "|"
                + String.format(Locale.US, "%.2f", maxPrice) + "|"
                + getEateryType() + "|" + (open ? "OPEN" : "CLOSED") + "|"
                + statusNote + "|" + menuItems + "|" + adminUsername + "|" + adminPassword;
    }

    public String toDisplayString() {
        return String.format(Locale.US,
                "- %s (%s) [%s] | Range RM%.2f - RM%.2f | Menu: %s | Tip: %s",
                name, location, getEateryType(), minPrice, maxPrice, menuItems, getDiningAdvisory()
        );
    }
}
