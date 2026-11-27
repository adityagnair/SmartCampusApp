package campus.service;

import campus.model.FeeRecord;
import campus.model.HostelRoom;
import campus.model.Resident;

/**
 * Background report generator (Unit IV).
 * Runs off the UI thread, builds text in a StringBuffer, and writes into a
 * shared buffer under a synchronized block.
 */
public class ReportWorker implements Runnable {

    private final CampusManager manager;
    private final StringBuffer sharedReport;
    private final StringBuffer localLog = new StringBuffer();

    public ReportWorker(CampusManager manager, StringBuffer sharedReport) {
        this.manager = manager;
        this.sharedReport = sharedReport;
    }

    @Override
    public void run() {
        try {
            String body = buildReport();
            synchronized (sharedReport) {
                sharedReport.setLength(0);
                sharedReport.append(body);
            }
        } finally {
            System.out.println("[" + Thread.currentThread().getName()
                    + "] report worker finished, " + localLog.length() + " audit chars");
        }
    }

    /** Builds the whole summary; safe to call directly in tests or console mode. */
    public String buildReport() {
        StringBuffer out = new StringBuffer();
        out.append(ReportFormatter.header("Campus summary", CampusManager.HOSTEL_CODE));
        out.append(ReportFormatter.row("Policy", manager.getPolicy().getPolicyName()));
        out.append(ReportFormatter.row("Residents", String.valueOf(manager.residentCount())));
        out.append(ReportFormatter.row("Rooms", String.valueOf(CampusManager.getTotalRoomsCreated())));
        out.append(ReportFormatter.row("Beds occupied", manager.occupiedBeds() + " / " + manager.totalBeds()));
        out.append(ReportFormatter.row("Collected", "Rs " + String.format("%.2f", manager.totalCollected())));
        out.append(ReportFormatter.row("Outstanding", "Rs " + String.format("%.2f", manager.totalOutstanding())));
        out.append(ReportFormatter.rule(58));

        out.append("ROOMS\n");
        for (HostelRoom room : manager.getRooms()) {
            out.append("  ").append(room.describe()).append('\n');
        }

        out.append('\n').append("RESIDENTS\n");
        for (Resident resident : manager.getResidents()) {
            out.append("  ").append(resident.describe()).append('\n');
        }

        out.append('\n').append("FEE LEDGER\n");
        if (manager.getLedger().isEmpty()) {
            out.append("  (no fee entries)\n");
        } else {
            for (FeeRecord record : manager.getLedger()) {
                out.append("  ").append(record.describe()).append('\n');
                localLog.append(manager.packageAuditLine(record)).append('\n');
            }
        }

        out.append(ReportFormatter.rule(58));
        out.append(ReportFormatter.row("Generated", java.time.LocalDateTime.now()
                .withNano(0).toString()));
        return out.toString();
    }

    /** Unit II: small static nested helper dedicated to report formatting. */
    public static final class ReportFormatter {

        private ReportFormatter() {
        }

        public static String header(String title, String hostelCode) {
            return "==== " + title.toUpperCase() + " · " + hostelCode + " ====\n";
        }

        public static String row(String label, String value) {
            return String.format("%-18s %s%n", label, value);
        }

        public static String rule(int width) {
            return "-".repeat(width) + "\n";
        }
    }
}
