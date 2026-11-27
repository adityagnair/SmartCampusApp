package campus.model;

/** Default campus pricing: rent plus mess per month. */
public class StandardFeePolicy extends FeePolicy {

    private final double monthlyRent;
    private final double messCharge;

    public StandardFeePolicy(double monthlyRent, double messCharge) {
        super("Standard");
        this.monthlyRent = monthlyRent;
        this.messCharge = messCharge;
    }

    @Override
    public double computeFee(Resident resident, int months) {
        if (months <= 0) {
            throw new IllegalArgumentException("Months must be positive");
        }
        return (monthlyRent + messCharge) * months;
    }
}
