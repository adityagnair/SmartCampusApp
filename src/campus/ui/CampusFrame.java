package campus.ui;

import campus.model.FeeRecord;
import campus.model.HostelRoom;
import campus.model.InvalidFeeException;
import campus.model.Resident;
import campus.model.RoomAllocation;
import campus.model.RoomFullException;
import campus.service.CampusManager;
import campus.service.ReportWorker;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Swing front end (Unit V). MVC split: this frame only calls CampusManager and
 * renders the collections it gets back.
 */
public class CampusFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private final CampusManager manager;

    private final DefaultListModel<String> residentModel = new DefaultListModel<>();
    private final JList<String> residentList = new JList<>(residentModel);
    private final List<Resident> visibleResidents = new ArrayList<>();

    private final JTextField nameField = new JTextField(14);
    private final JTextField courseField = new JTextField(14);
    private final JTextField searchField = new JTextField(14);
    private final JTextField idField = new JTextField(8);
    private final JTextField amountField = new JTextField(8);
    private final JComboBox<String> roomChooser = new JComboBox<>();
    private final JComboBox<String> kindChooser =
            new JComboBox<>(new String[] {"RENT", "MESS", "FINE", "OTHER"});
    private final JTextArea ledgerArea = new JTextArea(8, 52);
    private final JTextArea reportArea = new JTextArea(20, 64);
    private final JLabel statusLabel = new JLabel("Ready");
    private final StringBuffer reportBuffer = new StringBuffer();

    public CampusFrame(CampusManager manager) {
        super("Smart Campus & Hostel Management · " + CampusManager.HOSTEL_CODE);
        this.manager = manager;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(900, 700));
        setJMenuBar(buildMenu());

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Residents & Fees", buildMainTab());
        tabs.addTab("Summary Report", buildReportTab());

        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        root.add(tabs, BorderLayout.CENTER);
        root.add(statusLabel, BorderLayout.SOUTH);
        setContentPane(root);

        refreshRooms();
        refreshResidents(null);
        setSize(980, 760);
        setLocationRelativeTo(null);
    }

    // ------------------------------------------------------------------ menu

    private JMenuBar buildMenu() {
        JMenuBar bar = new JMenuBar();

        JMenu file = new JMenu("File");
        JMenuItem report = new JMenuItem("Generate Report");
        report.addActionListener(e -> generateReport());
        JMenuItem clear = new JMenuItem("Clear Form");
        clear.addActionListener(e -> clearForm());
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(e -> dispose());
        file.add(report);
        file.add(clear);
        file.addSeparator();
        file.add(exit);

        JMenu help = new JMenu("Help");
        JMenuItem about = new JMenuItem("About");
        about.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "Smart Campus & Hostel Management\nHostel " + CampusManager.HOSTEL_CODE
                        + " · max " + CampusManager.MAX_ROOM_CAPACITY + " beds per room",
                "About", JOptionPane.INFORMATION_MESSAGE));
        help.add(about);

        bar.add(file);
        bar.add(help);
        return bar;
    }

    // ------------------------------------------------------- residents & fees

    /** Residents list and the fee ledger share one tab: controls on top, split view below. */
    private JPanel buildMainTab() {
        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        form.add(new JLabel("Name:"));
        form.add(nameField);
        form.add(new JLabel("Course:"));
        form.add(courseField);
        JButton register = new JButton("Register");
        register.addActionListener(e -> registerResident());
        form.add(register);

        JButton clear = new JButton("Clear");
        clear.addActionListener(e -> clearForm());
        form.add(clear);

        JPanel search = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        search.add(new JLabel("Search:"));
        search.add(searchField);
        JButton find = new JButton("Find");
        find.addActionListener(e -> runSearch());
        search.add(find);
        JButton all = new JButton("Show all");
        all.addActionListener(e -> refreshResidents(null));
        search.add(all);

        JPanel allocateRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        allocateRow.add(new JLabel("Resident ID:"));
        allocateRow.add(idField);
        allocateRow.add(new JLabel("Room:"));
        allocateRow.add(roomChooser);
        JButton allocate = new JButton("Allocate");
        allocate.addActionListener(e -> allocate());
        allocateRow.add(allocate);

        JPanel feeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        feeRow.add(new JLabel("Fee kind:"));
        feeRow.add(kindChooser);
        feeRow.add(new JLabel("Amount:"));
        feeRow.add(amountField);
        JButton addFee = new JButton("Add fee");
        addFee.addActionListener(e -> addFee());
        feeRow.add(addFee);

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        JButton purge = new JButton("Purge settled");
        purge.addActionListener(e -> purgeSettled());
        actionRow.add(purge);
        JButton rooms = new JButton("Room status");
        rooms.addActionListener(e -> printRoomStatus());
        actionRow.add(rooms);

        JPanel controls = new JPanel(new GridLayout(5, 1, 0, 2));
        controls.add(form);
        controls.add(search);
        controls.add(allocateRow);
        controls.add(feeRow);
        controls.add(actionRow);

        residentList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        residentList.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        residentList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            int index = residentList.getSelectedIndex();
            if (index >= 0 && index < visibleResidents.size()) {
                Resident resident = visibleResidents.get(index);
                nameField.setText(resident.getName());
                courseField.setText(resident.getCourse());
                idField.setText(String.valueOf(resident.getId()));
                statusLabel.setText(resident.describe());
            }
        });

        ledgerArea.setEditable(false);
        ledgerArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        JScrollPane listScroll = new JScrollPane(residentList);
        listScroll.setBorder(BorderFactory.createTitledBorder("Residents"));
        JScrollPane ledgerScroll = new JScrollPane(ledgerArea);
        ledgerScroll.setBorder(BorderFactory.createTitledBorder("Fee log"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, listScroll, ledgerScroll);
        split.setResizeWeight(0.55);
        split.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));

        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.add(controls, BorderLayout.NORTH);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private void registerResident() {
        String name = nameField.getText();
        String course = courseField.getText();
        try {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("Enter a resident name first");
            }
            Resident resident = manager.registerResident(name, course);
            resident.setInstallment(0, 0);
            appendLedger("Registered " + resident.describe());
            clearForm();
            refreshResidents(null);
            statusLabel.setText("Registered #" + resident.getId() + " " + resident.getName());
        } catch (InvalidFeeException ex) {
            error("Fee problem: " + ex.getMessage());
        } catch (IllegalArgumentException ex) {
            error(ex.getMessage());
        } finally {
            searchField.requestFocusInWindow();
        }
    }

    private void runSearch() {
        String query = searchField.getText();
        try {
            // Numeric input goes through the int overload, text through the String one.
            int maybeId = Integer.parseInt(query.trim());
            Resident resident = manager.searchResident(maybeId);
            if (resident == null) {
                refreshResidents(null);
                statusLabel.setText("No resident with id " + maybeId);
            } else {
                List<Resident> one = new ArrayList<>();
                one.add(resident);
                renderResidents(one);
                statusLabel.setText("Matched by id: " + resident.describe());
            }
        } catch (NumberFormatException notAnId) {
            List<Resident> hits = manager.searchResident(query);
            renderResidents(hits);
            statusLabel.setText(hits.size() + " match(es) for \"" + query.trim() + "\"");
        }
    }

    private void allocate() {
        try {
            int id = Integer.parseInt(idField.getText().trim());
            Object selection = roomChooser.getSelectedItem();
            if (selection == null) {
                throw new IllegalStateException("No room available to allocate");
            }
            RoomAllocation allocation = manager.allocateRoom(id, selection.toString());
            appendLedger("Allocated " + allocation);
            refreshResidents(null);
            statusLabel.setText("Allocated " + allocation);
        } catch (NumberFormatException ex) {
            error("Resident ID must be a whole number: \"" + idField.getText() + "\"");
        } catch (RoomFullException | NoSuchElementException ex) {
            error(ex.getMessage());
        } catch (IllegalStateException ex) {
            error(ex.getMessage());
        }
    }

    private void addFee() {
        try {
            int id = Integer.parseInt(idField.getText().trim());
            double amount = CampusManager.parseAmount(amountField.getText());
            FeeRecord.Kind kind = CampusManager.kindFrom((String) kindChooser.getSelectedItem());
            FeeRecord record = manager.addFee(id, kind, "entered in UI", amount);
            appendLedger("Fee " + record.describe());
            amountField.setText("");
            refreshResidents(null);
            statusLabel.setText("Fee Rs " + String.format("%.2f", record.getAmount()) + " added");
        } catch (NumberFormatException ex) {
            error(ex.getMessage() != null ? ex.getMessage()
                    : "Amount must be a number, got \"" + amountField.getText() + "\"");
        } catch (InvalidFeeException | NoSuchElementException | IllegalArgumentException ex) {
            error(ex.getMessage());
        }
    }

    private void purgeSettled() {
        int removed = manager.purgeSettled();
        refreshResidents(null);
        statusLabel.setText(removed + " settled fee record(s) removed");
    }

    private void printRoomStatus() {
        appendLedger("--- rooms ---");
        for (HostelRoom room : manager.getRooms()) {
            appendLedger(room.describe());
        }
        refreshRooms();
    }

    // ---------------------------------------------------------------- reports

    private JPanel buildReportTab() {
        reportArea.setEditable(false);
        reportArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        JPanel side = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        JButton generate = new JButton("Generate report");
        generate.addActionListener(e -> generateReport());
        side.add(generate);

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.add(side, BorderLayout.NORTH);
        panel.add(new JScrollPane(reportArea), BorderLayout.CENTER);
        return panel;
    }

    /** Builds the report on a worker thread, joins it, then updates the UI. */
    private void generateReport() {
        reportArea.setText("Generating report on a background thread…");
        ReportWorker worker = new ReportWorker(manager, reportBuffer);
        Thread reporter = new Thread(worker, "report-worker");
        reporter.setPriority(Thread.NORM_PRIORITY - 1);
        reporter.start();

        Thread waiter = new Thread(() -> {
            try {
                while (reporter.isAlive()) {
                    reporter.join(200);
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            SwingUtilities.invokeLater(() -> {
                reportArea.setText(reportBuffer.toString());
                reportArea.setCaretPosition(0);
                statusLabel.setText("Report ready from " + reporter.getName());
            });
        }, "report-waiter");
        waiter.setDaemon(true);
        waiter.start();
    }

    // ---------------------------------------------------------------- helpers

    private void appendLedger(String line) {
        ledgerArea.append(line);
        ledgerArea.append("\n");
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(this, message, "Smart Campus", JOptionPane.WARNING_MESSAGE);
        statusLabel.setText("Error: " + message);
    }

    private void clearForm() {
        nameField.setText("");
        courseField.setText("");
        searchField.setText("");
        amountField.setText("");
        residentList.clearSelection();
        statusLabel.setText("Form cleared");
    }

    private void refreshResidents(List<Resident> filter) {
        if (filter == null) {
            renderResidents(manager.getResidents());
        } else {
            renderResidents(filter);
        }
    }

    private void renderResidents(List<Resident> list) {
        residentModel.clear();
        visibleResidents.clear();
        for (Resident resident : list) {
            visibleResidents.add(resident);
            residentModel.addElement(resident.describe());
        }
        if (residentModel.isEmpty()) {
            residentModel.addElement("(no residents yet)");
        }
    }

    private void refreshRooms() {
        Object selected = roomChooser.getSelectedItem();
        roomChooser.removeAllItems();
        for (String code : manager.getRoomCodes()) {
            roomChooser.addItem(code);
        }
        if (selected != null) {
            roomChooser.setSelectedItem(selected);
        }
    }
}
