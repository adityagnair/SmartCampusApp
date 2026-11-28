package campus.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Concrete leaf of CampusEntity -> AccommodationUnit -> HostelRoom.
 * Uses super() for the parent constructor and extends the parent's describe().
 */
public class HostelRoom extends AccommodationUnit implements Billable {

    private double monthlyRent;
    private final String block;
    private final List<Resident> occupants = new ArrayList<>();

    public HostelRoom(String code, int capacity, double monthlyRent, String block) {
        super(code, capacity);
        if (monthlyRent <= 0) {
            throw new IllegalArgumentException("Monthly rent must be greater than zero");
        }
        this.monthlyRent = monthlyRent;
        this.block = block == null ? "-" : block.trim().toUpperCase();
    }

    public void assign(Resident resident) throws RoomFullException {
        if (occupants.contains(resident)) {
            throw new IllegalStateException(resident.getName() + " is already in " + getCode());
        }
        claimBed();
        occupants.add(resident);
        resident.setRoomCode(getCode());
    }

    public boolean vacate(int residentId) {
        for (int i = 0; i < occupants.size(); i++) {
            if (occupants.get(i).getId() == residentId) {
                occupants.remove(i).setRoomCode(null);
                releaseBed();
                return true;
            }
        }
        return false;
    }

    public List<Resident> getOccupants() {
        return Collections.unmodifiableList(occupants);
    }

    public String getBlock() {
        return block;
    }

    public double getMonthlyRent() {
        return monthlyRent;
    }

    /** Rent revisions apply to future bills; ledger rows keep the amount billed. */
    public void setMonthlyRent(double monthlyRent) {
        if (monthlyRent <= 0) {
            throw new IllegalArgumentException("Monthly rent must be greater than zero");
        }
        this.monthlyRent = monthlyRent;
    }

    @Override
    public double monthlyBill() {
        return monthlyRent;
    }

    @Override
    public String billingLabel() {
        return "Room " + getCode() + " rent";
    }

    @Override
    public String describe() {
        return "Room " + super.describe()
                + " · block " + block
                + " · Rs " + String.format("%.0f", monthlyRent) + "/month";
    }
}
