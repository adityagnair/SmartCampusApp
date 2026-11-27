package campus.service;

import campus.model.AccommodationUnit;
import campus.model.FeePolicy;
import campus.model.FeeRecord;
import campus.model.HostelRoom;
import campus.model.InvalidFeeException;
import campus.model.Resident;
import campus.model.RoomAllocation;
import campus.model.RoomFullException;
import campus.model.StandardFeePolicy;
import campus.model.Warden;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * Business logic for the campus: residents, rooms, fees and reports.
 * The Swing layer never touches the collections directly.
 */
public class CampusManager {

    /** Unit II: final constant, part of every report header. */
    public static final String HOSTEL_CODE = "NEST-01";
    public static final int MAX_ROOM_CAPACITY = 4;
    public static final int MIN_ROOM_NUMBER = 100;

    /** Unit II: static shared counters. */
    private static int nextResidentId = 5001;
    private static int totalRoomsCreated = 0;

    private final List<Resident> residents = new ArrayList<>();
    private final List<FeeRecord> ledger = new ArrayList<>();
    private final List<Warden> wardens = new ArrayList<>();

    private final Set<String> roomCodes = new HashSet<>();
    private final Map<Integer, Resident> residentById = new HashMap<>();
    private final Map<String, HostelRoom> roomsByCode = new HashMap<>();

    private FeePolicy policy = new StandardFeePolicy(6500, 2200);

    public static synchronized int nextResidentId() {
        return nextResidentId++;
    }

    public static synchronized int getTotalRoomsCreated() {
        return totalRoomsCreated;
    }

    private static synchronized void countNewRoom() {
        totalRoomsCreated++;
    }

    public FeePolicy getPolicy() {
        return policy;
    }

    /** Unit II: swapping the policy changes behaviour without touching callers. */
    public void setPolicy(FeePolicy policy) {
        if (policy == null) {
            throw new IllegalArgumentException("Policy must not be null");
        }
        this.policy = policy;
    }

    // ------------------------------------------------------------------ rooms

    public HostelRoom addRoom(String code, int capacity, double monthlyRent, String block) {
        String normalised = code == null ? "" : code.trim().toUpperCase();
        if (normalised.isEmpty()) {
            throw new IllegalArgumentException("Room code must not be blank");
        }
        if (capacity > MAX_ROOM_CAPACITY) {
            throw new IllegalArgumentException(
                    "Capacity " + capacity + " exceeds the allowed maximum of " + MAX_ROOM_CAPACITY);
        }
        if (roomsByCode.containsKey(normalised)) {
            throw new IllegalArgumentException("Room " + normalised + " already exists");
        }
        HostelRoom room = new HostelRoom(normalised, capacity, monthlyRent, block);
        roomsByCode.put(room.getCode(), room);
        roomCodes.add(room.getCode());
        countNewRoom();
        return room;
    }

    public HostelRoom getRoom(String code) {
        return code == null ? null : roomsByCode.get(code.trim().toUpperCase());
    }

    public List<HostelRoom> getRooms() {
        List<HostelRoom> list = new ArrayList<>(roomsByCode.values());
        list.sort((a, b) -> a.getCode().compareTo(b.getCode()));
        return list;
    }

    public Set<String> getRoomCodes() {
        return Collections.unmodifiableSet(roomCodes);
    }

    // -------------------------------------------------------------- residents

    public Resident registerResident(String name, String course) {
        Resident resident = new Resident(nextResidentId(), name, course);
        residents.add(resident);
        residentById.put(resident.getId(), resident);
        return resident;
    }

    public void addWarden(Warden warden) {
        wardens.add(warden);
    }

    public List<Warden> getWardens() {
        return Collections.unmodifiableList(wardens);
    }

    public List<Resident> getResidents() {
        return Collections.unmodifiableList(residents);
    }

    public Collection<Resident> getAllResidentsById() {
        return residentById.values();
    }

    /** Overload 1: O(1) lookup by registration id through the HashMap. */
    public Resident searchResident(int id) {
        return residentById.get(id);
    }

    /** Overload 2: case-insensitive partial match across name, course, room and id. */
    public List<Resident> searchResident(String query) {
        List<Resident> hits = new ArrayList<>();
        for (Resident resident : residents) {
            if (resident.matches(query)) {
                hits.add(resident);
            }
        }
        return hits;
    }

    public RoomAllocation allocateRoom(int residentId, String roomCode) throws RoomFullException {
        Resident resident = residentById.get(residentId);
        if (resident == null) {
            throw new NoSuchElementException("No resident registered with id " + residentId);
        }
        HostelRoom target = getRoom(roomCode);
        if (target == null) {
            throw new NoSuchElementException("No room with code " + roomCode);
        }
        if (resident.getRoomCode() != null) {
            HostelRoom current = roomsByCode.get(resident.getRoomCode());
            if (current != null) {
                current.vacate(residentId);
            }
        }
        target.assign(resident);
        return new RoomAllocation(resident.getId(), resident.getName(), target.getCode(),
                target.getMonthlyRent(), target.getFreeBeds());
    }

    public boolean vacateRoom(int residentId) {
        for (HostelRoom room : roomsByCode.values()) {
            if (room.vacate(residentId)) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------- fees

    public FeeRecord addFee(int residentId, FeeRecord.Kind kind, String note, double amount)
            throws InvalidFeeException {
        Resident resident = residentById.get(residentId);
        if (resident == null) {
            throw new NoSuchElementException("No resident registered with id " + residentId);
        }
        FeeRecord record = new FeeRecord(residentId, kind, note, amount);
        resident.addFee(record);
        ledger.add(record);
        return record;
    }

    public List<FeeRecord> getLedger() {
        return Collections.unmodifiableList(ledger);
    }

    /**
     * Unit IV: String parsing. Accepts the shapes people actually type —
     * "6500", "Rs 12,500", "rs.500", "500/-", "\u20b9250", "1 500" — and throws
     * NumberFormatException with a readable message for anything else.
     */
    public static double parseAmount(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new NumberFormatException("Enter a fee amount");
        }
        String trimmed = raw.trim();
        String cleaned = trimmed
                .replace("/-", "")
                .replaceAll("(?i)rs\\.?|inr|rupees?", "")
                .replace("\u20B9", "")
                .replace(",", "")
                .replaceAll("[\\s\\u00A0\\u2009\\u202F]", "");
        if (cleaned.isEmpty()) {
            throw new NumberFormatException("Enter a fee amount");
        }
        double value;
        try {
            value = Double.parseDouble(cleaned);
        } catch (NumberFormatException ex) {
            throw new NumberFormatException("\"" + trimmed + "\" is not a valid amount");
        }
        if (!Double.isFinite(value)) {
            throw new NumberFormatException("\"" + trimmed + "\" is not a valid amount");
        }
        return value;
    }

    /** Maps a menu/combo label to a ledger kind (switch on String). */
    public static FeeRecord.Kind kindFrom(String label) {
        String key = label == null ? "" : label.trim().toUpperCase();
        switch (key) {
            case "RENT":
                return FeeRecord.Kind.RENT;
            case "MESS":
                return FeeRecord.Kind.MESS;
            case "FINE":
                return FeeRecord.Kind.FINE;
            case "OTHER":
                return FeeRecord.Kind.OTHER;
            default:
                throw new IllegalArgumentException("Unknown fee kind: " + label);
        }
    }

    /** Quoted fee for a resident through the current policy (dynamic dispatch). */
    public double quoteFee(Resident resident, int months) {
        return policy.computeFee(resident, months);
    }

    public double lateFine(double baseAmount, int daysLate) {
        return policy.lateFine(baseAmount, daysLate);
    }

    /** Unit V: Iterator used to remove settled records during traversal. */
    public int purgeSettled() {
        int removed = 0;
        Iterator<FeeRecord> iterator = ledger.iterator();
        while (iterator.hasNext()) {
            FeeRecord record = iterator.next();
            if (record.isPaid()) {
                iterator.remove();
                removed++;
            }
        }
        return removed;
    }

    public double totalOutstanding() {
        double total = 0;
        for (FeeRecord record : ledger) {
            if (!record.isPaid()) {
                total += record.getAmount();
            }
        }
        return total;
    }

    public double totalCollected() {
        double total = 0;
        for (FeeRecord record : ledger) {
            if (record.isPaid()) {
                total += record.getAmount();
            }
        }
        return total;
    }

    public int occupiedBeds() {
        int total = 0;
        for (AccommodationUnit unit : roomsByCode.values()) {
            total += unit.getOccupied();
        }
        return total;
    }

    public int totalBeds() {
        int total = 0;
        for (AccommodationUnit unit : roomsByCode.values()) {
            total += unit.getCapacity();
        }
        return total;
    }

    public int residentCount() {
        return residents.size();
    }

    /** Package-private helper used by ReportWorker (same package). */
    String packageAuditLine(FeeRecord record) {
        return "audit: resident " + record.getResidentId()
                + " · " + record.getKind()
                + " · Rs " + String.format("%.2f", record.getAmount());
    }
}
