package campus.model;

/** Unit III: interface decoupling billing from concrete classes. */
public interface Billable {

    double monthlyBill();

    String billingLabel();

    /** Default method keeps formatting in one place. */
    default String billLine() {
        return billingLabel() + ": Rs " + String.format("%.2f", monthlyBill());
    }
}
