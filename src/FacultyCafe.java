package src;

/**
 * Subclass representing faculty, library, and central student complex eateries.
 */
public class FacultyCafe extends CampusEatery {
    public FacultyCafe(
            String name,
            String location,
            double averagePrice,
            String menuItems,
            boolean open,
            String statusNote,
            String adminUsername,
            String adminPassword
    ) {
        super(name, location, averagePrice, menuItems, open, statusNote, adminUsername, adminPassword);
    }

    @Override
    public String getEateryType() {
        return "FACULTY";
    }

    @Override
    public String getDiningAdvisory() {
        return "Academic/Central Cafe: Best visited outside 12:00 PM - 1:30 PM lecture rush.";
    }
}
