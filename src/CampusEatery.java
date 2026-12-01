package src;

/**
 * Abstract parent class representing any food outlet on the Universiti Malaya campus.
 * Stores shared cafe details along with each stall's dedicated admin username and password.
 */
public abstract class CampusEatery {
    private String name;
    private String location;
    private double averagePrice;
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
        this.menuItems = menuItems;
        this.open = open;
        this.statusNote = statusNote;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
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

    public String getMenuItems() {
        return menuItems;
    }

    public void setMenuItems(String menuItems) {
        this.menuItems = menuItems;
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

    // Abstract methods overridden by subclasses for polymorphic behavior
    public abstract String getEateryType();

    public abstract String getDiningAdvisory();

    public String toFileString() {
        return name + "|" + location + "|" + String.format("%.2f", averagePrice) + "|"
                + menuItems + "|" + getEateryType() + "|" + (open ? "OPEN" : "CLOSED") + "|"
                + statusNote + "|" + adminUsername + "|" + adminPassword;
    }

    public String toDisplayString() {
        return String.format(
                "- %s (%s) [%s] | Avg RM%.2f | Menu: %s | Tip: %s",
                name, location, getEateryType(), averagePrice, menuItems, getDiningAdvisory()
        );
    }
}
