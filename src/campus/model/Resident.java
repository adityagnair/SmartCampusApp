package campus.model;

import java.util.ArrayList;
import java.util.List;

/**
 * A hostel resident. Demonstrates arrays, interfaces, String handling and
 * object references passed between methods.
 */
public class Resident extends Person implements Billable, Searchable {

    /** Unit I: a fixed number of fee installments kept in a primitive array. */
    private static final int INSTALLMENT_SLOTS = 3;

    private String course;
    private final double[] installments = new double[INSTALLMENT_SLOTS];
    private final List<FeeRecord> fees = new ArrayList<>();
    private String roomCode;
    private boolean scholarship;

    public Resident(int id, String name, String course) {
        super(id, name);
        setCourse(course);
    }

    public String getCourse() {
        return course;
    }

    /** Blank courses fall back to "Undeclared" so the table never shows an empty cell. */
    public void setCourse(String course) {
        this.course = course == null || course.trim().isEmpty() ? "Undeclared" : course.trim();
    }

    public String getRoomCode() {
        return roomCode;
    }

    public void setRoomCode(String roomCode) {
        this.roomCode = roomCode;
    }

    public boolean isScholarship() {
        return scholarship;
    }

    public void setScholarship(boolean scholarship) {
        this.scholarship = scholarship;
    }

    public void setInstallment(int index, double amount) throws InvalidFeeException {
        if (index < 0 || index >= INSTALLMENT_SLOTS) {
            throw new IllegalArgumentException("Installment index must be 0.." + (INSTALLMENT_SLOTS - 1));
        }
        if (amount < 0) {
            throw new InvalidFeeException("Installment cannot be negative", amount);
        }
        installments[index] = amount;
    }

    public double[] getInstallments() {
        return installments.clone();
    }

    public double installmentTotal() {
        double sum = 0;
        for (double value : installments) {
            sum += value;
        }
        return sum;
    }

    public void addFee(FeeRecord record) {
        fees.add(record);
    }

    public List<FeeRecord> getFees() {
        return fees;
    }

    public double outstanding() {
        double due = 0;
        for (FeeRecord record : fees) {
            if (!record.isPaid()) {
                due += record.getAmount();
            }
        }
        return due;
    }

    @Override
    public double monthlyBill() {
        return outstanding();
    }

    @Override
    public String billingLabel() {
        return "Outstanding for " + getName();
    }

    /** Free-text search across name, course, room and id (Unit IV String methods). */
    @Override
    public boolean matches(String query) {
        if (query == null) {
            return false;
        }
        String needle = query.trim().toLowerCase();
        if (needle.isEmpty()) {
            return true;
        }
        String room = roomCode == null ? "" : roomCode.toLowerCase();
        return getName().toLowerCase().contains(needle)
                || getCourse().toLowerCase().contains(needle)
                || room.contains(needle)
                || String.valueOf(getId()).contains(needle);
    }

    @Override
    public String describe() {
        String room = roomCode == null ? "unallocated" : roomCode;
        return String.format("#%d  %-16s %-14s room %-10s due Rs %.0f",
                getId(), getName(), course, room, outstanding());
    }
}
