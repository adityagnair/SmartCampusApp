package campus.model;

/** One line in the fee ledger. */
public class FeeRecord implements Billable {

    public enum Kind { RENT, MESS, FINE, OTHER }

    private final int residentId;
    private final Kind kind;
    private final String note;
    private final double amount;
    private boolean paid;

    public FeeRecord(int residentId, Kind kind, String note, double amount) throws InvalidFeeException {
        if (amount <= 0) {
            throw new InvalidFeeException("Fee amount must be greater than zero", amount);
        }
        this.residentId = residentId;
        this.kind = kind == null ? Kind.OTHER : kind;
        this.note = note == null ? "" : note.trim();
        this.amount = amount;
    }

    public int getResidentId() {
        return residentId;
    }

    public Kind getKind() {
        return kind;
    }

    public String getNote() {
        return note;
    }

    public double getAmount() {
        return amount;
    }

    public boolean isPaid() {
        return paid;
    }

    public void markPaid() {
        this.paid = true;
    }

    @Override
    public double monthlyBill() {
        return amount;
    }

    @Override
    public String billingLabel() {
        return kind + (note.isEmpty() ? "" : " · " + note);
    }

    public String describe() {
        return String.format("R#%d  %-6s Rs %8.2f  %s  %s",
                residentId, kind, amount, paid ? "PAID  " : "UNPAID", note);
    }
}
