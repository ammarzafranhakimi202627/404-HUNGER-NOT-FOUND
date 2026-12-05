package src;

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
    
}
