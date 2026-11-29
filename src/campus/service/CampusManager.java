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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.TreeMap;

/**
 * Business logic for the campus: residents, rooms, fees and reports.
 * The Swing layer never touches the collections directly.
 */
public class CampusManager {

    /** Unit II: final constant, part of every report header. */
    public static final String HOSTEL_CODE = "NEST-01";
    public static final int MAX_ROOM_CAPACITY = 4;
    public static final int MIN_ROOM_NUMBER = 100;

    /** Folder under the user's home that keeps the data between runs. */
    private static final String DATA_FOLDER = ".smartcampus";
    private static final String DATA_FILE = "campus-data.txt";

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

    /**
     * Default store used for automatic save/load:
     * {@code <user home>/.smartcampus/campus-data.txt}.
     */
    public static Path defaultDataFile() {
        return Path.of(System.getProperty("user.home"), DATA_FOLDER, DATA_FILE);
    }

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

    /** Changes the rent used by future bills; already billed rows keep their amount. */
    public HostelRoom updateRoomRent(String code, double monthlyRent) {
        HostelRoom room = getRoom(code);
        if (room == null) {
            throw new NoSuchElementException("No room with code " + code);
        }
        room.setMonthlyRent(monthlyRent);
        return room;
    }

    /** A room can only be removed once every bed is free. */
    public void removeRoom(String code) {
        HostelRoom room = getRoom(code);
        if (room == null) {
            throw new NoSuchElementException("No room with code " + code);
        }
        if (room.getOccupied() > 0) {
            throw new IllegalStateException("Room " + room.getCode() + " still has "
                    + room.getOccupied() + " occupant(s); check them out first");
        }
        roomsByCode.remove(room.getCode());
        roomCodes.remove(room.getCode());
    }

    // -------------------------------------------------------------- residents

    public Resident registerResident(String name, String course) {
        Resident resident = new Resident(nextResidentId(), name, course);
        residents.add(resident);
        residentById.put(resident.getId(), resident);
        return resident;
    }

    /**
     * Overload: registers with an optional contact number. A blank phone is
     * stored as {@code null}, the same way {@link #updateResident} treats it.
     */
    public Resident registerResident(String name, String course, String phone) {
        Resident resident = registerResident(name, course);
        resident.setPhone(phone == null || phone.trim().isEmpty() ? null : phone);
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

    /** Edits the editable details of a resident; the id never changes. */
    public Resident updateResident(int id, String name, String course, String phone) {
        Resident resident = residentById.get(id);
        if (resident == null) {
            throw new NoSuchElementException("No resident registered with id " + id);
        }
        resident.setName(name);
        resident.setCourse(course);
        resident.setPhone(phone == null || phone.trim().isEmpty() ? null : phone);
        return resident;
    }

    public Resident setScholarship(int id, boolean scholarship) {
        Resident resident = residentById.get(id);
        if (resident == null) {
            throw new NoSuchElementException("No resident registered with id " + id);
        }
        resident.setScholarship(scholarship);
        return resident;
    }

    /**
     * Removes a resident completely: the bed is released and their ledger rows
     * leave with them, so the totals never keep paying for a deleted person.
     */
    public Resident removeResident(int id) {
        Resident resident = residentById.get(id);
        if (resident == null) {
            throw new NoSuchElementException("No resident registered with id " + id);
        }
        vacateRoom(id);
        Iterator<FeeRecord> iterator = ledger.iterator();
        while (iterator.hasNext()) {
            if (iterator.next().getResidentId() == id) {
                iterator.remove();
            }
        }
        residents.remove(resident);
        residentById.remove(id);
        return resident;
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
        return addFee(residentId, kind, note, amount, "");
    }

    /** Same charge with an optional YYYY-MM month so it filters with the rent run. */
    public FeeRecord addFee(int residentId, FeeRecord.Kind kind, String note, double amount,
                            String period) throws InvalidFeeException {
        Resident resident = residentById.get(residentId);
        if (resident == null) {
            throw new NoSuchElementException("No resident registered with id " + residentId);
        }
        String clean = period == null || period.trim().isEmpty() ? "" : normalisePeriod(period);
        FeeRecord record = new FeeRecord(residentId, kind, note, amount, clean);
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

    // -------------------------------------------------------------- rent run

    /**
     * Validates a billing month. Accepts only YYYY-MM so rent records can be
     * matched against each other without guessing at free-form dates.
     */
    public static String normalisePeriod(String raw) {
        String period = raw == null ? "" : raw.trim();
        if (period.isEmpty()) {
            throw new IllegalArgumentException("Enter a billing month, e.g. 2026-11");
        }
        if (!period.matches("\\d{4}-(0[1-9]|1[0-2])")) {
            throw new IllegalArgumentException(
                    "Use a month in YYYY-MM form, e.g. 2026-11 (got \"" + period + "\")");
        }
        return period;
    }

    /** True when this resident already carries a fee of that kind for the period. */
    public boolean hasFee(int residentId, FeeRecord.Kind kind, String period) {
        String clean = normalisePeriod(period);
        for (FeeRecord record : ledger) {
            if (record.getResidentId() == residentId
                    && record.getKind() == kind
                    && clean.equals(record.getPeriod())) {
                return true;
            }
        }
        return false;
    }

    /** Raises one month of room rent for a single occupant. */
    public FeeRecord billRent(int residentId, String period) {
        String clean = normalisePeriod(period);
        Resident resident = residentById.get(residentId);
        if (resident == null) {
            throw new NoSuchElementException("No resident registered with id " + residentId);
        }
        if (resident.getRoomCode() == null) {
            throw new IllegalStateException(
                    resident.getName() + " has no room, so there is no rent to bill");
        }
        HostelRoom room = roomsByCode.get(resident.getRoomCode());
        if (room == null) {
            throw new IllegalStateException("Resident " + residentId
                    + " points at missing room " + resident.getRoomCode());
        }
        if (hasFee(residentId, FeeRecord.Kind.RENT, clean)) {
            throw new IllegalStateException("Rent for " + clean
                    + " is already billed to " + resident.getName());
        }
        try {
            return addRentRecord(resident, room, clean);
        } catch (InvalidFeeException ex) {
            throw new IllegalStateException("Room rent is invalid: " + ex.getMessage(), ex);
        }
    }

    /**
     * Monthly run: bills the room rent to every occupied bed, skipping anyone
     * already billed for that month, so running it twice is harmless.
     */
    public List<FeeRecord> billAllRent(String period) {
        String clean = normalisePeriod(period);
        List<FeeRecord> created = new ArrayList<>();
        for (HostelRoom room : getRooms()) {
            for (Resident occupant : room.getOccupants()) {
                if (hasFee(occupant.getId(), FeeRecord.Kind.RENT, clean)) {
                    continue;
                }
                try {
                    created.add(addRentRecord(occupant, room, clean));
                } catch (InvalidFeeException ex) {
                    throw new IllegalStateException("Room " + room.getCode()
                            + " has an invalid rent: " + ex.getMessage(), ex);
                }
            }
        }
        return created;
    }

    private FeeRecord addRentRecord(Resident resident, HostelRoom room, String period)
            throws InvalidFeeException {
        FeeRecord record = new FeeRecord(resident.getId(), FeeRecord.Kind.RENT,
                "Room " + room.getCode() + " rent", room.getMonthlyRent(), period);
        resident.addFee(record);
        ledger.add(record);
        return record;
    }

    /** Records payment. Refuses a second payment so totals cannot double count. */
    public void markPaid(FeeRecord record) {
        if (record == null) {
            throw new IllegalArgumentException("Select a fee record first");
        }
        if (record.isPaid()) {
            throw new IllegalStateException("That record is already paid");
        }
        record.markPaid();
    }

    public double outstandingFor(int residentId) {
        Resident resident = residentById.get(residentId);
        return resident == null ? 0 : resident.outstanding();
    }

    /** Rent billed through the monthly run, for the report and the rent tab header. */
    public double rentBilled(String period) {
        String clean = normalisePeriod(period);
        double total = 0;
        for (FeeRecord record : ledger) {
            if (record.getKind() == FeeRecord.Kind.RENT && clean.equals(record.getPeriod())) {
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

    // ------------------------------------------------------- fines and stats

    /**
     * Applies the policy rule (2% of the base amount per day) to an unpaid
     * charge and posts the result as a FINE row in the same billing month.
     */
    public FeeRecord postLateFine(FeeRecord record, int daysLate) {
        if (record == null) {
            throw new IllegalArgumentException("Select a charge first");
        }
        if (record.isPaid()) {
            throw new IllegalStateException("That charge is already paid, so no fine applies");
        }
        if (daysLate <= 0) {
            throw new IllegalArgumentException("Enter at least 1 day late");
        }
        Resident resident = residentById.get(record.getResidentId());
        if (resident == null) {
            throw new NoSuchElementException("No resident registered with id " + record.getResidentId());
        }
        double amount = Math.round(policy.lateFine(record.getAmount(), daysLate) * 100.0) / 100.0;
        try {
            FeeRecord fine = new FeeRecord(resident.getId(), FeeRecord.Kind.FINE,
                    "Late fine · " + record.billingLabel() + " · " + daysLate + "d",
                    amount, record.getPeriod());
            resident.addFee(fine);
            ledger.add(fine);
            return fine;
        } catch (InvalidFeeException ex) {
            throw new IllegalStateException("Fine amount is invalid: " + ex.getMessage(), ex);
        }
    }

    public int unpaidCount() {
        int count = 0;
        for (FeeRecord record : ledger) {
            if (!record.isPaid()) {
                count++;
            }
        }
        return count;
    }

    public double occupancyRate() {
        int beds = totalBeds();
        return beds == 0 ? 0 : (100.0 * occupiedBeds()) / beds;
    }

    /** Course -> head count, sorted by course name for a stable report. */
    public Map<String, Integer> residentsPerCourse() {
        Map<String, Integer> counts = new TreeMap<>();
        for (Resident resident : residents) {
            counts.merge(resident.getCourse(), 1, Integer::sum);
        }
        return counts;
    }

    // ------------------------------------------------------------- persistence

    /**
     * Writes the whole campus to a small pipe-delimited text file. Values are
     * escaped so names containing a pipe survive the round trip.
     */
    public void saveTo(Path file) throws IOException {
        if (file == null) {
            throw new IllegalArgumentException("Choose a file to save to");
        }
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        StringBuilder out = new StringBuilder("# " + HOSTEL_CODE + " campus data v1\n");
        for (Warden warden : wardens) {
            out.append("WARDEN|").append(warden.getId()).append('|')
                    .append(escape(warden.getName())).append('|')
                    .append(escape(warden.getShift())).append('|')
                    .append(escape(warden.getBlock())).append('\n');
        }
        for (HostelRoom room : getRooms()) {
            out.append("ROOM|").append(escape(room.getCode())).append('|')
                    .append(room.getCapacity()).append('|')
                    .append(room.getMonthlyRent()).append('|')
                    .append(escape(room.getBlock())).append('\n');
        }
        for (Resident resident : residents) {
            out.append("RESIDENT|").append(resident.getId()).append('|')
                    .append(escape(resident.getName())).append('|')
                    .append(escape(resident.getCourse())).append('|')
                    .append(escape(resident.getPhone() == null ? "" : resident.getPhone())).append('|')
                    .append(escape(resident.getRoomCode() == null ? "" : resident.getRoomCode())).append('|')
                    .append(resident.isScholarship()).append('\n');
        }
        for (FeeRecord record : ledger) {
            out.append("FEE|").append(record.getResidentId()).append('|')
                    .append(record.getKind()).append('|')
                    .append(escape(record.getNote())).append('|')
                    .append(record.getAmount()).append('|')
                    .append(escape(record.getPeriod())).append('|')
                    .append(record.isPaid()).append('\n');
        }
        Files.writeString(file, out.toString(), StandardCharsets.UTF_8);
    }

    /**
     * Replaces the live campus with the contents of a saved file. The file is
     * parsed into temporary collections first, so a broken file leaves the
     * running data untouched.
     */
    public void loadFrom(Path file) throws IOException {
        if (file == null) {
            throw new IllegalArgumentException("Choose a file to load");
        }
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);

        List<Warden> newWardens = new ArrayList<>();
        Map<String, HostelRoom> newRooms = new HashMap<>();
        List<Resident> newResidents = new ArrayList<>();
        Map<Integer, Resident> newById = new HashMap<>();
        Map<Resident, String> roomLinks = new LinkedHashMap<>();
        List<FeeRecord> newLedger = new ArrayList<>();
        int maxResidentId = 0;
        int lineNo = 0;

        for (String raw : lines) {
            lineNo++;
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = splitRow(line);
            try {
                switch (parts[0]) {
                    case "WARDEN":
                        require(parts, 5);
                        newWardens.add(new Warden(Integer.parseInt(parts[1]), unescape(parts[2]),
                                unescape(parts[3]), unescape(parts[4])));
                        break;
                    case "ROOM": {
                        require(parts, 5);
                        int capacity = Integer.parseInt(parts[2]);
                        if (capacity > MAX_ROOM_CAPACITY) {
                            throw new IllegalArgumentException("capacity " + capacity
                                    + " exceeds the maximum of " + MAX_ROOM_CAPACITY);
                        }
                        HostelRoom room = new HostelRoom(unescape(parts[1]), capacity,
                                Double.parseDouble(parts[3]), unescape(parts[4]));
                        if (newRooms.put(room.getCode(), room) != null) {
                            throw new IllegalArgumentException("duplicate room " + room.getCode());
                        }
                        break;
                    }
                    case "RESIDENT": {
                        require(parts, 7);
                        int id = Integer.parseInt(parts[1]);
                        Resident resident = new Resident(id, unescape(parts[2]), unescape(parts[3]));
                        String phone = unescape(parts[4]);
                        if (!phone.isEmpty()) {
                            resident.setPhone(phone);
                        }
                        resident.setScholarship(Boolean.parseBoolean(parts[6]));
                        if (newById.put(id, resident) != null) {
                            throw new IllegalArgumentException("duplicate resident id " + id);
                        }
                        newResidents.add(resident);
                        String roomCode = unescape(parts[5]);
                        if (!roomCode.isEmpty()) {
                            roomLinks.put(resident, roomCode);
                        }
                        maxResidentId = Math.max(maxResidentId, id);
                        break;
                    }
                    case "FEE": {
                        require(parts, 7);
                        FeeRecord record = new FeeRecord(Integer.parseInt(parts[1]), kindFrom(parts[2]),
                                unescape(parts[3]), Double.parseDouble(parts[4]), unescape(parts[5]));
                        if (Boolean.parseBoolean(parts[6])) {
                            record.markPaid();
                        }
                        Resident owner = newById.get(record.getResidentId());
                        if (owner == null) {
                            throw new IllegalArgumentException("fee points at missing resident "
                                    + record.getResidentId());
                        }
                        owner.addFee(record);
                        newLedger.add(record);
                        break;
                    }
                    default:
                        throw new IllegalArgumentException("unknown record type \"" + parts[0] + "\"");
                }
            } catch (InvalidFeeException ex) {
                throw new IOException("Line " + lineNo + ": " + ex.getMessage(), ex);
            } catch (RuntimeException ex) {
                throw new IOException("Line " + lineNo + " is not valid: " + ex.getMessage(), ex);
            }
        }

        // Beds are claimed last, because a resident row can precede its room row.
        for (Map.Entry<Resident, String> link : roomLinks.entrySet()) {
            HostelRoom room = newRooms.get(link.getValue().trim().toUpperCase());
            if (room == null) {
                throw new IOException("Resident #" + link.getKey().getId()
                        + " points at missing room " + link.getValue());
            }
            try {
                room.assign(link.getKey());
            } catch (RoomFullException | IllegalStateException ex) {
                throw new IOException("Room " + room.getCode() + ": " + ex.getMessage(), ex);
            }
        }

        residents.clear();
        residents.addAll(newResidents);
        residentById.clear();
        residentById.putAll(newById);
        roomsByCode.clear();
        roomsByCode.putAll(newRooms);
        roomCodes.clear();
        roomCodes.addAll(newRooms.keySet());
        wardens.clear();
        wardens.addAll(newWardens);
        ledger.clear();
        ledger.addAll(newLedger);
        restoreCounters(maxResidentId, newRooms.size());
    }

    private static void require(String[] parts, int expected) {
        if (parts.length < expected) {
            throw new IllegalArgumentException("expected " + expected + " fields, found " + parts.length);
        }
    }

    /**
     * Splits one saved row on unescaped pipes, so a value that contains
     * {@code |} or {@code \\} written by {@link #escape} stays in one field.
     */
    private static String[] splitRow(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean escaped = false;
        for (char c : line.toCharArray()) {
            if (escaped) {
                field.append('\\').append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '|') {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        if (escaped) {
            field.append('\\');
        }
        fields.add(field.toString());
        return fields.toArray(new String[0]);
    }

    private static String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("|", "\\|");
    }

    private static String unescape(String value) {
        StringBuilder out = new StringBuilder();
        boolean escaped = false;
        for (char c : value.toCharArray()) {
            if (escaped) {
                out.append(c);
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static synchronized void restoreCounters(int maxResidentId, int roomCount) {
        if (maxResidentId >= nextResidentId) {
            nextResidentId = maxResidentId + 1;
        }
        if (roomCount > totalRoomsCreated) {
            totalRoomsCreated = roomCount;
        }
    }

    /** Package-private helper used by ReportWorker (same package). */
    String packageAuditLine(FeeRecord record) {
        return "audit: resident " + record.getResidentId()
                + " · " + record.getKind()
                + " · Rs " + String.format("%.2f", record.getAmount());
    }
}
