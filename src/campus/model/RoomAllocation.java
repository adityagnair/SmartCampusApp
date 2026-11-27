package campus.model;

/** Unit I: a summary object returned by reference from an allocation call. */
public class RoomAllocation {

    private final int residentId;
    private final String residentName;
    private final String roomCode;
    private final double monthlyRent;
    private final int freeBedsLeft;

    public RoomAllocation(int residentId, String residentName, String roomCode,
                          double monthlyRent, int freeBedsLeft) {
        this.residentId = residentId;
        this.residentName = residentName;
        this.roomCode = roomCode;
        this.monthlyRent = monthlyRent;
        this.freeBedsLeft = freeBedsLeft;
    }

    public int getResidentId() {
        return residentId;
    }

    public String getResidentName() {
        return residentName;
    }

    public String getRoomCode() {
        return roomCode;
    }

    public double getMonthlyRent() {
        return monthlyRent;
    }

    public int getFreeBedsLeft() {
        return freeBedsLeft;
    }

    @Override
    public String toString() {
        return residentName + " (#" + residentId + ") -> room " + roomCode
                + " @ Rs " + String.format("%.0f", monthlyRent) + "/month, "
                + freeBedsLeft + " bed(s) left";
    }
}
