package campus.model;

/** Thrown when a fee amount is not acceptable for the ledger. */
public class InvalidFeeException extends Exception {

    private static final long serialVersionUID = 1L;

    private final double amount;

    public InvalidFeeException(String message, double amount) {
        super(message);
        this.amount = amount;
    }

    public double getAmount() {
        return amount;
    }
}
