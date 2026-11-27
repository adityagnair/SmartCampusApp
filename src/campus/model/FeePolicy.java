package campus.model;

/**
 * Unit II: abstract class with an overridable rule and a final rule that
 * subclasses cannot change.
 */
public abstract class FeePolicy {

    private final String policyName;

    protected FeePolicy(String policyName) {
        this.policyName = policyName;
    }

    public final String getPolicyName() {
        return policyName;
    }

    /** Overridden by each concrete policy; called through dynamic dispatch. */
    public abstract double computeFee(Resident resident, int months);

    /** Business rule that must stay identical for every policy. */
    public final double lateFine(double baseAmount, int daysLate) {
        if (baseAmount <= 0) {
            throw new IllegalArgumentException("Base amount must be positive");
        }
        if (daysLate <= 0) {
            return 0;
        }
        return baseAmount * 0.02 * daysLate;
    }

    @Override
    public String toString() {
        return policyName + " fee policy";
    }
}
