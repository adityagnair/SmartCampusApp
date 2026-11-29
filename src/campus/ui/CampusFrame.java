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
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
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

    private final JTextField nameField = new JTextField();
    private final JTextField courseField = new JTextField();
    private final JTextField phoneField = new JTextField();
    private final JTextField searchField = new JTextField(18);
    private final JTextField periodField = new JTextField(8);

    private final JTable residentTable =
            makeTable("ID", "Name", "Course", "Phone", "Room", "Due (Rs)");
    private final JTable roomTable =
            makeTable("Room", "Block", "Beds", "Occupied", "Free", "Rent / month", "Occupants");
    private final JTable feeTable =
            makeTable("ID", "Resident", "Kind", "Period", "Detail", "Amount (Rs)", "Status");

    private final JComboBox<Resident> residentChooser = new JComboBox<>();
    private final JComboBox<String> roomChooser = new JComboBox<>();

    private final JTextArea reportArea = new JTextArea(20, 64);
    private final JLabel statusLabel = new JLabel("Ready");
    private final JLabel totalsLabel = new JLabel(" ");
    private final StringBuffer reportBuffer = new StringBuffer();

    /** Rows currently shown, so table selections map back to model objects. */
    private final List<Resident> visibleResidents = new ArrayList<>();
    private final List<FeeRecord> visibleFees = new ArrayList<>();
    private List<Resident> residentFilter;

    public CampusFrame(CampusManager manager) {
        super("Smart Campus & Hostel Management · " + CampusManager.HOSTEL_CODE);
        this.manager = manager;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(900, 620));
        setJMenuBar(buildMenu());

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Residents", buildResidentsTab());
        tabs.addTab("Rooms & Allotment", buildRoomsTab());
        tabs.addTab("Rent", buildRentTab());
        tabs.addTab("Summary Report", buildReportTab());

        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.setBorder(BorderFactory.createEmptyBorder(10, 10, 8, 10));
        root.add(tabs, BorderLayout.CENTER);
        root.add(statusLabel, BorderLayout.SOUTH);
        setContentPane(root);

        periodField.setText(YearMonth.now().toString());
        refreshAll();
        status("Changes are saved automatically to " + storeFile());
        setSize(1010, 720);
        setLocationRelativeTo(null);

        SwingUtilities.invokeLater(nameField::requestFocusInWindow);
    }

    // ------------------------------------------------------------------ menu

    private JMenuBar buildMenu() {
        JMenuBar bar = new JMenuBar();

        JMenu file = new JMenu("File");
        JMenuItem report = new JMenuItem("Generate Report");
        report.addActionListener(e -> generateReport());
        JMenuItem clear = new JMenuItem("Clear Form");
        clear.addActionListener(e -> clearForm());
        JMenuItem export = new JMenuItem("Export report…");
        export.addActionListener(e -> exportReport());
        JMenuItem save = new JMenuItem("Save data…");
        save.addActionListener(e -> saveData());
        JMenuItem load = new JMenuItem("Load data…");
        load.addActionListener(e -> loadData());
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(e -> dispose());
        file.add(report);
        file.add(export);
        file.addSeparator();
        file.add(save);
        file.add(load);
        file.addSeparator();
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

    // -------------------------------------------------------------- residents

    /** Keep registration to name, course and one button; search filters the list. */
    private JPanel buildResidentsTab() {
        Font fieldFont = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
        nameField.setColumns(16);
        courseField.setColumns(14);
        phoneField.setColumns(12);
        nameField.setFont(fieldFont);
        courseField.setFont(fieldFont);
        phoneField.setFont(fieldFont);

        JButton register = new JButton("Register resident");
        register.setFont(fieldFont);
        register.addActionListener(e -> registerResident());
        JButton clear = new JButton("Clear");
        clear.addActionListener(e -> clearForm());

        // Grid instead of a flow: the fields share the spare width, while the
        // labels and buttons keep their size, so nothing falls off a narrow window.
        JPanel registerRow = new JPanel(new GridBagLayout());
        GridBagConstraints cell = new GridBagConstraints();
        cell.gridy = 0;
        cell.insets = new Insets(4, 4, 4, 4);
        cell.anchor = GridBagConstraints.WEST;
        int column = 0;

        cell.gridx = column++;
        cell.weightx = 0;
        cell.fill = GridBagConstraints.NONE;
        registerRow.add(new JLabel("Name:"), cell);
        cell.gridx = column++;
        cell.weightx = 1;
        cell.fill = GridBagConstraints.HORIZONTAL;
        registerRow.add(nameField, cell);

        cell.gridx = column++;
        cell.weightx = 0;
        cell.fill = GridBagConstraints.NONE;
        registerRow.add(new JLabel("Course:"), cell);
        cell.gridx = column++;
        cell.weightx = 1;
        cell.fill = GridBagConstraints.HORIZONTAL;
        registerRow.add(courseField, cell);

        cell.gridx = column++;
        cell.weightx = 0;
        cell.fill = GridBagConstraints.NONE;
        registerRow.add(new JLabel("Phone (optional):"), cell);
        cell.gridx = column++;
        cell.weightx = 1;
        cell.fill = GridBagConstraints.HORIZONTAL;
        registerRow.add(phoneField, cell);

        cell.gridx = column++;
        cell.weightx = 0;
        cell.fill = GridBagConstraints.NONE;
        registerRow.add(register, cell);
        cell.gridx = column;
        registerRow.add(clear, cell);

        JButton find = new JButton("Find");
        find.addActionListener(e -> runSearch());
        JButton showAll = new JButton("Show all");
        showAll.addActionListener(e -> {
            searchField.setText("");
            residentFilter = null;
            refreshResidentsTable();
            status("Showing all residents");
        });
        searchField.addActionListener(e -> runSearch());

        JButton edit = new JButton("Edit selected");
        edit.addActionListener(e -> editSelectedResident());
        JButton remove = new JButton("Remove");
        remove.addActionListener(e -> removeSelectedResident());

        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        searchRow.add(new JLabel("Search:"));
        searchRow.add(searchField);
        searchRow.add(find);
        searchRow.add(showAll);
        searchRow.add(edit);
        searchRow.add(remove);

        nameField.addActionListener(e -> courseField.requestFocusInWindow());
        courseField.addActionListener(e -> phoneField.requestFocusInWindow());
        phoneField.addActionListener(e -> registerResident());

        residentTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        residentTable.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            Resident selected = selectedResident();
            if (selected != null) {
                status(selected.getName() + " · " + selected.getCourse()
                        + " · room " + (selected.getRoomCode() == null ? "unallocated" : selected.getRoomCode())
                        + " · due Rs " + money(selected.outstanding()));
            }
        });

        JPanel top = new JPanel(new BorderLayout());
        top.add(registerRow, BorderLayout.NORTH);
        top.add(searchRow, BorderLayout.CENTER);

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.add(top, BorderLayout.NORTH);
        panel.add(new JScrollPane(residentTable), BorderLayout.CENTER);
        return panel;
    }

    private void registerResident() {
        String name = nameField.getText();
        String course = courseField.getText();
        try {
            if (name == null || name.trim().isEmpty()) {
                throw new IllegalArgumentException("Enter a resident name first");
            }
            Resident resident = manager.registerResident(name, course, phoneField.getText());
            resident.setInstallment(0, 0);
            clearForm();
            residentFilter = null;
            refreshAll();
            int row = visibleResidents.indexOf(resident);
            if (row >= 0) {
                residentTable.setRowSelectionInterval(row, row);
            }
            status("Registered #" + resident.getId() + " " + resident.getName()
                    + (resident.getPhone() == null ? "" : " · " + resident.getPhone())
                    + " · allot a room on the Rooms & Allotment tab");
        } catch (InvalidFeeException ex) {
            error("Fee problem: " + ex.getMessage());
        } catch (IllegalArgumentException ex) {
            error(ex.getMessage());
        } finally {
            nameField.requestFocusInWindow();
        }
    }

    private void runSearch() {
        String query = searchField.getText();
        if (query == null || query.trim().isEmpty()) {
            residentFilter = null;
        } else {
            residentFilter = manager.searchResident(query);
        }
        refreshResidentsTable();
        int hits = visibleResidents.size();
        status(query == null || query.trim().isEmpty()
                ? "Showing all residents"
                : hits + " resident(s) matching \"" + query.trim() + "\"");
    }

    // ----------------------------------------------------- rooms & allotment

    private JPanel buildRoomsTab() {
        residentChooser.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof Resident) {
                    Resident resident = (Resident) value;
                    setText("#" + resident.getId() + " " + resident.getName()
                            + (resident.getRoomCode() == null ? " · no room" : " · " + resident.getRoomCode()));
                }
                return this;
            }
        });

        JButton allot = new JButton("Allot bed");
        allot.addActionListener(e -> allotRoom());
        JButton checkOut = new JButton("Check out");
        checkOut.addActionListener(e -> checkOut());

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        actionRow.add(new JLabel("Resident:"));
        actionRow.add(residentChooser);
        actionRow.add(new JLabel("Room:"));
        actionRow.add(roomChooser);
        actionRow.add(allot);
        actionRow.add(checkOut);

        JButton addRoom = new JButton("Add room…");
        addRoom.addActionListener(e -> addRoom());
        JButton removeRoom = new JButton("Remove room");
        removeRoom.addActionListener(e -> removeRoom());
        JButton changeRent = new JButton("Change rent…");
        changeRent.addActionListener(e -> changeRoomRent());

        JPanel manageRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        manageRow.add(addRoom);
        manageRow.add(removeRoom);
        manageRow.add(changeRent);

        JPanel north = new JPanel(new BorderLayout());
        north.add(actionRow, BorderLayout.NORTH);
        north.add(manageRow, BorderLayout.CENTER);

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.add(north, BorderLayout.NORTH);
        panel.add(new JScrollPane(roomTable), BorderLayout.CENTER);
        return panel;
    }

    private void allotRoom() {
        Resident resident = (Resident) residentChooser.getSelectedItem();
        String roomCode = (String) roomChooser.getSelectedItem();
        try {
            if (resident == null) {
                throw new IllegalStateException("Register a resident first");
            }
            if (roomCode == null) {
                throw new IllegalStateException("No room available to allot");
            }
            RoomAllocation allocation = manager.allocateRoom(resident.getId(), roomCode);
            refreshAll();
            status("Allotted " + allocation);
        } catch (RoomFullException | NoSuchElementException | IllegalStateException ex) {
            error(ex.getMessage());
        }
    }

    private void checkOut() {
        Resident resident = (Resident) residentChooser.getSelectedItem();
        if (resident == null) {
            error("Select a resident to check out");
            return;
        }
        if (resident.getRoomCode() == null) {
            error(resident.getName() + " is not in any room");
            return;
        }
        String code = resident.getRoomCode();
        if (manager.vacateRoom(resident.getId())) {
            refreshAll();
            status(resident.getName() + " checked out of " + code + " · rent history kept");
        } else {
            error("Could not check out " + resident.getName());
        }
    }

    // ------------------------------------------------------------------- rent

    private JPanel buildRentTab() {
        Font fieldFont = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
        periodField.setFont(fieldFont);
        periodField.setColumns(8);

        JButton bill = new JButton("Bill rent for occupied beds");
        bill.addActionListener(e -> billRent());
        JButton markPaid = new JButton("Mark selected paid");
        markPaid.addActionListener(e -> markSelectedPaid());
        JButton purge = new JButton("Purge paid");
        purge.addActionListener(e -> purgePaid());
        JButton billOne = new JButton("Bill selected resident");
        billOne.addActionListener(e -> billSelectedResident());
        JButton charge = new JButton("Add charge…");
        charge.addActionListener(e -> addCharge());
        JButton fine = new JButton("Late fine…");
        fine.addActionListener(e -> postLateFine());

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        actionRow.add(new JLabel("Billing month (YYYY-MM):"));
        actionRow.add(periodField);
        actionRow.add(bill);
        actionRow.add(markPaid);
        actionRow.add(purge);
        actionRow.add(billOne);
        actionRow.add(charge);
        actionRow.add(fine);

        totalsLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        footer.add(totalsLabel);

        feeTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        feeTable.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            FeeRecord record = selectedFee();
            if (record != null) {
                Resident owner = manager.searchResident(record.getResidentId());
                status((owner == null ? "R#" + record.getResidentId() : owner.getName())
                        + " · " + record.billingLabel()
                        + " · Rs " + money(record.getAmount())
                        + " · " + (record.isPaid() ? "paid" : "unpaid"));
            }
        });

        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.add(actionRow, BorderLayout.NORTH);
        panel.add(new JScrollPane(feeTable), BorderLayout.CENTER);
        panel.add(footer, BorderLayout.SOUTH);
        return panel;
    }

    private void billRent() {
        try {
            String period = CampusManager.normalisePeriod(periodField.getText());
            List<FeeRecord> created = manager.billAllRent(period);
            periodField.setText(period);
            refreshAll();
            if (created.isEmpty()) {
                status("Nothing billed for " + period
                        + " · every occupied bed is already billed (or no beds are occupied)");
            } else {
                double sum = 0;
                for (FeeRecord record : created) {
                    sum += record.getAmount();
                }
                status("Billed " + created.size() + " rent record(s) for " + period
                        + " · Rs " + money(sum));
            }
        } catch (IllegalArgumentException ex) {
            error(ex.getMessage());
        }
    }

    private void markSelectedPaid() {
        FeeRecord record = selectedFee();
        if (record == null) {
            error("Select a row in the fee table first");
            return;
        }
        try {
            manager.markPaid(record);
            int row = feeTable.getSelectedRow();
            refreshAll();
            if (row >= 0 && row < feeTable.getRowCount()) {
                feeTable.setRowSelectionInterval(row, row);
            }
            status("Marked paid · " + record.billingLabel() + " · Rs " + money(record.getAmount()));
        } catch (IllegalStateException ex) {
            error(ex.getMessage());
        }
    }

    private void purgePaid() {
        int removed = manager.purgeSettled();
        refreshAll();
        status(removed + " paid record(s) cleared from the ledger");
    }

    private void billSelectedResident() {
        FeeRecord record = selectedFee();
        if (record == null) {
            error("Select a ledger row to pick its resident");
            return;
        }
        try {
            String period = CampusManager.normalisePeriod(periodField.getText());
            FeeRecord created = manager.billRent(record.getResidentId(), period);
            refreshAll();
            status("Billed " + created.billingLabel() + " · Rs " + money(created.getAmount()));
        } catch (RuntimeException ex) {
            error(ex.getMessage());
        }
    }

    private void addCharge() {
        if (manager.getResidents().isEmpty()) {
            error("Register a resident first");
            return;
        }
        JComboBox<Resident> who = new JComboBox<>();
        for (Resident resident : manager.getResidents()) {
            who.addItem(resident);
        }
        JComboBox<String> kind = new JComboBox<>(new String[] {"MESS", "FINE", "OTHER"});
        JTextField amount = new JTextField(8);
        JTextField note = new JTextField(16);
        JTextField period = new JTextField(periodField.getText(), 8);

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 4));
        form.add(new JLabel("Resident:"));
        form.add(who);
        form.add(new JLabel("Kind:"));
        form.add(kind);
        form.add(new JLabel("Amount (Rs):"));
        form.add(amount);
        form.add(new JLabel("Detail:"));
        form.add(note);
        form.add(new JLabel("Month (optional YYYY-MM):"));
        form.add(period);

        int choice = JOptionPane.showConfirmDialog(this, form, "Add charge",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            double value = CampusManager.parseAmount(amount.getText());
            String month = period.getText() == null || period.getText().trim().isEmpty()
                    ? "" : CampusManager.normalisePeriod(period.getText());
            Resident resident = (Resident) who.getSelectedItem();
            FeeRecord.Kind feeKind = CampusManager.kindFrom((String) kind.getSelectedItem());
            FeeRecord record = manager.addFee(resident.getId(), feeKind, note.getText(), value, month);
            refreshAll();
            status("Charged " + resident.getName() + " Rs " + money(record.getAmount())
                    + " (" + record.getKind() + ")");
        } catch (InvalidFeeException ex) {
            error("Fee rejected: " + ex.getMessage());
        } catch (IllegalArgumentException ex) {
            error(ex.getMessage());
        }
    }

    private void postLateFine() {
        FeeRecord record = selectedFee();
        if (record == null) {
            error("Select an unpaid charge in the ledger first");
            return;
        }
        String raw = JOptionPane.showInputDialog(this,
                "Days late for \"" + record.billingLabel() + "\"?\n"
                        + "The policy charges 2% of Rs " + money(record.getAmount()) + " per day.",
                "5");
        if (raw == null) {
            return;
        }
        try {
            FeeRecord fine = manager.postLateFine(record, Integer.parseInt(raw.trim()));
            refreshAll();
            status("Posted late fine of Rs " + money(fine.getAmount())
                    + " for " + record.billingLabel());
        } catch (NumberFormatException ex) {
            error("Days late must be a whole number");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            error(ex.getMessage());
        }
    }

    // ---------------------------------------------------------- resident edits

    private void editSelectedResident() {
        Resident resident = selectedResident();
        if (resident == null) {
            error("Select a resident in the table first");
            return;
        }
        JTextField name = new JTextField(resident.getName(), 16);
        JTextField course = new JTextField(resident.getCourse(), 16);
        JTextField phone = new JTextField(resident.getPhone() == null ? "" : resident.getPhone(), 12);
        JCheckBox scholarship = new JCheckBox("Scholarship (fee waiver)", resident.isScholarship());

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 4));
        form.add(new JLabel("Name:"));
        form.add(name);
        form.add(new JLabel("Course:"));
        form.add(course);
        form.add(new JLabel("Phone:"));
        form.add(phone);
        form.add(new JLabel(""));
        form.add(scholarship);

        int choice = JOptionPane.showConfirmDialog(this, form, "Edit resident #" + resident.getId(),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            manager.updateResident(resident.getId(), name.getText(), course.getText(), phone.getText());
            manager.setScholarship(resident.getId(), scholarship.isSelected());
            refreshAll();
            status("Updated #" + resident.getId() + " " + resident.getName()
                    + " · " + resident.getCourse()
                    + (resident.isScholarship() ? " · scholarship" : ""));
        } catch (RuntimeException ex) {
            error(ex.getMessage());
        }
    }

    private void removeSelectedResident() {
        Resident resident = selectedResident();
        if (resident == null) {
            error("Select a resident in the table first");
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this,
                "Remove #" + resident.getId() + " " + resident.getName() + "?\n"
                        + "The bed is freed and their fee rows leave the ledger.",
                "Remove resident", JOptionPane.OK_CANCEL_OPTION);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        String name = resident.getName();
        try {
            manager.removeResident(resident.getId());
            searchField.setText("");
            residentFilter = null;
            refreshAll();
            status("Removed " + name + " · room and fee rows cleared");
        } catch (RuntimeException ex) {
            error(ex.getMessage());
        }
    }

    // -------------------------------------------------------------- room edits

    private void addRoom() {
        JTextField code = new JTextField("C-301", 8);
        JTextField beds = new JTextField("2", 4);
        JTextField rent = new JTextField("6500", 8);
        JTextField block = new JTextField("C", 4);

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 4));
        form.add(new JLabel("Room code:"));
        form.add(code);
        form.add(new JLabel("Beds (max " + CampusManager.MAX_ROOM_CAPACITY + "):"));
        form.add(beds);
        form.add(new JLabel("Rent / month (Rs):"));
        form.add(rent);
        form.add(new JLabel("Block:"));
        form.add(block);

        int choice = JOptionPane.showConfirmDialog(this, form, "Add room",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        int capacity;
        double monthlyRent;
        try {
            capacity = Integer.parseInt(beds.getText().trim());
            monthlyRent = CampusManager.parseAmount(rent.getText());
        } catch (NumberFormatException ex) {
            error("Beds must be a whole number and rent a valid amount");
            return;
        }
        try {
            HostelRoom room = manager.addRoom(code.getText(), capacity, monthlyRent, block.getText());
            refreshAll();
            roomChooser.setSelectedItem(room.getCode());
            status("Added room " + room.getCode() + " · " + room.getCapacity()
                    + " bed(s) @ Rs " + money(room.getMonthlyRent()) + "/month");
        } catch (IllegalArgumentException ex) {
            error(ex.getMessage());
        }
    }

    private void removeRoom() {
        String code = (String) roomChooser.getSelectedItem();
        if (code == null) {
            error("Select a room first");
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this, "Remove room " + code + "?",
                "Remove room", JOptionPane.OK_CANCEL_OPTION);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            manager.removeRoom(code);
            refreshAll();
            status("Removed room " + code);
        } catch (RuntimeException ex) {
            error(ex.getMessage());
        }
    }

    private void changeRoomRent() {
        String code = (String) roomChooser.getSelectedItem();
        HostelRoom room = manager.getRoom(code);
        if (room == null) {
            error("Select a room first");
            return;
        }
        String raw = JOptionPane.showInputDialog(this,
                "New monthly rent for " + room.getCode() + " (current Rs "
                        + money(room.getMonthlyRent()) + "):",
                String.valueOf((long) room.getMonthlyRent()));
        if (raw == null) {
            return;
        }
        try {
            double value = CampusManager.parseAmount(raw);
            manager.updateRoomRent(room.getCode(), value);
            refreshAll();
            status(room.getCode() + " rent is now Rs " + money(room.getMonthlyRent()) + "/month");
        } catch (IllegalArgumentException ex) {
            error(ex.getMessage());
        }
    }

    // ------------------------------------------------------------ file actions

    private void saveData() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save campus data");
        chooser.setSelectedFile(new File("campus-data.txt"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path file = chooser.getSelectedFile().toPath();
        try {
            manager.saveTo(file);
            status("Saved " + manager.residentCount() + " resident(s), "
                    + manager.getRooms().size() + " room(s), " + manager.getLedger().size()
                    + " ledger row(s) to " + file.getFileName());
        } catch (IOException | RuntimeException ex) {
            error("Save failed: " + ex.getMessage());
        }
    }

    private void loadData() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Load campus data");
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path file = chooser.getSelectedFile().toPath();
        try {
            manager.loadFrom(file);
            searchField.setText("");
            residentFilter = null;
            refreshAll();
            status("Loaded " + manager.residentCount() + " resident(s), "
                    + manager.getRooms().size() + " room(s) from " + file.getFileName());
        } catch (IOException | RuntimeException ex) {
            error("Load failed: " + ex.getMessage());
        }
    }

    private void exportReport() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export report");
        chooser.setSelectedFile(new File("campus-report.txt"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path file = chooser.getSelectedFile().toPath();
        String body = new ReportWorker(manager, reportBuffer).buildReport();
        try {
            Files.writeString(file, body, StandardCharsets.UTF_8);
            reportArea.setText(body);
            reportArea.setCaretPosition(0);
            status("Report exported to " + file.getFileName());
        } catch (IOException ex) {
            error("Export failed: " + ex.getMessage());
        }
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
                status("Report ready from " + reporter.getName());
            });
        }, "report-waiter");
        waiter.setDaemon(true);
        waiter.start();
    }

    // -------------------------------------------------------------- refreshing

    private void refreshAll() {
        refreshResidentsTable();
        refreshRoomsTable();
        refreshFeeTable();
        refreshCombos();
        autosave();
    }

    /** Persists the current data; called after every change so nothing is lost. */
    private void autosave() {
        try {
            manager.saveTo(storeFile());
        } catch (IOException | RuntimeException ex) {
            status("Autosave failed: " + ex.getMessage()
                    + " (use File > Save data… to keep a copy)");
        }
    }

    /** Default store where changes are written automatically. */
    private static Path storeFile() {
        return CampusManager.defaultDataFile();
    }

    private void refreshResidentsTable() {
        DefaultTableModel model = (DefaultTableModel) residentTable.getModel();
        model.setRowCount(0);
        visibleResidents.clear();
        List<Resident> source = residentFilter == null ? manager.getResidents() : residentFilter;
        for (Resident resident : source) {
            visibleResidents.add(resident);
            model.addRow(new Object[] {
                    resident.getId(),
                    resident.getName(),
                    resident.getCourse(),
                    resident.getPhone() == null || resident.getPhone().isEmpty()
                            ? "-" : resident.getPhone(),
                    resident.getRoomCode() == null ? "-" : resident.getRoomCode(),
                    money(resident.outstanding())
            });
        }
    }

    private void refreshRoomsTable() {
        DefaultTableModel model = (DefaultTableModel) roomTable.getModel();
        model.setRowCount(0);
        for (HostelRoom room : manager.getRooms()) {
            StringBuilder people = new StringBuilder();
            for (Resident occupant : room.getOccupants()) {
                if (people.length() > 0) {
                    people.append(", ");
                }
                people.append(occupant.getName());
            }
            model.addRow(new Object[] {
                    room.getCode(),
                    room.getBlock(),
                    room.getCapacity(),
                    room.getOccupied(),
                    room.getFreeBeds(),
                    money(room.getMonthlyRent()),
                    people.length() == 0 ? "(empty)" : people.toString()
            });
        }
    }

    private void refreshFeeTable() {
        DefaultTableModel model = (DefaultTableModel) feeTable.getModel();
        model.setRowCount(0);
        visibleFees.clear();
        for (FeeRecord record : manager.getLedger()) {
            Resident owner = manager.searchResident(record.getResidentId());
            visibleFees.add(record);
            model.addRow(new Object[] {
                    record.getResidentId(),
                    owner == null ? "?" : owner.getName(),
                    record.getKind(),
                    record.getPeriod().isEmpty() ? "-" : record.getPeriod(),
                    record.getNote(),
                    money(record.getAmount()),
                    record.isPaid() ? "PAID" : "UNPAID"
            });
        }
        totalsLabel.setText("Collected Rs " + money(manager.totalCollected())
                + "     Outstanding Rs " + money(manager.totalOutstanding())
                + "     Beds " + manager.occupiedBeds() + " / " + manager.totalBeds());
    }

    private void refreshCombos() {
        Resident keep = (Resident) residentChooser.getSelectedItem();
        residentChooser.removeAllItems();
        for (Resident resident : manager.getResidents()) {
            residentChooser.addItem(resident);
        }
        if (keep != null) {
            residentChooser.setSelectedItem(keep);
        }

        String keepRoom = (String) roomChooser.getSelectedItem();
        roomChooser.removeAllItems();
        for (HostelRoom room : manager.getRooms()) {
            roomChooser.addItem(room.getCode());
        }
        if (keepRoom != null) {
            roomChooser.setSelectedItem(keepRoom);
        }
    }

    // ----------------------------------------------------------------- helpers

    private Resident selectedResident() {
        int row = residentTable.getSelectedRow();
        if (row < 0) {
            return null;
        }
        int modelRow = residentTable.convertRowIndexToModel(row);
        return modelRow < visibleResidents.size() ? visibleResidents.get(modelRow) : null;
    }

    private FeeRecord selectedFee() {
        int row = feeTable.getSelectedRow();
        if (row < 0) {
            return null;
        }
        int modelRow = feeTable.convertRowIndexToModel(row);
        return modelRow < visibleFees.size() ? visibleFees.get(modelRow) : null;
    }

    private static JTable makeTable(String... columns) {
        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        table.setRowHeight(24);
        table.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        table.setAutoCreateRowSorter(true);
        table.getTableHeader().setReorderingAllowed(false);
        table.setFillsViewportHeight(true);
        return table;
    }

    private static String money(double value) {
        return String.format("%,.2f", value);
    }

    private void status(String message) {
        statusLabel.setText(message);
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(this, message, "Smart Campus", JOptionPane.WARNING_MESSAGE);
        status("Error: " + message);
    }

    private void clearForm() {
        nameField.setText("");
        courseField.setText("");
        phoneField.setText("");
        status("Form cleared");
    }
}
