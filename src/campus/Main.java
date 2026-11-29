package campus;

import campus.model.FeePolicy;
import campus.model.FeeRecord;
import campus.model.InvalidFeeException;
import campus.model.Resident;
import campus.model.RoomAllocation;
import campus.model.RoomFullException;
import campus.model.ScholarshipFeePolicy;
import campus.model.StandardFeePolicy;
import campus.model.Warden;
import campus.service.CampusManager;
import campus.service.ReportWorker;
import campus.ui.CampusFrame;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Entry point. Runs the Swing UI by default, or a scripted console demo with
 * {@code --console} (also used when no display is available).
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        boolean console = false;
        for (String arg : args) {
            if (arg.equalsIgnoreCase("--console")) {
                console = true;
            }
        }

        if (console || GraphicsEnvironment.isHeadless()) {
            runConsoleDemo(seed());
            return;
        }

        CampusManager manager = loadSavedData();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                manager.saveTo(CampusManager.defaultDataFile());
            } catch (IOException | RuntimeException ex) {
                System.out.println("Could not save campus data: " + ex.getMessage());
            }
        }, "campus-autosave"));

        SwingUtilities.invokeLater(() -> {
            CampusFrame frame = new CampusFrame(manager);
            frame.setVisible(true);
        });
    }

    /**
     * Restores the data written by the previous run. The first launch is seeded
     * with sample rooms and a warden so the app is usable straight away; a file
     * that cannot be read is moved aside instead of being overwritten.
     */
    private static CampusManager loadSavedData() {
        Path file = CampusManager.defaultDataFile();
        CampusManager manager = new CampusManager();
        if (Files.exists(file)) {
            try {
                manager.loadFrom(file);
                System.out.println("Loaded saved data from " + file);
                return manager;
            } catch (IOException | RuntimeException ex) {
                Path backup = file.resolveSibling("campus-data.unreadable.txt");
                try {
                    Files.move(file, backup, StandardCopyOption.REPLACE_EXISTING);
                    System.out.println("Saved data unreadable (" + ex.getMessage()
                            + "); moved to " + backup);
                } catch (IOException move) {
                    System.out.println("Saved data unreadable: " + ex.getMessage());
                }
            }
        }
        manager = seed();
        try {
            manager.saveTo(file);
        } catch (IOException ex) {
            System.out.println("Could not create " + file + ": " + ex.getMessage());
        }
        return manager;
    }

    /** Shared starting data for both the GUI and the console demo. */
    private static CampusManager seed() {
        CampusManager manager = new CampusManager();
        manager.addRoom("A-101", 2, 6500, "A");
        manager.addRoom("A-102", 3, 6000, "A");
        manager.addRoom("B-201", 1, 8000, "B");
        manager.addWarden(new Warden(9001, "Meera Rao", "night", "A"));
        return manager;
    }

    private static void runConsoleDemo(CampusManager manager) {
        System.out.println("=== Smart Campus & Hostel Management (console mode) ===");
        System.out.println("Hostel " + CampusManager.HOSTEL_CODE
                + " · max " + CampusManager.MAX_ROOM_CAPACITY + " beds per room");
        System.out.println();

        // Unit I/IV: normalising raw input before use.
        Resident aarav = manager.registerResident("  aarav sharma ", "B.Sc CS");
        Resident diya = manager.registerResident("DIYA  Menon", "B.Com");
        Resident kabir = manager.registerResident("Kabir Nair", "B.Tech ECE");
        Resident isha = manager.registerResident("Isha Verma", "B.A English");
        diya.setScholarship(true);

        System.out.println("Registered " + manager.residentCount() + " residents;"
                + " next id will be " + CampusManager.nextResidentId());
        for (Resident resident : manager.getResidents()) {
            System.out.println("  " + resident.describe());
        }
        System.out.println();

        // Unit III: allocation with custom checked exceptions.
        System.out.println("-- room allocation --");
        try {
            RoomAllocation first = manager.allocateRoom(aarav.getId(), "a-101");
            System.out.println("OK  " + first);
            RoomAllocation second = manager.allocateRoom(diya.getId(), "A-101");
            System.out.println("OK  " + second);
            RoomAllocation third = manager.allocateRoom(kabir.getId(), "A-101");
            System.out.println("OK  " + third);
        } catch (RoomFullException ex) {
            System.out.println("Blocked: " + ex.getMessage());
        } finally {
            System.out.println("Allocation pass finished.");
        }

        try {
            manager.allocateRoom(999_999, "B-201");
        } catch (NoSuchElementException | RoomFullException ex) {
            System.out.println("Missing record: " + ex.getMessage());
        }

        try {
            manager.allocateRoom(isha.getId(), "B-201");
            System.out.println("OK  Isha placed in B-201");
        } catch (RoomFullException | NoSuchElementException ex) {
            System.out.println("Blocked: " + ex.getMessage());
        }

        System.out.println();
        System.out.println("-- fee ledger --");
        try {
            manager.addFee(aarav.getId(), FeeRecord.Kind.RENT, "November rent", 6500);
            FeeRecord mess = manager.addFee(aarav.getId(), FeeRecord.Kind.MESS, "mess advance", 2200);
            mess.markPaid();
            manager.addFee(diya.getId(), FeeRecord.Kind.RENT, "November rent", 6000);
        } catch (InvalidFeeException ex) {
            System.out.println("Rejected: " + ex.getMessage());
        }

        try {
            manager.addFee(kabir.getId(), FeeRecord.Kind.FINE, "late return", -500);
        } catch (InvalidFeeException ex) {
            System.out.println("Rejected fee of Rs " + ex.getAmount() + ": " + ex.getMessage());
        }

        try {
            double amount = CampusManager.parseAmount("Rs 12,500");
            System.out.println("Parsed amount: " + amount);
            double bad = CampusManager.parseAmount("twelve");
            System.out.println("Should not print: " + bad);
        } catch (NumberFormatException ex) {
            System.out.println("Bad number: " + ex.getMessage());
        }

        for (FeeRecord record : manager.getLedger()) {
            System.out.println("  " + record.describe());
        }

        System.out.println();
        System.out.println("-- monthly rent run --");
        try {
            String period = CampusManager.normalisePeriod("2026-11");
            List<FeeRecord> billed = manager.billAllRent(period);
            System.out.println("Billed " + billed.size() + " rent record(s) for " + period
                    + " (Rs " + String.format("%.2f", manager.rentBilled(period)) + ")");
            for (FeeRecord record : billed) {
                System.out.println("  " + record.describe());
            }
            manager.markPaid(billed.get(0));
            System.out.println("Marked paid: " + billed.get(0).billingLabel());
            System.out.println("Second run created " + manager.billAllRent(period).size()
                    + " duplicate(s) - idempotent");
            try {
                manager.billAllRent("Nov 2026");
            } catch (IllegalArgumentException ex) {
                System.out.println("Bad period rejected: " + ex.getMessage());
            }
        } catch (IllegalStateException ex) {
            System.out.println("Rent run blocked: " + ex.getMessage());
        }

        try {
            manager.billRent(isha.getId(), "2026-12");
        } catch (IllegalStateException | NoSuchElementException ex) {
            System.out.println("Single bill blocked: " + ex.getMessage());
        }

        System.out.println();
        System.out.println("-- late fine, one-off charge and edits --");
        FeeRecord unpaidRent = null;
        for (FeeRecord record : manager.getLedger()) {
            if (!record.isPaid() && record.getKind() == FeeRecord.Kind.RENT) {
                unpaidRent = record;
                break;
            }
        }
        if (unpaidRent != null) {
            FeeRecord fine = manager.postLateFine(unpaidRent, 5);
            System.out.println("Posted " + fine.describe());
        }
        try {
            manager.addFee(kabir.getId(), FeeRecord.Kind.MESS, "mess card", 2200, "2026-11");
            manager.updateResident(kabir.getId(), "Kabir Nair", "B.Tech ECE", "98450 11223");
            manager.updateRoomRent("B-201", 8500);
            System.out.println("Updated " + manager.searchResident(kabir.getId()).describe()
                    + " · B-201 now Rs " + manager.getRoom("B-201").getMonthlyRent());
            System.out.println("Occupancy " + String.format("%.1f", manager.occupancyRate())
                    + "% · unpaid charges " + manager.unpaidCount()
                    + " · by course " + manager.residentsPerCourse());
        } catch (InvalidFeeException | IllegalArgumentException | NoSuchElementException ex) {
            System.out.println("Blocked: " + ex.getMessage());
        }

        System.out.println();
        System.out.println("-- save / load round trip --");
        try {
            Path file = Files.createTempFile("campus-", ".txt");
            manager.saveTo(file);
            CampusManager restored = new CampusManager();
            restored.loadFrom(file);
            System.out.println("Saved " + file.getFileName() + " (" + Files.size(file) + " bytes); reloaded "
                    + restored.residentCount() + " resident(s), " + restored.getRooms().size()
                    + " room(s), " + restored.getLedger().size() + " ledger row(s)");
            System.out.println("Reloaded occupancy "
                    + String.format("%.1f", restored.occupancyRate())
                    + "% · outstanding Rs " + String.format("%.2f", restored.totalOutstanding()));
            Files.deleteIfExists(file);
        } catch (IOException | RuntimeException ex) {
            System.out.println("Storage problem: " + ex.getMessage());
        }

        System.out.println();
        System.out.println("-- search (overloads) --");
        System.out.println("By id " + kabir.getId() + ": " + manager.searchResident(kabir.getId()).describe());
        List<Resident> matches = manager.searchResident("a");
        System.out.println("By text \"a\": " + matches.size() + " hit(s)");
        for (Resident resident : matches) {
            System.out.println("  " + resident.getName().toUpperCase() + " · " + resident.getCourse());
        }
        System.out.println("Id string check: " + manager.searchResident("5002").size() + " hit(s) for \"5002\"");

        System.out.println();
        System.out.println("-- fee policy (dynamic dispatch) --");
        FeePolicy policy = new StandardFeePolicy(6500, 2200);
        System.out.println(policy.getPolicyName() + " for 3 months: " + policy.computeFee(aarav, 3));
        policy = new ScholarshipFeePolicy(8700, 0.25);
        System.out.println(policy.getPolicyName() + " for Diya (scholarship): " + policy.computeFee(diya, 3));
        System.out.println("Late fine (10 days on 8700): " + policy.lateFine(8700, 10));
        manager.setPolicy(policy);

        System.out.println();
        System.out.println("-- background report thread --");
        StringBuffer shared = new StringBuffer();
        ReportWorker worker = new ReportWorker(manager, shared);
        Thread thread = new Thread(worker, "report-worker");
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        thread.start();
        try {
            while (thread.isAlive()) {
                thread.join(100);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            System.out.println("Report interrupted");
        }
        System.out.println(shared.toString());

        System.out.println("Outstanding: Rs " + manager.totalOutstanding()
                + " · collected: Rs " + manager.totalCollected());
        System.out.println("Purged settled records: " + manager.purgeSettled());
    }

}
