package src;

/**
 * Model class representing a single student review stored in a plain Review[] array.
 */
public class Review {
    private String cafeName;
    private String matricNo;
    private int rating;
    private String comment;

    public Review(String cafeName, String matricNo, int rating, String comment) {
        this.cafeName = cafeName;
        this.matricNo = matricNo;
        this.rating = Math.max(1, Math.min(5, rating));
        this.comment = comment;
    }

    public String getCafeName() {
        return cafeName;
    }

    public String getMatricNo() {
        return matricNo;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public String toFileString() {
        return cafeName + "|" + matricNo + "|" + rating + "|" + comment;
    }

    public String toDisplayString() {
        String stars = "★".repeat(rating) + "☆".repeat(5 - rating);
        return String.format(
                "%s  [%s]\nBy Student %s: \"%s\"\n----------------------------------------",
                cafeName, stars, matricNo, comment
        );
    }
}

