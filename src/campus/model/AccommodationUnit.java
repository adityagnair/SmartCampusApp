package campus.model;

/**
 * Middle level of the hierarchy: anything that holds beds.
 * Capacity is immutable and enforced here so subclasses cannot break the rule.
 */
public abstract class AccommodationUnit extends CampusEntity {

    private final int capacity;
    private int occupied;

    protected AccommodationUnit(String code, int capacity) {
        super(code);
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be at least 1 bed");
        }
        this.capacity = capacity;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getOccupied() {
        return occupied;
    }

    public int getFreeBeds() {
        return capacity - occupied;
    }

    public boolean isFull() {
        return occupied >= capacity;
    }

    /** protected helper: only subclasses may change occupancy directly. */
    protected void claimBed() throws RoomFullException {
        if (isFull()) {
            throw new RoomFullException(getCode() + " is full (" + capacity + " beds)");
        }
        occupied++;
    }

    protected void releaseBed() {
        if (occupied > 0) {
            occupied--;
        }
    }

    @Override
    public String describe() {
        return getCode() + " (" + occupied + "/" + capacity + " beds)";
    }
}
