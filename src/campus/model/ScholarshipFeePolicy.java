package campus.model;

/** Merit policy: 25% waiver for flagged residents. */
public class ScholarshipFeePolicy extends FeePolicy {

    private final double basePerMonth;
    private final double waiver;

    public ScholarshipFeePolicy(double basePerMonth, double waiver) {
        super("Scholarship");
        this.basePerMonth = basePerMonth;
        this.waiver = waiver;
    }

    @Override
    public double computeFee(Resident resident, int months) {
        if (months <= 0) {
            throw new IllegalArgumentException("Months must be positive");
        }
        double full = basePerMonth * months;
        return resident.isScholarship() ? full * (1 - waiver) : full;
    }
}
