package campus.ui;

import campus.model.FeeRecord;
import campus.model.HostelRoom;
import campus.model.InvalidFeeException;
import campus.model.Resident;
import campus.model.RoomFullException;
import campus.service.CampusManager;
import campus.service.ReportWorker;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Swing front end (Unit V). MVC split: this frame only calls CampusManager and
 * renders the collections it gets back.
 */
public class CampusFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private static final String TITLE = CampusManager.HOSTEL_CODE + " — Smart Campus & Hostel Management";

    private static final Color ACCENT = new Color(37, 99, 235);
    private static final Color MUTED = new Color(100, 110, 128);
    private static final Color INK = new Color(15, 23, 42);
    private static final Color BORDER_SOFT = new Color(224, 229, 236);
    private static final Color OK_GREEN = new Color(22, 101, 52);
    private static final Color BAD_RED = new Color(185, 28, 28);

    private final CampusManager manager;
    private final JLabel statusLabel = label("Ready");
    private final JLabel storePathLabel = label("");

    private final ResidentsPanel residentsPanel;
    private final RoomsPanel roomsPanel;
    private final RentPanel rentPanel;
    private final SummaryPanel summaryPanel;
    private final JTabbedPane tabs;

    public CampusFrame(CampusManager manager) {
        super(TITLE);
        installTheme();
        this.manager = manager;

        setSize(1010, 720);
        setMinimumSize(new Dimension(900, 620));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);

        setJMenuBar(buildMenuBar());
        setLayout(new BorderLayout());

        add(buildTopHeader(), BorderLayout.NORTH);

        tabs = new JTabbedPane();
        tabs.setBorder(new EmptyBorder(6, 10, 4, 10));

        residentsPanel = new ResidentsPanel(this);
        roomsPanel = new RoomsPanel(this);
        rentPanel = new RentPanel(this);
        summaryPanel = new SummaryPanel(this);

        tabs.addTab("Residents", residentsPanel);
        tabs.addTab("Rooms & Allotment", roomsPanel);
        tabs.addTab("Rent", rentPanel);
        tabs.addTab("Summary Report", summaryPanel);

        tabs.addChangeListener(e -> refreshAllViews(false));

        add(tabs, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (!autosave()) {
                    JOptionPane.showMessageDialog(CampusFrame.this,
                            "The data could not be written to " + storeFile()
                                    + ".\nUse File > Save data… to keep a copy before closing.",
                            "Autosave Warning", JOptionPane.WARNING_MESSAGE);
                }
                dispose();
                System.exit(0);
            }
        });

        refreshAllViews(false);
        storePathLabel.setText(storeLabel());
        setStatus("Saved data loaded.", true);
    }

    // ------------------------------------------------------------------ chrome

    private JPanel buildTopHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Color.WHITE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER_SOFT),
                new EmptyBorder(10, 16, 10, 16)));

        JLabel title = label("Hostel " + CampusManager.HOSTEL_CODE + "  ·  Smart Campus Management");
        title.setFont(new Font("SansSerif", Font.BOLD, 16));
        title.setForeground(INK);

        JLabel sub = label("Auto-saved  ·  Max "
                + CampusManager.MAX_ROOM_CAPACITY + " beds/room");
        sub.setFont(new Font("SansSerif", Font.PLAIN, 12));
        sub.setForeground(MUTED);

        header.add(title, BorderLayout.WEST);
        header.add(sub, BorderLayout.EAST);
        return header;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setBackground(new Color(248, 250, 252));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER_SOFT),
                new EmptyBorder(6, 14, 6, 14)));

        statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        storePathLabel.setFont(new Font("SansSerif", Font.PLAIN, 11));
        storePathLabel.setForeground(MUTED);

        bar.add(statusLabel, BorderLayout.WEST);
        bar.add(storePathLabel, BorderLayout.EAST);
        return bar;
    }

    private JMenuBar buildMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        JMenu fileMenu = new JMenu("File");
        JMenuItem genReportItem = new JMenuItem("Generate Report");
        JMenuItem exportReportItem = new JMenuItem("Export report...");
        JMenuItem saveDataItem = new JMenuItem("Save data...");
        JMenuItem loadDataItem = new JMenuItem("Load data...");
        JMenuItem clearFormItem = new JMenuItem("Clear Form");
        JMenuItem exitItem = new JMenuItem("Exit");

        genReportItem.addActionListener(e -> {
            tabs.setSelectedComponent(summaryPanel);
            summaryPanel.generateReportAsync();
        });
        exportReportItem.addActionListener(e -> {
            tabs.setSelectedComponent(summaryPanel);
            summaryPanel.exportReport();
        });
        saveDataItem.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Save campus data");
            chooser.setSelectedFile(new File("campus-data-backup.txt"));
            if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                Path target = chooser.getSelectedFile().toPath();
                try {
                    manager.saveTo(target);
                    setStatus("Saved " + manager.residentCount() + " resident(s), "
                            + manager.getRooms().size() + " room(s), "
                            + manager.getLedger().size() + " ledger row(s) to "
                            + target.getFileName(), true);
                } catch (IOException | RuntimeException ex) {
                    reportResult(Result.fail("Save failed: " + ex.getMessage()), true);
                }
            }
        });
        loadDataItem.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Load campus data");
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                Path source = chooser.getSelectedFile().toPath();
                try {
                    manager.loadFrom(source);
                    refreshAllViews(false);
                    setStatus("Loaded " + manager.residentCount() + " resident(s), "
                            + manager.getRooms().size() + " room(s) from "
                            + source.getFileName(), true);
                } catch (IOException | RuntimeException ex) {
                    reportResult(Result.fail("Load failed: " + ex.getMessage()), true);
                }
            }
        });
        clearFormItem.addActionListener(e -> {
            residentsPanel.clearForm();
            setStatus("Form cleared.", true);
        });
        exitItem.addActionListener(e -> dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING)));

        fileMenu.add(genReportItem);
        fileMenu.add(exportReportItem);
        fileMenu.addSeparator();
        fileMenu.add(saveDataItem);
        fileMenu.add(loadDataItem);
        fileMenu.addSeparator();
        fileMenu.add(clearFormItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        JMenu helpMenu = new JMenu("Help");
        JMenuItem aboutItem = new JMenuItem("About");
        aboutItem.addActionListener(e -> JOptionPane.showMessageDialog(
                this,
                "Hostel Code: " + CampusManager.HOSTEL_CODE + "\n"
                        + "Room Capacity Limit: Maximum " + CampusManager.MAX_ROOM_CAPACITY
                        + " beds per room.\n"
                        + "Resident IDs are assigned automatically and are never reused.\n"
                        + "Fee policy: " + manager.getPolicy().getPolicyName() + "\n"
                        + "Late fine: 2% of the unpaid amount per day.",
                "About " + CampusManager.HOSTEL_CODE,
                JOptionPane.INFORMATION_MESSAGE));
        helpMenu.add(aboutItem);

        menuBar.add(fileMenu);
        menuBar.add(helpMenu);
        return menuBar;
    }

    public void setStatus(String text, boolean ok) {
        statusLabel.setText(text);
        statusLabel.setForeground(ok ? OK_GREEN : BAD_RED);
    }

    public void reportResult(Result res, boolean showDialogOnError) {
        setStatus(res.message(), res.ok());
        if (!res.ok() && showDialogOnError) {
            JOptionPane.showMessageDialog(this, res.message(), "Action Not Completed",
                    JOptionPane.WARNING_MESSAGE);
        }
    }

    public void refreshAllViews(boolean preserveResidentSelection) {
        residentsPanel.refreshTable(preserveResidentSelection);
        roomsPanel.refreshTableAndCombos();
        rentPanel.refreshLedgerAndCombos();
        storePathLabel.setText(storeLabel());
        autosave();
    }

    /** Store path with the home folder abbreviated, so the status bar stays readable. */
    private static String storeLabel() {
        String path = storeFile().toString();
        String home = System.getProperty("user.home");
        if (home != null && !home.isEmpty() && path.startsWith(home)) {
            path = "~" + path.substring(home.length());
        }
        return "Store: " + path;
    }

    /** Persists the current data; called after every change so nothing is lost. */
    private boolean autosave() {
        try {
            manager.saveTo(storeFile());
            return true;
        } catch (IOException | RuntimeException ex) {
            setStatus("Autosave failed: " + ex.getMessage()
                    + " (use File > Save data… to keep a copy)", false);
            return false;
        }
    }

    /** Default store where changes are written automatically. */
    private static Path storeFile() {
        return CampusManager.defaultDataFile();
    }

    // ==================== RESIDENTS TAB ====================

    private static class ResidentsPanel extends JPanel {
        private final CampusFrame frame;
        private final CampusManager manager;

        private final JTextField nameField = new JTextField(16);
        private final JTextField courseField = new JTextField(12);
        private final JTextField phoneField = new JTextField(12);
        private final JButton registerBtn = primaryButton("Register resident");

        private final JTextField searchField = new JTextField(18);
        private final JButton findBtn = secondaryButton("Find");
        private final JButton showAllBtn = secondaryButton("Show all");

        private final DefaultTableModel model;
        private final JTable table;

        private final JButton editBtn = secondaryButton("Edit selected");
        private final JButton removeBtn = dangerButton("Remove");

        private final List<Resident> shown = new ArrayList<>();
        private String activeFilter = "";

        ResidentsPanel(CampusFrame frame) {
            this.frame = frame;
            this.manager = frame.manager;
            setLayout(new BorderLayout(0, 10));
            setBorder(new EmptyBorder(10, 6, 6, 6));

            JPanel topContainer = new JPanel();
            topContainer.setLayout(new javax.swing.BoxLayout(topContainer,
                    javax.swing.BoxLayout.Y_AXIS));

            JPanel regCard = createCardPanel();
            regCard.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));
            regCard.add(label("Name*"));
            regCard.add(nameField);
            regCard.add(label("Course"));
            regCard.add(courseField);
            regCard.add(label("Phone"));
            regCard.add(phoneField);
            regCard.add(registerBtn);

            JPanel searchCard = createCardPanel();
            searchCard.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));
            searchCard.add(label("Search"));
            searchCard.add(searchField);
            searchCard.add(findBtn);
            searchCard.add(showAllBtn);

            topContainer.add(regCard);
            topContainer.add(javax.swing.Box.createVerticalStrut(8));
            topContainer.add(searchCard);
            add(topContainer, BorderLayout.NORTH);

            String[] cols = {"ID", "Name", "Course", "Phone", "Room", "Due (Rs)"};
            model = new DefaultTableModel(cols, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }

                @Override
                public Class<?> getColumnClass(int columnIndex) {
                    if (columnIndex == 0) {
                        return Integer.class;
                    }
                    if (columnIndex == 5) {
                        return Double.class;
                    }
                    return String.class;
                }
            };
            table = new JTable(model);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.setRowSorter(new TableRowSorter<>(model));
            table.getColumnModel().getColumn(5).setCellRenderer(rightAlignedRupeesRenderer());

            JScrollPane scroll = new JScrollPane(table);
            scroll.setBorder(BorderFactory.createLineBorder(BORDER_SOFT));
            add(scroll, BorderLayout.CENTER);

            JPanel bottomBar = createCardPanel();
            bottomBar.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));
            bottomBar.add(editBtn);
            bottomBar.add(removeBtn);
            add(bottomBar, BorderLayout.SOUTH);

            wireEvents();
        }

        private void wireEvents() {
            // Enter three times moves focus Name -> Course -> Phone -> Register
            nameField.addActionListener(e -> courseField.requestFocusInWindow());
            courseField.addActionListener(e -> phoneField.requestFocusInWindow());
            phoneField.addActionListener(e -> doRegister());
            registerBtn.addActionListener(e -> doRegister());

            searchField.addActionListener(e -> applySearch());
            findBtn.addActionListener(e -> applySearch());
            showAllBtn.addActionListener(e -> {
                activeFilter = "";
                searchField.setText("");
                refreshTable(true);
                frame.setStatus("Showing all residents.", true);
            });

            table.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) {
                    getSelectedResident().ifPresent(r -> frame.setStatus(String.format(Locale.ROOT,
                            "Selected #%d %s | Course: %s | Room: %s | Due: Rs %s%s",
                            r.getId(), r.getName(),
                            r.getCourse() == null || r.getCourse().isBlank() ? "-" : r.getCourse(),
                            r.getRoomCode() == null ? "-" : r.getRoomCode(),
                            money(manager.outstandingFor(r.getId())),
                            r.isScholarship() ? " | Scholarship (25%)" : ""), true));
                }
            });

            editBtn.addActionListener(e -> doEditSelected());
            removeBtn.addActionListener(e -> doRemoveSelected());
        }

        private void doRegister() {
            try {
                Resident created = manager.registerResident(nameField.getText(),
                        courseField.getText(), phoneField.getText());
                clearForm();
                refreshTable(false);
                selectResidentById(created.getId());
                frame.roomsPanel.refreshTableAndCombos();
                frame.rentPanel.refreshLedgerAndCombos();
                frame.setStatus("Registered resident #" + created.getId()
                        + " (" + created.getName() + ").", true);
                nameField.requestFocusInWindow();
            } catch (RuntimeException ex) {
                frame.reportResult(Result.fail(ex.getMessage()), true);
            }
        }

        private void applySearch() {
            activeFilter = searchField.getText().trim().toLowerCase(Locale.ROOT);
            refreshTable(false);
            frame.setStatus(activeFilter.isEmpty()
                    ? "Showing all residents."
                    : "Filtered by \"" + searchField.getText().trim() + "\".", true);
        }

        private void doEditSelected() {
            Optional<Resident> opt = getSelectedResident();
            if (opt.isEmpty()) {
                frame.reportResult(Result.fail("Select a resident to edit."), true);
                return;
            }
            Resident r = opt.get();
            JTextField editName = new JTextField(r.getName(), 20);
            JTextField editCourse = new JTextField(r.getCourse() == null ? "" : r.getCourse(), 20);
            JTextField editPhone = new JTextField(r.getPhone() == null ? "" : r.getPhone(), 20);
            JCheckBox editSchol = new JCheckBox("Scholarship flag (25% waiver on rent)",
                    r.isScholarship());

            JPanel p = new JPanel(new GridLayout(0, 2, 8, 8));
            p.add(label("ID (fixed):"));
            p.add(label(String.valueOf(r.getId())));
            p.add(label("Name:"));
            p.add(editName);
            p.add(label("Course:"));
            p.add(editCourse);
            p.add(label("Phone:"));
            p.add(editPhone);
            p.add(label("Scholarship:"));
            p.add(editSchol);

            int choice = JOptionPane.showConfirmDialog(frame, p, "Edit Resident #" + r.getId(),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (choice == JOptionPane.OK_OPTION) {
                try {
                    manager.updateResident(r.getId(), editName.getText(),
                            editCourse.getText(), editPhone.getText());
                    manager.setScholarship(r.getId(), editSchol.isSelected());
                    frame.refreshAllViews(false);
                    selectResidentById(r.getId());
                    frame.setStatus("Updated resident #" + r.getId() + ".", true);
                } catch (RuntimeException ex) {
                    frame.reportResult(Result.fail(ex.getMessage()), true);
                }
            }
        }

        private void doRemoveSelected() {
            Optional<Resident> opt = getSelectedResident();
            if (opt.isEmpty()) {
                frame.reportResult(Result.fail("Select a resident to remove."), true);
                return;
            }
            Resident r = opt.get();
            int confirm = JOptionPane.showConfirmDialog(
                    frame,
                    "Remove resident #" + r.getId() + " (" + r.getName() + ")?\n"
                            + "Their bed will be freed and their fee rows will leave the ledger.",
                    "Confirm Remove Resident",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (confirm == JOptionPane.YES_OPTION) {
                try {
                    manager.removeResident(r.getId());
                    frame.refreshAllViews(false);
                    frame.setStatus("Removed resident #" + r.getId() + ".", true);
                } catch (RuntimeException ex) {
                    frame.reportResult(Result.fail(ex.getMessage()), true);
                }
            }
        }

        public Optional<Resident> getSelectedResident() {
            int viewRow = table.getSelectedRow();
            if (viewRow < 0) {
                return Optional.empty();
            }
            int modelRow = table.convertRowIndexToModel(viewRow);
            return modelRow < shown.size() ? Optional.of(shown.get(modelRow)) : Optional.empty();
        }

        public void selectResidentById(int id) {
            for (int mRow = 0; mRow < shown.size(); mRow++) {
                if (shown.get(mRow).getId() == id) {
                    int vRow = table.convertRowIndexToView(mRow);
                    if (vRow >= 0) {
                        table.setRowSelectionInterval(vRow, vRow);
                        table.scrollRectToVisible(table.getCellRect(vRow, 0, true));
                    }
                    return;
                }
            }
        }

        public void clearForm() {
            nameField.setText("");
            courseField.setText("");
            phoneField.setText("");
        }

        public void refreshTable(boolean preserveSelection) {
            Integer selectedId = preserveSelection
                    ? getSelectedResident().map(Resident::getId).orElse(null)
                    : null;
            model.setRowCount(0);
            shown.clear();
            for (Resident r : manager.getResidents()) {
                String roomStr = r.getRoomCode() == null ? "-" : r.getRoomCode();
                if (!activeFilter.isEmpty()) {
                    String hay = (r.getId() + " " + r.getName() + " " + (r.getCourse() == null ? "" : r.getCourse())
                            + " " + roomStr).toLowerCase(Locale.ROOT);
                    if (!hay.contains(activeFilter)) {
                        continue;
                    }
                }
                shown.add(r);
                model.addRow(new Object[]{
                        r.getId(),
                        r.getName(),
                        r.getCourse() == null || r.getCourse().isBlank() ? "-" : r.getCourse(),
                        r.getPhone() == null || r.getPhone().isBlank() ? "-" : r.getPhone(),
                        roomStr,
                        manager.outstandingFor(r.getId())
                });
            }
            if (selectedId != null) {
                selectResidentById(selectedId);
            }
        }
    }

    // ==================== ROOMS & ALLOTMENT TAB ====================

    private static class RoomsPanel extends JPanel {
        private final CampusFrame frame;
        private final CampusManager manager;

        private final DefaultTableModel model;
        private final JTable table;

        private final JComboBox<ResidentChoice> allotResidentCombo = new JComboBox<>();
        private final JComboBox<String> allotRoomCombo = new JComboBox<>();
        private final JButton allotBtn = primaryButton("Allot bed");

        private final JComboBox<ResidentChoice> checkoutResidentCombo = new JComboBox<>();
        private final JButton checkoutBtn = secondaryButton("Check out");

        private final JButton addRoomBtn = primaryButton("Add room...");
        private final JButton removeRoomBtn = dangerButton("Remove room");
        private final JButton changeRentBtn = secondaryButton("Change rent...");

        RoomsPanel(CampusFrame frame) {
            this.frame = frame;
            this.manager = frame.manager;
            setLayout(new BorderLayout(0, 10));
            setBorder(new EmptyBorder(10, 6, 6, 6));

            String[] cols = {"Room", "Block", "Beds", "Occupied", "Free", "Rent / month", "Occupants"};
            model = new DefaultTableModel(cols, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            table = new JTable(model);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
            int[] widths = {70, 60, 55, 80, 55, 120, 480};
            for (int i = 0; i < widths.length; i++) {
                table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            }
            JScrollPane scroll = new JScrollPane(table);
            scroll.setBorder(BorderFactory.createLineBorder(BORDER_SOFT));
            add(scroll, BorderLayout.CENTER);

            JPanel controls = new JPanel();
            controls.setLayout(new javax.swing.BoxLayout(controls,
                    javax.swing.BoxLayout.Y_AXIS));

            JPanel allotRow = createCardPanel();
            allotRow.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));
            allotRow.add(label("Resident:"));
            allotRow.add(allotResidentCombo);
            allotRow.add(label("Room:"));
            allotRow.add(allotRoomCombo);
            allotRow.add(allotBtn);
            allotRow.add(javax.swing.Box.createHorizontalStrut(12));
            allotRow.add(label("Check out:"));
            allotRow.add(checkoutResidentCombo);
            allotRow.add(checkoutBtn);

            JPanel roomMgmtRow = createCardPanel();
            roomMgmtRow.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));
            roomMgmtRow.add(addRoomBtn);
            roomMgmtRow.add(removeRoomBtn);
            roomMgmtRow.add(changeRentBtn);

            controls.add(allotRow);
            controls.add(javax.swing.Box.createVerticalStrut(8));
            controls.add(roomMgmtRow);
            add(controls, BorderLayout.SOUTH);

            wireEvents();
        }

        private void wireEvents() {
            allotBtn.addActionListener(e -> {
                ResidentChoice ri = (ResidentChoice) allotResidentCombo.getSelectedItem();
                String rmCode = (String) allotRoomCombo.getSelectedItem();
                if (ri == null || rmCode == null) {
                    frame.reportResult(Result.fail("Pick both a resident and a room."), true);
                    return;
                }
                try {
                    manager.allocateRoom(ri.id(), rmCode);
                    frame.refreshAllViews(true);
                    frame.setStatus("Allotted room " + rmCode + " to " + ri.name() + ".", true);
                } catch (RoomFullException | RuntimeException ex) {
                    frame.reportResult(Result.fail(ex.getMessage()), true);
                }
            });

            checkoutBtn.addActionListener(e -> {
                ResidentChoice ri = (ResidentChoice) checkoutResidentCombo.getSelectedItem();
                if (ri == null) {
                    frame.reportResult(Result.fail("Pick a resident to check out."), true);
                    return;
                }
                try {
                    boolean freed = manager.vacateRoom(ri.id());
                    frame.refreshAllViews(true);
                    frame.setStatus(freed
                            ? "Checked out " + ri.name() + "."
                            : ri.name() + " had no room to free.", freed);
                } catch (RuntimeException ex) {
                    frame.reportResult(Result.fail(ex.getMessage()), true);
                }
            });

            addRoomBtn.addActionListener(e -> {
                JTextField codeFld = new JTextField(12);
                JSpinner bedsSpin = new JSpinner(new SpinnerNumberModel(2, 1,
                        CampusManager.MAX_ROOM_CAPACITY, 1));
                JTextField rentFld = new JTextField("6500", 12);
                JTextField blockFld = new JTextField(12);

                JPanel p = new JPanel(new GridLayout(0, 2, 8, 8));
                p.add(label("Room code:"));
                p.add(codeFld);
                p.add(label("Beds (max " + CampusManager.MAX_ROOM_CAPACITY + "):"));
                p.add(bedsSpin);
                p.add(label("Rent / month (Rs):"));
                p.add(rentFld);
                p.add(label("Block:"));
                p.add(blockFld);

                int opt = JOptionPane.showConfirmDialog(frame, p, "Add Room",
                        JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                if (opt == JOptionPane.OK_OPTION) {
                    try {
                        double rent = CampusManager.parseAmount(rentFld.getText());
                        HostelRoom room = manager.addRoom(codeFld.getText(),
                                (Integer) bedsSpin.getValue(), rent, blockFld.getText());
                        frame.refreshAllViews(true);
                        frame.setStatus("Added room " + room.getCode() + " ("
                                + room.getCapacity() + " beds).", true);
                    } catch (RuntimeException ex) {
                        frame.reportResult(Result.fail(ex.getMessage()), true);
                    }
                }
            });

            removeRoomBtn.addActionListener(e -> {
                String code = getSelectedRoomCode().orElse((String) allotRoomCombo.getSelectedItem());
                if (code == null) {
                    frame.reportResult(Result.fail("Select a room first."), true);
                    return;
                }
                try {
                    manager.removeRoom(code);
                    frame.refreshAllViews(true);
                    frame.setStatus("Removed room " + code + ".", true);
                } catch (RuntimeException ex) {
                    frame.reportResult(Result.fail(ex.getMessage()), true);
                }
            });

            changeRentBtn.addActionListener(e -> {
                String code = getSelectedRoomCode().orElse((String) allotRoomCombo.getSelectedItem());
                if (code == null) {
                    frame.reportResult(Result.fail("Select a room first."), true);
                    return;
                }
                HostelRoom room = manager.getRoom(code);
                String currentRent = room == null ? "" : money(room.getMonthlyRent());
                String input = JOptionPane.showInputDialog(frame,
                        "New monthly rent (Rs) for room " + code + ":", currentRent);
                if (input != null) {
                    try {
                        double rent = CampusManager.parseAmount(input);
                        manager.updateRoomRent(code, rent);
                        frame.refreshAllViews(true);
                        frame.setStatus("Room " + code + " rent is now Rs " + money(rent) + ".", true);
                    } catch (RuntimeException ex) {
                        frame.reportResult(Result.fail(ex.getMessage()), true);
                    }
                }
            });
        }

        private Optional<String> getSelectedRoomCode() {
            int row = table.getSelectedRow();
            if (row < 0) {
                return Optional.empty();
            }
            return Optional.ofNullable((String) model.getValueAt(row, 0));
        }

        public void refreshTableAndCombos() {
            model.setRowCount(0);
            for (HostelRoom rm : manager.getRooms()) {
                List<Resident> occList = rm.getOccupants();
                int occ = occList.size();
                int free = rm.getFreeBeds();
                String occNames = occList.isEmpty()
                        ? "-"
                        : occList.stream()
                                .map(r -> r.getName() + " (#" + r.getId() + ")")
                                .collect(Collectors.joining(", "));
                model.addRow(new Object[]{
                        rm.getCode(),
                        rm.getBlock() == null || rm.getBlock().isBlank() ? "-" : rm.getBlock(),
                        rm.getCapacity(),
                        occ,
                        free,
                        "Rs " + money(rm.getMonthlyRent()),
                        occNames
                });
            }

            allotResidentCombo.removeAllItems();
            checkoutResidentCombo.removeAllItems();
            for (Resident r : manager.getResidents()) {
                ResidentChoice item = new ResidentChoice(r.getId(), r.getName(), r.getRoomCode());
                allotResidentCombo.addItem(item);
                if (r.getRoomCode() != null) {
                    checkoutResidentCombo.addItem(item);
                }
            }

            allotRoomCombo.removeAllItems();
            for (HostelRoom rm : manager.getRooms()) {
                allotRoomCombo.addItem(rm.getCode());
            }
        }
    }

    // ==================== RENT TAB ====================

    private static class RentPanel extends JPanel {
        private final CampusFrame frame;
        private final CampusManager manager;

        private final JTextField periodField = new JTextField(YearMonth.now().toString(), 8);
        private final JButton billOccupiedBtn = primaryButton("Bill rent for occupied beds");
        private final JComboBox<ResidentChoice> residentCombo = new JComboBox<>();
        private final JButton billSelectedResidentBtn = secondaryButton("Bill selected resident");

        private final DefaultTableModel model;
        private final JTable table;

        private final JButton markPaidBtn = primaryButton("Mark selected paid");
        private final JButton purgePaidBtn = secondaryButton("Purge paid");
        private final JButton addChargeBtn = secondaryButton("Add charge...");
        private final JButton lateFineBtn = secondaryButton("Late fine...");

        private final JLabel totalsLabel = label("");

        private final List<FeeRecord> shownFees = new ArrayList<>();

        RentPanel(CampusFrame frame) {
            this.frame = frame;
            this.manager = frame.manager;
            setLayout(new BorderLayout(0, 10));
            setBorder(new EmptyBorder(10, 6, 6, 6));

            JPanel topContainer = new JPanel();
            topContainer.setLayout(new javax.swing.BoxLayout(topContainer,
                    javax.swing.BoxLayout.Y_AXIS));

            JPanel billRow = createCardPanel();
            billRow.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));
            JLabel monthLabel = label("Month (YYYY-MM):");
            billRow.add(monthLabel);
            billRow.add(periodField);
            billRow.add(billOccupiedBtn);

            JPanel residentRow = createCardPanel();
            residentRow.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));
            residentRow.add(label("Resident:"));
            residentRow.add(residentCombo);
            residentRow.add(billSelectedResidentBtn);

            topContainer.add(billRow);
            topContainer.add(javax.swing.Box.createVerticalStrut(8));
            topContainer.add(residentRow);
            add(topContainer, BorderLayout.NORTH);

            String[] cols = {"#", "Resident", "Kind", "Period", "Detail", "Amount (Rs)", "Status"};
            model = new DefaultTableModel(cols, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            table = new JTable(model);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            JScrollPane scroll = new JScrollPane(table);
            scroll.setBorder(BorderFactory.createLineBorder(BORDER_SOFT));
            add(scroll, BorderLayout.CENTER);

            JPanel bottomPanel = new JPanel();
            bottomPanel.setLayout(new javax.swing.BoxLayout(bottomPanel,
                    javax.swing.BoxLayout.Y_AXIS));

            JPanel actions = createCardPanel();
            actions.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));
            actions.add(markPaidBtn);
            actions.add(purgePaidBtn);
            actions.add(addChargeBtn);
            actions.add(lateFineBtn);

            JPanel totalsCard = createCardPanel();
            totalsCard.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));
            totalsLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
            totalsCard.add(totalsLabel);

            bottomPanel.add(actions);
            bottomPanel.add(javax.swing.Box.createVerticalStrut(6));
            bottomPanel.add(totalsCard);
            add(bottomPanel, BorderLayout.SOUTH);

            wireEvents();
        }

        private void wireEvents() {
            billOccupiedBtn.addActionListener(e -> {
                try {
                    List<FeeRecord> created = manager.billAllRent(periodField.getText());
                    frame.refreshAllViews(true);
                    frame.setStatus(created.isEmpty()
                            ? "No unbilled occupied beds for "
                                    + CampusManager.normalisePeriod(periodField.getText()) + "."
                            : "Billed " + created.size() + " bed(s) for "
                                    + CampusManager.normalisePeriod(periodField.getText()) + ".",
                            true);
                } catch (RuntimeException ex) {
                    frame.reportResult(Result.fail(ex.getMessage()), true);
                }
            });

            billSelectedResidentBtn.addActionListener(e -> {
                ResidentChoice ri = (ResidentChoice) residentCombo.getSelectedItem();
                if (ri == null) {
                    frame.reportResult(Result.fail("Select a resident first."), true);
                    return;
                }
                try {
                    FeeRecord record = manager.billRent(ri.id(), periodField.getText());
                    frame.refreshAllViews(true);
                    frame.setStatus("Billed Rs " + money(record.getAmount()) + " to "
                            + ri.name() + " for " + record.getPeriod() + ".", true);
                } catch (RuntimeException ex) {
                    frame.reportResult(Result.fail(ex.getMessage()), true);
                }
            });

            markPaidBtn.addActionListener(e -> {
                Optional<FeeRecord> fee = getSelectedFee();
                if (fee.isEmpty()) {
                    frame.reportResult(Result.fail("Select a ledger row first."), true);
                    return;
                }
                try {
                    manager.markPaid(fee.get());
                    frame.refreshAllViews(true);
                    frame.setStatus("Marked Rs " + money(fee.get().getAmount())
                            + " paid for " + fee.get().getResidentId() + ".", true);
                } catch (RuntimeException ex) {
                    frame.reportResult(Result.fail(ex.getMessage()), true);
                }
            });

            purgePaidBtn.addActionListener(e -> {
                int removed = manager.purgeSettled();
                frame.refreshAllViews(true);
                frame.setStatus(removed == 0
                        ? "No settled rows to purge."
                        : "Purged " + removed + " settled ledger row(s).", true);
            });

            addChargeBtn.addActionListener(e -> {
                if (manager.getResidents().isEmpty()) {
                    frame.reportResult(Result.fail("Register a resident first."), true);
                    return;
                }
                JComboBox<ResidentChoice> rBox = new JComboBox<>();
                for (Resident r : manager.getResidents()) {
                    rBox.addItem(new ResidentChoice(r.getId(), r.getName(), r.getRoomCode()));
                }
                JComboBox<FeeRecord.Kind> kindBox = new JComboBox<>(
                        new FeeRecord.Kind[]{FeeRecord.Kind.MESS, FeeRecord.Kind.FINE,
                                FeeRecord.Kind.OTHER});
                JTextField amtFld = new JTextField("500", 12);
                JTextField detailFld = new JTextField(16);
                JTextField perFld = new JTextField(periodField.getText().trim(), 10);

                JPanel p = new JPanel(new GridLayout(0, 2, 8, 8));
                p.add(label("Resident:"));
                p.add(rBox);
                p.add(label("Kind:"));
                p.add(kindBox);
                p.add(label("Amount (e.g. Rs 500, 1 500):"));
                p.add(amtFld);
                p.add(label("Detail:"));
                p.add(detailFld);
                p.add(label("Month (optional YYYY-MM):"));
                p.add(perFld);

                int opt = JOptionPane.showConfirmDialog(frame, p, "Add One-Off Charge",
                        JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                if (opt == JOptionPane.OK_OPTION) {
                    ResidentChoice sel = (ResidentChoice) rBox.getSelectedItem();
                    if (sel == null) {
                        frame.reportResult(Result.fail("Pick a resident."), true);
                        return;
                    }
                    try {
                        double amount = CampusManager.parseAmount(amtFld.getText());
                        FeeRecord record = manager.addFee(sel.id(),
                                (FeeRecord.Kind) kindBox.getSelectedItem(),
                                detailFld.getText(), amount, perFld.getText());
                        frame.refreshAllViews(true);
                        frame.setStatus("Posted Rs " + money(record.getAmount()) + " "
                                + record.getKind() + " charge to " + sel.name() + ".", true);
                    } catch (InvalidFeeException | RuntimeException ex) {
                        frame.reportResult(Result.fail(ex.getMessage()), true);
                    }
                }
            });

            lateFineBtn.addActionListener(e -> {
                Optional<FeeRecord> fee = getSelectedFee();
                if (fee.isEmpty()) {
                    frame.reportResult(Result.fail("Highlight an unpaid charge first."), true);
                    return;
                }
                String input = JOptionPane.showInputDialog(frame,
                        "Days late (2% per day on unpaid charge):", "1");
                if (input != null) {
                    try {
                        int days = Integer.parseInt(input.trim());
                        FeeRecord fine = manager.postLateFine(fee.get(), days);
                        frame.refreshAllViews(true);
                        frame.setStatus("Posted late fine of Rs " + money(fine.getAmount())
                                + " (" + days + " day(s)).", true);
                    } catch (NumberFormatException ex) {
                        frame.reportResult(Result.fail("Enter a whole number of days."), true);
                    } catch (RuntimeException ex) {
                        frame.reportResult(Result.fail(ex.getMessage()), true);
                    }
                }
            });
        }

        private Optional<FeeRecord> getSelectedFee() {
            int row = table.getSelectedRow();
            if (row < 0) {
                return Optional.empty();
            }
            int modelRow = table.convertRowIndexToModel(row);
            return modelRow < shownFees.size() ? Optional.of(shownFees.get(modelRow)) : Optional.empty();
        }

        public void refreshLedgerAndCombos() {
            model.setRowCount(0);
            shownFees.clear();
            int index = 1;
            for (FeeRecord f : manager.getLedger()) {
                shownFees.add(f);
                model.addRow(new Object[]{
                        index++,
                        residentLabel(f.getResidentId()),
                        f.getKind().name(),
                        f.getPeriod() == null || f.getPeriod().isBlank() ? "-" : f.getPeriod(),
                        f.getNote() == null || f.getNote().isBlank() ? "-" : f.getNote(),
                        money(f.getAmount()),
                        f.isPaid() ? "PAID" : "UNPAID"
                });
            }

            residentCombo.removeAllItems();
            for (Resident r : manager.getResidents()) {
                residentCombo.addItem(new ResidentChoice(r.getId(), r.getName(), r.getRoomCode()));
            }

            totalsLabel.setText(String.format(Locale.ROOT,
                    "Collected Rs %s   ·   Outstanding Rs %s   ·   Beds %d/%d",
                    money(manager.totalCollected()),
                    money(manager.totalOutstanding()),
                    manager.occupiedBeds(),
                    manager.totalBeds()));
            totalsLabel.revalidate();
        }

        private String residentLabel(int residentId) {
            Resident r = manager.searchResident(residentId);
            return r == null ? "#" + residentId : r.getName() + " (#" + residentId + ")";
        }
    }

    // ==================== SUMMARY REPORT TAB ====================

    private static class SummaryPanel extends JPanel {
        private final CampusFrame frame;
        private final CampusManager manager;

        private final JButton generateBtn = primaryButton("Generate report");
        private final JButton exportBtn = secondaryButton("Export report...");
        private final JTextArea reportArea = new JTextArea();

        SummaryPanel(CampusFrame frame) {
            this.frame = frame;
            this.manager = frame.manager;
            setLayout(new BorderLayout(0, 10));
            setBorder(new EmptyBorder(10, 6, 6, 6));

            JPanel topBar = createCardPanel();
            topBar.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));
            topBar.add(generateBtn);
            topBar.add(exportBtn);
            add(topBar, BorderLayout.NORTH);

            reportArea.setEditable(false);
            reportArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            reportArea.setMargin(new Insets(12, 12, 12, 12));
            JScrollPane scroll = new JScrollPane(reportArea);
            scroll.setBorder(BorderFactory.createLineBorder(BORDER_SOFT));
            add(scroll, BorderLayout.CENTER);

            generateBtn.addActionListener(e -> generateReportAsync());
            exportBtn.addActionListener(e -> exportReport());
        }

        /** Builds the report on a worker thread, joins it, then updates the UI. */
        public void generateReportAsync() {
            generateBtn.setEnabled(false);
            reportArea.setText("Generating report on a background thread…");
            frame.setStatus("Generating campus summary report...", true);

            StringBuffer buffer = new StringBuffer();
            ReportWorker worker = new ReportWorker(manager, buffer);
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
                    generateBtn.setEnabled(true);
                    reportArea.setText(buffer.toString());
                    reportArea.setCaretPosition(0);
                    frame.setStatus("Report ready from " + reporter.getName(), true);
                });
            }, "report-waiter");
            waiter.setDaemon(true);
            waiter.start();
        }

        public void exportReport() {
            String text = reportArea.getText();
            if (text == null || text.isBlank()) {
                text = new ReportWorker(manager, new StringBuffer()).buildReport();
                reportArea.setText(text);
                reportArea.setCaretPosition(0);
            }
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle("Export report");
            chooser.setSelectedFile(new File(CampusManager.HOSTEL_CODE.toLowerCase(Locale.ROOT)
                    + "-summary-" + LocalDate.now() + ".txt"));
            if (chooser.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION) {
                File target = chooser.getSelectedFile();
                if (!target.getName().toLowerCase(Locale.ROOT).endsWith(".txt")) {
                    target = new File(target.getParentFile(), target.getName() + ".txt");
                }
                try {
                    Files.writeString(target.toPath(), text, StandardCharsets.UTF_8);
                    frame.setStatus("Exported report to " + target.getAbsolutePath(), true);
                } catch (IOException ex) {
                    frame.reportResult(Result.fail("Export failed: " + ex.getMessage()), true);
                }
            }
        }
    }

    // ==================== UI HELPERS ====================

    /** Outcome of an action, so panels can share one status/dialog path. */
    private record Result(boolean ok, String message) {
        static Result ok(String msg) {
            return new Result(true, msg);
        }

        static Result fail(String msg) {
            return new Result(false, msg);
        }
    }

    private record ResidentChoice(int id, String name, String roomCode) {
        @Override
        public String toString() {
            return "#" + id + " · " + name + (roomCode != null ? " [" + roomCode + "]" : " [No bed]");
        }
    }

    private static JPanel createCardPanel() {
        JPanel p = new JPanel();
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SOFT),
                new EmptyBorder(6, 10, 6, 10)));
        return p;
    }

    private static JButton primaryButton(String text) {
        JButton b = new JButton(text);
        // The Windows/system look and feel ignores Button.background, which would
        // leave white text on a light button; BasicButtonUI keeps the accent fill.
        b.setUI(new BasicButtonUI());
        b.setBackground(ACCENT);
        b.setForeground(Color.WHITE);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setBorder(new EmptyBorder(5, 12, 5, 12));
        return b;
    }

    private static JButton secondaryButton(String text) {
        JButton b = new JButton(text);
        b.setBackground(new Color(241, 245, 249));
        b.setForeground(new Color(30, 41, 59));
        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setFocusPainted(false);
        return b;
    }

    private static JButton dangerButton(String text) {
        JButton b = new JButton(text);
        b.setBackground(new Color(254, 242, 242));
        b.setForeground(BAD_RED);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
        b.setFocusPainted(false);
        return b;
    }

    private static TableCellRenderer rightAlignedRupeesRenderer() {
        DefaultTableCellRenderer r = new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            protected void setValue(Object value) {
                if (value instanceof Number) {
                    setText("Rs " + money(((Number) value).doubleValue()));
                } else {
                    super.setValue(value);
                }
            }
        };
        r.setHorizontalAlignment(SwingConstants.RIGHT);
        return r;
    }

    /**
     * Label with a little horizontal slack: Swing sizes a label to the exact
     * text width, while fractional glyph advances at paint time are slightly
     * wider, which otherwise clips the final character of longer labels.
     */
    private static JLabel label(String text) {
        return new JLabel(text) {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Dimension getPreferredSize() {
                java.awt.Dimension base = super.getPreferredSize();
                return new java.awt.Dimension(base.width + 18, base.height);
            }
        };
    }

    private static String money(double value) {
        return String.format(Locale.ROOT, "%,.2f", value);
    }

    private static void installTheme() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // keep the default look and feel
        }

        Color bgApp = new Color(245, 247, 250);
        Color bgCard = Color.WHITE;
        Color fgPrimary = new Color(24, 29, 39);
        Color fgMuted = new Color(100, 110, 128);
        Color borderSoft = BORDER_SOFT;

        Font baseFont = new Font("SansSerif", Font.PLAIN, 13);
        Font boldFont = new Font("SansSerif", Font.BOLD, 13);

        UIManager.put("Panel.background", bgApp);
        UIManager.put("OptionPane.background", bgCard);
        UIManager.put("TabbedPane.background", bgApp);
        UIManager.put("TabbedPane.selected", bgCard);
        UIManager.put("TabbedPane.contentAreaColor", bgCard);
        UIManager.put("TabbedPane.focus", ACCENT);
        UIManager.put("Label.font", baseFont);
        UIManager.put("Label.foreground", fgPrimary);
        UIManager.put("Button.font", boldFont);
        UIManager.put("TextField.font", baseFont);
        UIManager.put("ComboBox.font", baseFont);
        UIManager.put("Table.font", baseFont);
        UIManager.put("Table.foreground", fgPrimary);
        UIManager.put("Table.rowHeight", 28);
        UIManager.put("Table.gridColor", borderSoft);
        UIManager.put("Table.selectionBackground", new Color(219, 234, 254));
        UIManager.put("Table.selectionForeground", INK);
        UIManager.put("TableHeader.font", boldFont);
        UIManager.put("TableHeader.background", new Color(248, 250, 252));
        UIManager.put("TableHeader.foreground", fgMuted);
        UIManager.put("TextArea.font", new Font("Monospaced", Font.PLAIN, 12));
    }
}
