package src;

/**
 * Subclass representing Universiti Malaya residential college cafeterias (KK1 - KK13).
 */
public class ResidentialCafe extends CampusEatery {
    public ResidentialCafe(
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
        return "RESIDENTIAL";
    }

    @Override
    public String getDiningAdvisory() {
        return "Hostel Cafe: Convenient for dinner/supper and affordable student budget sets.";
    }
}
