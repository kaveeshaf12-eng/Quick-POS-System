import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainPOS extends JFrame {
    // Modern Slate & Sky Palette
    private static final Color BG_DARK = new Color(15, 23, 42);         // Slate 900
    private static final Color BG_HEADER = new Color(30, 41, 59);       // Slate 800
    private static final Color BG_MAIN = new Color(241, 245, 249);      // Slate 100
    private static final Color CARD_BG = Color.WHITE;
    private static final Color CARD_HOVER = new Color(224, 242, 254);   // Sky 100
    private static final Color ACCENT_BLUE = new Color(2, 132, 199);    // Sky 600
    private static final Color ACCENT_GREEN = new Color(16, 185, 129);  // Emerald 500
    private static final Color ACCENT_PURPLE = new Color(99, 102, 241); // Indigo 500
    private static final Color ACCENT_RED = new Color(239, 68, 68);     // Red 500
    private static final Color ACCENT_AMBER = new Color(245, 158, 11);  // Amber 500
    private static final Color TEXT_DARK = new Color(15, 23, 42);
    private static final Color TEXT_MUTED = new Color(100, 116, 139);
    private static final Color BORDER_LIGHT = new Color(203, 213, 225);

    // Main Tabs & Auto-Lock State
    private JTabbedPane mainTabs;
    private int lastUnprotectedTabIndex = 0;
    private boolean ownerTabUnlocked = false;
    private boolean salesTabUnlocked = false;
    private JLabel liveClockLabel;

    // Tab 1: POS Billing Components
    private JPanel categoryPanel;
    private JPanel itemsGridPanel;
    private DefaultTableModel cartModel;
    private JTable cartTable;
    private JLabel totalLabel;
    private String selectedCategory = "All";

    // Tab 2: Receipt Settings Components
    private JComboBox<String> cmbPrinterName;
    private JCheckBox chkUseSelectedPrinter;
    private String currentLogoPath = "";
    private JLabel lblLogoStatus;
    private JSlider sldLogoSize;
    private JCheckBox chkShowLogo;
    private JTextField txtStoreName, txtAddress, txtPhone, txtEmail, txtWebsite;
    private JTextArea txtFooterNote;
    private JComboBox<String> cmbPaperInches, cmbFontSize;
    private JSpinner spnLineSpacing, spnFeedLines;
    private JCheckBox chkShowStoreInfo, chkShowBillNo, chkShowDateTime, chkShowUnitPrice;
    private ReceiptPreviewCanvas previewCanvas;
    private JLabel lblPreviewSizeTag;

    // Tab 3: Owner Menu & Inventory Manager Components
    private JPanel ownerCardContainer;
    private DefaultTableModel ownerTableModel;
    private JTable ownerTable;
    private JComboBox<String> cmbOwnerCategoryFilter;
    private JTextField txtOwnerSearch;
    private JTextField txtEditId, txtEditCategory, txtEditName, txtEditPrice, txtEditStock;
    private JCheckBox chkEditAvailable;

    // Tab 4: Sales Report Components
    private JPanel salesCardContainer;
    private JTabbedPane periodSubTabs;
    private JTextField txtReportDate;
    private JComboBox<String> cmbReportCategory;
    private JComboBox<String> cmbReportSort;
    private JComboBox<String> cmbReportPrinter;
    private DefaultTableModel salesTableModel;
    private JLabel lblReportSummary;

    public MainPOS() {
        DatabaseHelper.initDatabase();

        setTitle("Quick POS System");
        java.net.URL iconUrl = MainPOS.class.getResource("/pos_icon.png");
        if (iconUrl != null) {
            setIconImage(new javax.swing.ImageIcon(iconUrl).getImage());
        }
        setSize(1320, 810);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG_MAIN);
        setLayout(new BorderLayout(0, 0));

        // Intercept Close Button (X) to show Closing Confirmation & Save Tasks Dialog
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleApplicationClose();
            }
        });

        // 1. TOP HEADER BAR
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBackground(BG_DARK);
        topBar.setBorder(new EmptyBorder(10, 18, 10, 18));

        JPanel brandStack = new JPanel();
        brandStack.setLayout(new BoxLayout(brandStack, BoxLayout.Y_AXIS));
        brandStack.setOpaque(false);

        JLabel brandTitle = new JLabel("QUICK POS SYSTEM");
        brandTitle.setForeground(Color.WHITE);
        brandTitle.setFont(new Font("Segoe UI", Font.BOLD, 20));
        brandTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel brandTagline = new JLabel("Powered by K Fernando");
        brandTagline.setForeground(new Color(148, 163, 184));
        brandTagline.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        brandTagline.setBorder(new EmptyBorder(1, 1, 0, 0));
        brandTagline.setAlignmentX(Component.LEFT_ALIGNMENT);

        brandStack.add(brandTitle);
        brandStack.add(brandTagline);
        topBar.add(brandStack, BorderLayout.WEST);

        add(topBar, BorderLayout.NORTH);

        // 2. CENTER CONTAINER: SMALL LIVE CLOCK STRIP ABOVE TABS + TABS
        JPanel centerShell = new JPanel(new BorderLayout(0, 0));
        centerShell.setBackground(BG_MAIN);

        JPanel clockStrip = new JPanel(new BorderLayout());
        clockStrip.setBackground(new Color(226, 232, 240));
        clockStrip.setBorder(new EmptyBorder(4, 16, 4, 16));

        JLabel subInfo = new JLabel("Direct Thermal Billing, Inventory & Sales Analytics");
        subInfo.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        subInfo.setForeground(TEXT_MUTED);
        clockStrip.add(subInfo, BorderLayout.WEST);

        liveClockLabel = new JLabel("", SwingConstants.RIGHT);
        liveClockLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        liveClockLabel.setForeground(TEXT_DARK);
        JPanel rightStatusPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rightStatusPanel.setOpaque(false);
        rightStatusPanel.add(LicenseManager.createHeaderStatusBadge(LicenseManager.loadState()));
        rightStatusPanel.add(liveClockLabel);
        clockStrip.add(rightStatusPanel, BorderLayout.EAST);
        startLiveClock();

        centerShell.add(clockStrip, BorderLayout.NORTH);

        // Main Tabs
        mainTabs = new JTabbedPane();
        mainTabs.setFont(new Font("Segoe UI", Font.BOLD, 13));
        mainTabs.setBackground(BG_MAIN);
        mainTabs.setForeground(TEXT_DARK);

        mainTabs.addTab("  POS Billing  ", buildPosBillingPanel());
        mainTabs.addTab("  Receipt Settings  ", buildReceiptSettingsPanel());
        mainTabs.addTab("  Owner Menu & Inventory  ", buildOwnerTabShell());
        mainTabs.addTab("  Sales Report  ", buildSalesReportTabShell());

        // Auto-lock both protected tabs whenever user moves to another tab
        mainTabs.addChangeListener(e -> {
            int idx = mainTabs.getSelectedIndex();

            if (idx != 2 && ownerTabUnlocked) {
                ownerTabUnlocked = false;
                ((CardLayout) ownerCardContainer.getLayout()).show(ownerCardContainer, "LOCKED");
            }
            if (idx != 3 && salesTabUnlocked) {
                salesTabUnlocked = false;
                ((CardLayout) salesCardContainer.getLayout()).show(salesCardContainer, "LOCKED");
            }

            if (idx == 2) {
                if (!ownerTabUnlocked) {
                    if (promptOwnerPassword("Owner Menu & Inventory Manager")) {
                        ownerTabUnlocked = true;
                        ((CardLayout) ownerCardContainer.getLayout()).show(ownerCardContainer, "UNLOCKED");
                        refreshOwnerData();
                    } else {
                        mainTabs.setSelectedIndex(lastUnprotectedTabIndex);
                    }
                }
            } else if (idx == 3) {
                if (!salesTabUnlocked) {
                    if (promptOwnerPassword("Sales Report & Analytics")) {
                        salesTabUnlocked = true;
                        ((CardLayout) salesCardContainer.getLayout()).show(salesCardContainer, "UNLOCKED");
                        refreshSalesReportFilters();
                        loadSalesReportTable();
                    } else {
                        mainTabs.setSelectedIndex(lastUnprotectedTabIndex);
                    }
                }
            } else {
                lastUnprotectedTabIndex = idx;
            }
        });

        centerShell.add(mainTabs, BorderLayout.CENTER);
        add(centerShell, BorderLayout.CENTER);

        refreshUI();
        loadSettingsIntoForm();
        restoreSavedPendingCart();
    }

    // =========================================================================
    // CLOSING CONFIRMATION SMALL DIALOG & SAVE TASKS BEFORE EXIT
    // =========================================================================
    private void handleApplicationClose() {
        JDialog exitDialog = new JDialog(this, "Confirm Exit - Quick POS System", true);
        exitDialog.setSize(420, 225);
        exitDialog.setLocationRelativeTo(this);
        exitDialog.setResizable(false);

        JPanel container = new JPanel(new BorderLayout(0, 12));
        container.setBackground(CARD_BG);
        container.setBorder(new EmptyBorder(18, 20, 16, 20));

        // Top Title & Status Info
        JPanel infoStack = new JPanel();
        infoStack.setLayout(new BoxLayout(infoStack, BoxLayout.Y_AXIS));
        infoStack.setBackground(CARD_BG);

        JLabel title = new JLabel("Save tasks & close Quick POS System?");
        title.setFont(new Font("Segoe UI", Font.BOLD, 16));
        title.setForeground(TEXT_DARK);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        int cartRows = cartModel != null ? cartModel.getRowCount() : 0;
        String statusText = cartRows > 0
                ? "Active unprinted bill (" + cartRows + " item(s)) and receipt settings will be saved before closing."
                : "All receipt settings and database records will be saved safely before closing.";

        JLabel desc = new JLabel("<html><div style='width:355px; margin-top:6px; color:#475569;'>" + statusText + "</div></html>");
        desc.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);

        JCheckBox chkSaveTasks = new JCheckBox("Save active cart bill & receipt settings before exit", true);
        chkSaveTasks.setBackground(CARD_BG);
        chkSaveTasks.setFont(new Font("Segoe UI", Font.BOLD, 12));
        chkSaveTasks.setForeground(ACCENT_BLUE);
        chkSaveTasks.setBorder(new EmptyBorder(10, 0, 0, 0));
        chkSaveTasks.setAlignmentX(Component.LEFT_ALIGNMENT);

        infoStack.add(title);
        infoStack.add(desc);
        infoStack.add(chkSaveTasks);
        container.add(infoStack, BorderLayout.CENTER);

        // Action Buttons Row
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnRow.setBackground(CARD_BG);

        JButton btnCancel = createModernButton("Cancel", new Color(100, 116, 139));
        JButton btnExitNow = createModernButton("Exit Only", ACCENT_RED);
        JButton btnSaveAndExit = createModernButton("Save & Exit", ACCENT_GREEN);

        btnCancel.addActionListener(e -> exitDialog.dispose());

        btnExitNow.addActionListener(e -> {
            exitDialog.dispose();
            dispose();
            System.exit(0);
        });

        btnSaveAndExit.addActionListener(e -> {
            if (chkSaveTasks.isSelected()) {
                performSaveTasksBeforeExit();
            }
            exitDialog.dispose();
            dispose();
            System.exit(0);
        });

        btnRow.add(btnCancel);
        btnRow.add(btnExitNow);
        btnRow.add(btnSaveAndExit);
        container.add(btnRow, BorderLayout.SOUTH);

        exitDialog.setContentPane(container);
        exitDialog.setVisible(true);
    }

    private void performSaveTasksBeforeExit() {
        try {
            // 1. Save Receipt & Printer Settings
            DatabaseHelper.saveReceiptSettings(collectSettingsFromForm());

            // 2. Save any active unprinted cart items so they resume on next launch
            List<Object[]> currentCart = new ArrayList<>();
            for (int i = 0; i < cartModel.getRowCount(); i++) {
                currentCart.add(new Object[]{
                    cartModel.getValueAt(i, 0),
                    cartModel.getValueAt(i, 1),
                    cartModel.getValueAt(i, 2),
                    cartModel.getValueAt(i, 3)
                });
            }
            DatabaseHelper.savePendingCart(currentCart);
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void restoreSavedPendingCart() {
        List<Object[]> savedItems = DatabaseHelper.loadAndClearPendingCart();
        if (!savedItems.isEmpty()) {
            for (Object[] row : savedItems) {
                cartModel.addRow(row);
            }
            updateTotal();
        }
    }

    private boolean promptOwnerPassword(String areaName) {
        JPasswordField pf = new JPasswordField(18);
        pf.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(new JLabel("Enter Password to access " + areaName + ":"), BorderLayout.NORTH);
        panel.add(pf, BorderLayout.CENTER);

        int res = JOptionPane.showConfirmDialog(
                this, panel, "Password Required",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE
        );
        if (res == JOptionPane.OK_OPTION) {
            String entered = new String(pf.getPassword());
            if (DatabaseHelper.verifyOwnerPassword(entered)) {
                return true;
            } else {
                JOptionPane.showMessageDialog(this, "Incorrect password! Access denied.", "Access Denied", JOptionPane.ERROR_MESSAGE);
            }
        }
        return false;
    }

    private void startLiveClock() {
        SimpleDateFormat sdf = new SimpleDateFormat("EEE, dd MMM yyyy  |  hh:mm:ss a");
        liveClockLabel.setText(sdf.format(new Date()));
        Timer timer = new Timer(1000, e -> liveClockLabel.setText(sdf.format(new Date())));
        timer.start();
    }

    // =========================================================================
    // TAB 1: POS BILLING PANEL
    // =========================================================================
    private JPanel buildPosBillingPanel() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(BG_MAIN);

        JPanel centerWorkspace = new JPanel(new BorderLayout(12, 0));
        centerWorkspace.setBackground(BG_MAIN);
        centerWorkspace.setBorder(new EmptyBorder(12, 12, 12, 6));

        categoryPanel = new JPanel(new GridLayout(0, 1, 0, 6));
        categoryPanel.setBackground(CARD_BG);
        categoryPanel.setBorder(new EmptyBorder(8, 8, 8, 8));

        JScrollPane catScroll = new JScrollPane(categoryPanel);
        catScroll.setPreferredSize(new Dimension(215, 0));
        catScroll.setBorder(new LineBorder(BORDER_LIGHT, 1, true));
        catScroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        catScroll.getVerticalScrollBar().setUnitIncrement(25);
        centerWorkspace.add(catScroll, BorderLayout.WEST);

        itemsGridPanel = new JPanel(new GridLayout(0, 3, 10, 10));
        itemsGridPanel.setBackground(BG_MAIN);
        itemsGridPanel.setBorder(new EmptyBorder(4, 4, 4, 4));

        JScrollPane gridScroll = new JScrollPane(itemsGridPanel);
        gridScroll.setBorder(null);
        gridScroll.getViewport().setBackground(BG_MAIN);
        gridScroll.getVerticalScrollBar().setUnitIncrement(25);
        centerWorkspace.add(gridScroll, BorderLayout.CENTER);

        root.add(centerWorkspace, BorderLayout.CENTER);

        // Right Cart & Checkout Panel
        JPanel rightPanel = new JPanel(new BorderLayout(0, 8));
        rightPanel.setPreferredSize(new Dimension(435, 0));
        rightPanel.setBackground(CARD_BG);
        rightPanel.setBorder(BorderFactory.createCompoundBorder(
                new EmptyBorder(12, 6, 12, 12),
                BorderFactory.createCompoundBorder(
                        new LineBorder(BORDER_LIGHT, 1, true),
                        new EmptyBorder(10, 10, 10, 10)
                )
        ));

        JLabel cartHeader = new JLabel("Current Bill (Double-click row to edit qty)");
        cartHeader.setFont(new Font("Segoe UI", Font.BOLD, 13));
        cartHeader.setForeground(TEXT_MUTED);
        cartHeader.setBorder(new EmptyBorder(0, 2, 4, 0));
        rightPanel.add(cartHeader, BorderLayout.NORTH);

        String[] cols = {"Item", "Qty", "Price", "Total"};
        cartModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        cartTable = new JTable(cartModel);
        cartTable.setRowHeight(32);
        cartTable.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        cartTable.setSelectionBackground(new Color(224, 242, 254));
        cartTable.setSelectionForeground(TEXT_DARK);
        cartTable.setShowGrid(false);
        cartTable.setIntercellSpacing(new Dimension(0, 1));
        cartTable.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);

        JTableHeader header = cartTable.getTableHeader();
        header.setFont(new Font("Segoe UI", Font.BOLD, 12));
        header.setBackground(BG_MAIN);
        header.setForeground(TEXT_DARK);
        header.setPreferredSize(new Dimension(0, 30));

        DefaultTableCellRenderer centerAlign = new DefaultTableCellRenderer();
        centerAlign.setHorizontalAlignment(SwingConstants.CENTER);

        DefaultTableCellRenderer currencyRenderer = new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                if (value instanceof Number) {
                    setText(String.format("%.2f", ((Number) value).doubleValue()));
                } else {
                    super.setValue(value);
                }
            }
        };
        currencyRenderer.setHorizontalAlignment(SwingConstants.RIGHT);

        cartTable.getColumnModel().getColumn(0).setPreferredWidth(215);
        cartTable.getColumnModel().getColumn(1).setPreferredWidth(40);
        cartTable.getColumnModel().getColumn(1).setMaxWidth(50);
        cartTable.getColumnModel().getColumn(1).setCellRenderer(centerAlign);
        cartTable.getColumnModel().getColumn(2).setPreferredWidth(68);
        cartTable.getColumnModel().getColumn(2).setMaxWidth(80);
        cartTable.getColumnModel().getColumn(2).setCellRenderer(currencyRenderer);
        cartTable.getColumnModel().getColumn(3).setPreferredWidth(75);
        cartTable.getColumnModel().getColumn(3).setMaxWidth(90);
        cartTable.getColumnModel().getColumn(3).setCellRenderer(currencyRenderer);

        cartTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    editSelectedQuantityPrompt();
                }
            }
        });

        JScrollPane cartScroll = new JScrollPane(cartTable);
        cartScroll.setBorder(new LineBorder(BORDER_LIGHT, 1));
        cartScroll.getViewport().setBackground(Color.WHITE);
        cartScroll.getVerticalScrollBar().setUnitIncrement(20);
        rightPanel.add(cartScroll, BorderLayout.CENTER);

        JPanel bottomCheckoutArea = new JPanel(new BorderLayout(0, 8));
        bottomCheckoutArea.setOpaque(false);

        JPanel qtyControlBar = new JPanel(new GridLayout(1, 3, 6, 0));
        qtyControlBar.setOpaque(false);

        JButton btnQtyMinus = createModernButton("- Qty", new Color(71, 85, 105));
        JButton btnQtyPlus = createModernButton("+ Qty", ACCENT_BLUE);
        JButton btnRemoveRow = createModernButton("Remove", ACCENT_RED);

        btnQtyMinus.addActionListener(e -> changeSelectedQty(-1));
        btnQtyPlus.addActionListener(e -> changeSelectedQty(1));
        btnRemoveRow.addActionListener(e -> removeSelectedRow());

        qtyControlBar.add(btnQtyMinus);
        qtyControlBar.add(btnQtyPlus);
        qtyControlBar.add(btnRemoveRow);
        bottomCheckoutArea.add(qtyControlBar, BorderLayout.NORTH);

        JPanel actionStack = new JPanel(new BorderLayout(0, 8));
        actionStack.setOpaque(false);

        JPanel totalBox = new JPanel(new BorderLayout());
        totalBox.setBackground(BG_MAIN);
        totalBox.setBorder(new EmptyBorder(10, 12, 10, 12));
        JLabel lblGrand = new JLabel("GRAND TOTAL");
        lblGrand.setFont(new Font("Segoe UI", Font.BOLD, 13));
        lblGrand.setForeground(TEXT_MUTED);
        totalLabel = new JLabel("LKR 0.00", SwingConstants.RIGHT);
        totalLabel.setFont(new Font("Segoe UI", Font.BOLD, 22));
        totalLabel.setForeground(TEXT_DARK);
        totalBox.add(lblGrand, BorderLayout.WEST);
        totalBox.add(totalLabel, BorderLayout.EAST);

        JPanel primaryButtonRow = new JPanel(new GridBagLayout());
        primaryButtonRow.setOpaque(false);
        GridBagConstraints btnGbc = new GridBagConstraints();
        btnGbc.fill = GridBagConstraints.BOTH;
        btnGbc.gridy = 0;
        btnGbc.ipady = 10;

        JButton btnClear = createModernButton("Clear Cart", new Color(100, 116, 139));
        btnClear.setFont(new Font("Segoe UI", Font.BOLD, 13));

        JButton btnPrint = createModernButton("PRINT RECEIPT & CLEAR", ACCENT_GREEN);
        btnPrint.setFont(new Font("Segoe UI", Font.BOLD, 15));

        btnClear.addActionListener(e -> clearCart());
        btnPrint.addActionListener(e -> printAndClear());

        btnGbc.gridx = 0;
        btnGbc.weightx = 0.35;
        btnGbc.insets = new Insets(0, 0, 0, 6);
        primaryButtonRow.add(btnClear, btnGbc);

        btnGbc.gridx = 1;
        btnGbc.weightx = 0.65;
        btnGbc.insets = new Insets(0, 0, 0, 0);
        primaryButtonRow.add(btnPrint, btnGbc);

        actionStack.add(totalBox, BorderLayout.NORTH);
        actionStack.add(primaryButtonRow, BorderLayout.SOUTH);
        bottomCheckoutArea.add(actionStack, BorderLayout.CENTER);

        rightPanel.add(bottomCheckoutArea, BorderLayout.SOUTH);
        root.add(rightPanel, BorderLayout.EAST);

        return root;
    }

    // =========================================================================
    // TAB 2: RECEIPT SETTINGS & WYSIWYG LIVE GRAPHICAL PREVIEW
    // =========================================================================
    private JPanel buildReceiptSettingsPanel() {
        JPanel root = new JPanel(new BorderLayout(16, 0));
        root.setBackground(BG_MAIN);
        root.setBorder(new EmptyBorder(12, 16, 12, 16));

        JPanel formCard = new JPanel(new BorderLayout(0, 10));
        formCard.setBackground(CARD_BG);
        formCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(14, 18, 14, 18)
        ));

        JLabel formTitle = new JLabel("Printer Connection, Receipt Logo, Paper Size (2\" / 3\" / 4\") & Details");
        formTitle.setFont(new Font("Segoe UI", Font.BOLD, 16));
        formTitle.setForeground(TEXT_DARK);
        formCard.add(formTitle, BorderLayout.NORTH);

        JPanel fieldsGrid = new JPanel(new GridBagLayout());
        fieldsGrid.setBackground(CARD_BG);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JPanel printerConnectBox = new JPanel(new BorderLayout(8, 6));
        printerConnectBox.setBackground(BG_MAIN);
        printerConnectBox.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(8, 10, 8, 10)
        ));

        JPanel printerTopRow = new JPanel(new BorderLayout(8, 0));
        printerTopRow.setBackground(BG_MAIN);

        cmbPrinterName = new JComboBox<>();
        cmbPrinterName.setFont(new Font("Segoe UI", Font.BOLD, 13));
        refreshPrinterDropdown("");

        JButton btnFindPrinters = createModernButton("Find Printers", ACCENT_BLUE);
        btnFindPrinters.addActionListener(e -> {
            String prev = cmbPrinterName.getSelectedItem() != null ? cmbPrinterName.getSelectedItem().toString() : "";
            refreshPrinterDropdown(prev);
            JOptionPane.showMessageDialog(this, "Found " + cmbPrinterName.getItemCount() + " printer(s) connected to this PC.");
        });

        printerTopRow.add(cmbPrinterName, BorderLayout.CENTER);
        printerTopRow.add(btnFindPrinters, BorderLayout.EAST);

        chkUseSelectedPrinter = createStyledCheckBox("Set this selected printer as Default POS Receipt Printer");
        chkUseSelectedPrinter.setSelected(true);

        printerConnectBox.add(printerTopRow, BorderLayout.NORTH);
        printerConnectBox.add(chkUseSelectedPrinter, BorderLayout.SOUTH);

        JPanel logoControlBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        logoControlBox.setBackground(CARD_BG);
        JButton btnChooseLogo = createModernButton("Choose Logo", ACCENT_BLUE);
        JButton btnClearLogo = createModernButton("Clear", new Color(100, 116, 139));
        lblLogoStatus = new JLabel("No logo selected");
        lblLogoStatus.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        lblLogoStatus.setForeground(TEXT_MUTED);

        btnChooseLogo.addActionListener(e -> chooseLogoFile());
        btnClearLogo.addActionListener(e -> {
            currentLogoPath = "";
            lblLogoStatus.setText("No logo selected");
            updateLivePreview();
        });

        logoControlBox.add(btnChooseLogo);
        logoControlBox.add(btnClearLogo);
        logoControlBox.add(lblLogoStatus);

        sldLogoSize = new JSlider(40, 180, 95);
        sldLogoSize.setBackground(CARD_BG);
        sldLogoSize.setMajorTickSpacing(35);
        sldLogoSize.setPaintTicks(true);

        txtStoreName = createStyledTextField();
        txtAddress = createStyledTextField();
        txtPhone = createStyledTextField();
        txtEmail = createStyledTextField();
        txtWebsite = createStyledTextField();

        txtFooterNote = new JTextArea(2, 20);
        txtFooterNote.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        txtFooterNote.setLineWrap(true);
        txtFooterNote.setWrapStyleWord(true);
        txtFooterNote.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(6, 8, 6, 8)
        ));

        cmbPaperInches = new JComboBox<>(new String[]{"2 inch", "3 inch", "4 inch"});
        cmbPaperInches.setFont(new Font("Segoe UI", Font.BOLD, 13));

        cmbFontSize = new JComboBox<>(new String[]{"Small", "Normal", "Large"});
        cmbFontSize.setFont(new Font("Segoe UI", Font.PLAIN, 13));

        spnLineSpacing = new JSpinner(new SpinnerNumberModel(4, 1, 12, 1));
        spnLineSpacing.setFont(new Font("Segoe UI", Font.PLAIN, 13));

        spnFeedLines = new JSpinner(new SpinnerNumberModel(3, 0, 10, 1));
        spnFeedLines.setFont(new Font("Segoe UI", Font.PLAIN, 13));

        int row = 0;
        addFormRow(fieldsGrid, gbc, row++, "Printer Name:", printerConnectBox);
        addFormRow(fieldsGrid, gbc, row++, "Top Receipt Logo:", logoControlBox);
        addFormRow(fieldsGrid, gbc, row++, "Logo Width (px):", sldLogoSize);
        addFormRow(fieldsGrid, gbc, row++, "Business / Store Name:", txtStoreName);
        addFormRow(fieldsGrid, gbc, row++, "Address:", txtAddress);
        addFormRow(fieldsGrid, gbc, row++, "Phone Number(s):", txtPhone);
        addFormRow(fieldsGrid, gbc, row++, "Email Address:", txtEmail);
        addFormRow(fieldsGrid, gbc, row++, "Website / Social:", txtWebsite);
        addFormRow(fieldsGrid, gbc, row++, "Footer Message:", new JScrollPane(txtFooterNote));

        JPanel printSpecsPanel = new JPanel(new GridLayout(1, 4, 10, 0));
        printSpecsPanel.setBackground(CARD_BG);
        printSpecsPanel.add(wrapLabeledControl("Paper Width (Inches):", cmbPaperInches));
        printSpecsPanel.add(wrapLabeledControl("Font Size:", cmbFontSize));
        printSpecsPanel.add(wrapLabeledControl("Line Spacing:", spnLineSpacing));
        printSpecsPanel.add(wrapLabeledControl("Bottom Feed:", spnFeedLines));

        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(8, 6, 6, 6);
        fieldsGrid.add(printSpecsPanel, gbc);

        JPanel togglesPanel = new JPanel(new GridLayout(3, 2, 10, 4));
        togglesPanel.setBackground(BG_MAIN);
        togglesPanel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));

        chkShowLogo = createStyledCheckBox("Print Top Logo Image");
        chkShowStoreInfo = createStyledCheckBox("Print Store Header Info");
        chkShowBillNo = createStyledCheckBox("Print Invoice Number");
        chkShowDateTime = createStyledCheckBox("Print Date & Time");
        chkShowUnitPrice = createStyledCheckBox("Show Unit Price Column (3\" & 4\")");

        togglesPanel.add(chkShowLogo);
        togglesPanel.add(chkShowStoreInfo);
        togglesPanel.add(chkShowBillNo);
        togglesPanel.add(chkShowDateTime);
        togglesPanel.add(chkShowUnitPrice);

        gbc.gridy = row++;
        fieldsGrid.add(togglesPanel, gbc);

        JScrollPane formScroll = new JScrollPane(fieldsGrid);
        formScroll.setBorder(null);
        formScroll.getVerticalScrollBar().setUnitIncrement(25);
        formCard.add(formScroll, BorderLayout.CENTER);

        JPanel formButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        formButtons.setBackground(CARD_BG);

        JButton btnTestPrint = createModernButton("Test Print Sample", BG_HEADER);
        JButton btnSaveSettings = createModernButton("Save Receipt Settings", ACCENT_GREEN);
        btnSaveSettings.setFont(new Font("Segoe UI", Font.BOLD, 14));

        btnSaveSettings.addActionListener(e -> saveSettingsFromForm(true));
        btnTestPrint.addActionListener(e -> {
            saveSettingsFromForm(false);
            ReceiptPrinter.printReceipt("A-00001", getSampleReceiptItems(), 3000.00);
        });

        formButtons.add(btnTestPrint);
        formButtons.add(btnSaveSettings);
        formCard.add(formButtons, BorderLayout.SOUTH);

        root.add(formCard, BorderLayout.CENTER);

        JPanel previewCard = new JPanel(new BorderLayout(0, 8));
        previewCard.setPreferredSize(new Dimension(440, 0));
        previewCard.setBackground(CARD_BG);
        previewCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(14, 14, 14, 14)
        ));

        JPanel previewTop = new JPanel(new BorderLayout());
        previewTop.setBackground(CARD_BG);
        JLabel previewTitle = new JLabel("Live Print Preview");
        previewTitle.setFont(new Font("Segoe UI", Font.BOLD, 15));
        previewTitle.setForeground(TEXT_DARK);

        lblPreviewSizeTag = new JLabel("3 inch (80mm)", SwingConstants.RIGHT);
        lblPreviewSizeTag.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblPreviewSizeTag.setForeground(ACCENT_BLUE);

        previewTop.add(previewTitle, BorderLayout.WEST);
        previewTop.add(lblPreviewSizeTag, BorderLayout.EAST);
        previewCard.add(previewTop, BorderLayout.NORTH);

        JPanel trayPanel = new JPanel(new GridBagLayout());
        trayPanel.setBackground(new Color(203, 213, 225));
        previewCanvas = new ReceiptPreviewCanvas();
        trayPanel.add(previewCanvas);

        JScrollPane previewScroll = new JScrollPane(trayPanel);
        previewScroll.setBorder(new LineBorder(BORDER_LIGHT, 1));
        previewScroll.getVerticalScrollBar().setUnitIncrement(25);
        previewCard.add(previewScroll, BorderLayout.CENTER);

        root.add(previewCard, BorderLayout.EAST);

        attachLivePreviewListeners();
        return root;
    }

    private void refreshPrinterDropdown(String preferredPrinter) {
        if (cmbPrinterName == null) return;
        cmbPrinterName.removeAllItems();
        List<String> printers = ReceiptPrinter.getAvailablePrinters();
        for (String p : printers) {
            cmbPrinterName.addItem(p);
        }
        if (preferredPrinter != null && !preferredPrinter.isEmpty()) {
            cmbPrinterName.setSelectedItem(preferredPrinter);
        }
    }

    // =========================================================================
    // TAB 3: PASSWORD-PROTECTED OWNER MENU & INVENTORY MANAGER
    // =========================================================================
    private JPanel buildOwnerTabShell() {
        ownerCardContainer = new JPanel(new CardLayout());
        ownerCardContainer.setBackground(BG_MAIN);

        JPanel lockedPanel = new JPanel(new GridBagLayout());
        lockedPanel.setBackground(BG_MAIN);
        JButton btnUnlockNow = createModernButton("Unlock Owner Menu & Inventory Manager", ACCENT_PURPLE);
        btnUnlockNow.setFont(new Font("Segoe UI", Font.BOLD, 15));
        btnUnlockNow.addActionListener(e -> {
            if (promptOwnerPassword("Owner Menu & Inventory Manager")) {
                ownerTabUnlocked = true;
                ((CardLayout) ownerCardContainer.getLayout()).show(ownerCardContainer, "UNLOCKED");
                refreshOwnerData();
            }
        });
        lockedPanel.add(btnUnlockNow);

        ownerCardContainer.add(lockedPanel, "LOCKED");
        ownerCardContainer.add(buildOwnerUnlockedWorkspace(), "UNLOCKED");

        return ownerCardContainer;
    }

    private JPanel buildOwnerUnlockedWorkspace() {
        JPanel root = new JPanel(new BorderLayout(14, 10));
        root.setBackground(BG_MAIN);
        root.setBorder(new EmptyBorder(12, 16, 12, 16));

        JPanel ownerTopBar = new JPanel(new BorderLayout());
        ownerTopBar.setBackground(CARD_BG);
        ownerTopBar.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(10, 14, 10, 14)
        ));

        JPanel filterGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterGroup.setBackground(CARD_BG);

        JLabel lblFilter = new JLabel("Category:");
        lblFilter.setFont(new Font("Segoe UI", Font.BOLD, 12));
        cmbOwnerCategoryFilter = new JComboBox<>(new String[]{"All"});
        cmbOwnerCategoryFilter.setPreferredSize(new Dimension(185, 32));
        cmbOwnerCategoryFilter.addActionListener(e -> loadOwnerTable());

        JLabel lblSearch = new JLabel("Search Item:");
        lblSearch.setFont(new Font("Segoe UI", Font.BOLD, 12));
        txtOwnerSearch = createStyledTextField();
        txtOwnerSearch.setPreferredSize(new Dimension(200, 32));
        txtOwnerSearch.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { loadOwnerTable(); }
            public void removeUpdate(DocumentEvent e) { loadOwnerTable(); }
            public void changedUpdate(DocumentEvent e) { loadOwnerTable(); }
        });

        filterGroup.add(lblFilter);
        filterGroup.add(cmbOwnerCategoryFilter);
        filterGroup.add(lblSearch);
        filterGroup.add(txtOwnerSearch);
        ownerTopBar.add(filterGroup, BorderLayout.WEST);

        JPanel adminTools = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        adminTools.setBackground(CARD_BG);

        JButton btnImportCsv = createModernButton("Import CSV", ACCENT_BLUE);
        JButton btnExportCsv = createModernButton("Export CSV", ACCENT_GREEN);
        JButton btnChangePass = createModernButton("Change Password", new Color(71, 85, 105));
        JButton btnLockTab = createModernButton("Lock Tab", ACCENT_RED);

        btnImportCsv.addActionListener(e -> CsvManager.importItemsFromCSV(this, () -> {
            refreshUI();
            refreshOwnerData();
        }));
        btnExportCsv.addActionListener(e -> CsvManager.exportItemsToCSV(this));
        btnChangePass.addActionListener(e -> showChangePasswordDialog());
        btnLockTab.addActionListener(e -> {
            ownerTabUnlocked = false;
            ((CardLayout) ownerCardContainer.getLayout()).show(ownerCardContainer, "LOCKED");
            mainTabs.setSelectedIndex(0);
        });

        adminTools.add(btnImportCsv);
        adminTools.add(btnExportCsv);
        adminTools.add(btnChangePass);
        adminTools.add(btnLockTab);
        ownerTopBar.add(adminTools, BorderLayout.EAST);

        root.add(ownerTopBar, BorderLayout.NORTH);

        JPanel tableCard = new JPanel(new BorderLayout(0, 8));
        tableCard.setBackground(CARD_BG);
        tableCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(12, 12, 12, 12)
        ));

        JLabel tableTitle = new JLabel("Menu Items & Inventory Stock (Click any row to edit details on the right)");
        tableTitle.setFont(new Font("Segoe UI", Font.BOLD, 14));
        tableTitle.setForeground(TEXT_DARK);
        tableCard.add(tableTitle, BorderLayout.NORTH);

        String[] cols = {"ID", "Category", "Item Name", "Price (LKR)", "Stock Qty", "Available"};
        ownerTableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        ownerTable = new JTable(ownerTableModel);
        ownerTable.setRowHeight(30);
        ownerTable.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        ownerTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ownerTable.setSelectionBackground(new Color(224, 242, 254));
        ownerTable.setSelectionForeground(TEXT_DARK);

        JTableHeader th = ownerTable.getTableHeader();
        th.setFont(new Font("Segoe UI", Font.BOLD, 12));
        th.setBackground(BG_MAIN);
        th.setPreferredSize(new Dimension(0, 32));

        ownerTable.getColumnModel().getColumn(0).setPreferredWidth(45);
        ownerTable.getColumnModel().getColumn(1).setPreferredWidth(150);
        ownerTable.getColumnModel().getColumn(2).setPreferredWidth(230);
        ownerTable.getColumnModel().getColumn(3).setPreferredWidth(95);
        ownerTable.getColumnModel().getColumn(4).setPreferredWidth(80);
        ownerTable.getColumnModel().getColumn(5).setPreferredWidth(80);

        ownerTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                populateEditorFromSelectedRow();
            }
        });

        JScrollPane tableScroll = new JScrollPane(ownerTable);
        tableScroll.setBorder(new LineBorder(BORDER_LIGHT, 1));
        tableScroll.getVerticalScrollBar().setUnitIncrement(25);
        tableCard.add(tableScroll, BorderLayout.CENTER);

        root.add(tableCard, BorderLayout.CENTER);

        JPanel editorCard = new JPanel(new BorderLayout(0, 12));
        editorCard.setPreferredSize(new Dimension(370, 0));
        editorCard.setBackground(CARD_BG);
        editorCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(16, 16, 16, 16)
        ));

        JLabel editorTitle = new JLabel("Add / Edit Item & Inventory");
        editorTitle.setFont(new Font("Segoe UI", Font.BOLD, 16));
        editorTitle.setForeground(TEXT_DARK);
        editorCard.add(editorTitle, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(CARD_BG);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        txtEditId = createStyledTextField();
        txtEditId.setEditable(false);
        txtEditId.setBackground(BG_MAIN);

        txtEditCategory = createStyledTextField();
        txtEditName = createStyledTextField();
        txtEditPrice = createStyledTextField();
        txtEditStock = createStyledTextField();
        txtEditStock.setText("100");

        chkEditAvailable = createStyledCheckBox("Available on POS Billing Screen");
        chkEditAvailable.setSelected(true);

        int r = 0;
        addFormRow(form, gbc, r++, "Item ID (Auto):", txtEditId);
        addFormRow(form, gbc, r++, "Category Name:", txtEditCategory);
        addFormRow(form, gbc, r++, "Item Name:", txtEditName);
        addFormRow(form, gbc, r++, "Price (LKR):", txtEditPrice);
        addFormRow(form, gbc, r++, "Stock Quantity:", txtEditStock);

        gbc.gridx = 0;
        gbc.gridy = r++;
        gbc.gridwidth = 2;
        form.add(chkEditAvailable, gbc);

        editorCard.add(form, BorderLayout.CENTER);

        JPanel btnGrid = new JPanel(new GridLayout(2, 2, 8, 8));
        btnGrid.setBackground(CARD_BG);

        JButton btnClearFields = createModernButton("Clear Form", new Color(100, 116, 139));
        JButton btnAddNew = createModernButton("+ Add New Item", ACCENT_PURPLE);
        JButton btnUpdateSelected = createModernButton("Save Changes", ACCENT_GREEN);
        JButton btnDeleteSelected = createModernButton("Delete Item", ACCENT_RED);

        btnClearFields.addActionListener(e -> clearOwnerEditor());
        btnAddNew.addActionListener(e -> saveNewOwnerItem());
        btnUpdateSelected.addActionListener(e -> updateExistingOwnerItem());
        btnDeleteSelected.addActionListener(e -> deleteSelectedOwnerItem());

        btnGrid.add(btnClearFields);
        btnGrid.add(btnAddNew);
        btnGrid.add(btnUpdateSelected);
        btnGrid.add(btnDeleteSelected);

        editorCard.add(btnGrid, BorderLayout.SOUTH);
        root.add(editorCard, BorderLayout.EAST);

        return root;
    }

    // =========================================================================
    // TAB 4: PASSWORD-PROTECTED SALES REPORT (PER DAY, WEEK, MONTH + PDF/PRINT)
    // =========================================================================
    private JPanel buildSalesReportTabShell() {
        salesCardContainer = new JPanel(new CardLayout());
        salesCardContainer.setBackground(BG_MAIN);

        JPanel lockedPanel = new JPanel(new GridBagLayout());
        lockedPanel.setBackground(BG_MAIN);
        JButton btnUnlockSales = createModernButton("Unlock Sales Report & Analytics", ACCENT_BLUE);
        btnUnlockSales.setFont(new Font("Segoe UI", Font.BOLD, 15));
        btnUnlockSales.addActionListener(e -> {
            if (promptOwnerPassword("Sales Report & Analytics")) {
                salesTabUnlocked = true;
                ((CardLayout) salesCardContainer.getLayout()).show(salesCardContainer, "UNLOCKED");
                refreshSalesReportFilters();
                loadSalesReportTable();
            }
        });
        lockedPanel.add(btnUnlockSales);

        salesCardContainer.add(lockedPanel, "LOCKED");
        salesCardContainer.add(buildSalesReportUnlockedWorkspace(), "UNLOCKED");

        return salesCardContainer;
    }

    private JPanel buildSalesReportUnlockedWorkspace() {
        JPanel root = new JPanel(new BorderLayout(12, 10));
        root.setBackground(BG_MAIN);
        root.setBorder(new EmptyBorder(12, 16, 12, 16));

        JPanel topControlCard = new JPanel(new BorderLayout(0, 8));
        topControlCard.setBackground(CARD_BG);
        topControlCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(10, 14, 10, 14)
        ));

        periodSubTabs = new JTabbedPane();
        periodSubTabs.setFont(new Font("Segoe UI", Font.BOLD, 13));
        periodSubTabs.addTab("  Per Day  ", new JPanel());
        periodSubTabs.addTab("  Per Week  ", new JPanel());
        periodSubTabs.addTab("  Per Month  ", new JPanel());
        periodSubTabs.setPreferredSize(new Dimension(0, 34));
        periodSubTabs.addChangeListener(e -> loadSalesReportTable());

        topControlCard.add(periodSubTabs, BorderLayout.NORTH);

        JPanel filterRow = new JPanel(new BorderLayout(10, 0));
        filterRow.setBackground(CARD_BG);

        JPanel leftFilters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        leftFilters.setBackground(CARD_BG);

        JLabel lblDate = new JLabel("Reference Date (YYYY-MM-DD):");
        lblDate.setFont(new Font("Segoe UI", Font.BOLD, 12));
        txtReportDate = createStyledTextField();
        txtReportDate.setText(LocalDate.now().toString());
        txtReportDate.setPreferredSize(new Dimension(115, 32));

        JButton btnToday = createModernButton("Today", new Color(71, 85, 105));
        btnToday.addActionListener(e -> {
            txtReportDate.setText(LocalDate.now().toString());
            loadSalesReportTable();
        });

        JLabel lblCat = new JLabel("Category:");
        lblCat.setFont(new Font("Segoe UI", Font.BOLD, 12));
        cmbReportCategory = new JComboBox<>(new String[]{"All"});
        cmbReportCategory.setPreferredSize(new Dimension(155, 32));
        cmbReportCategory.addActionListener(e -> loadSalesReportTable());

        JLabel lblSort = new JLabel("Sort By:");
        lblSort.setFont(new Font("Segoe UI", Font.BOLD, 12));
        cmbReportSort = new JComboBox<>(new String[]{
            "Time (Newest First)",
            "Time (Oldest First)",
            "Amount (High to Low)",
            "Amount (Low to High)",
            "Category (A - Z)"
        });
        cmbReportSort.setPreferredSize(new Dimension(165, 32));
        cmbReportSort.addActionListener(e -> loadSalesReportTable());

        JButton btnRefreshReport = createModernButton("Apply Filter", ACCENT_BLUE);
        btnRefreshReport.addActionListener(e -> loadSalesReportTable());

        leftFilters.add(lblDate);
        leftFilters.add(txtReportDate);
        leftFilters.add(btnToday);
        leftFilters.add(lblCat);
        leftFilters.add(cmbReportCategory);
        leftFilters.add(lblSort);
        leftFilters.add(cmbReportSort);
        leftFilters.add(btnRefreshReport);

        JPanel rightPrintBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        rightPrintBox.setBackground(CARD_BG);

        cmbReportPrinter = new JComboBox<>();
        cmbReportPrinter.setPreferredSize(new Dimension(180, 32));

        JButton btnPrintReportPdf = createModernButton("Print / Save PDF", ACCENT_GREEN);
        btnPrintReportPdf.addActionListener(e -> exportOrPrintSalesReport());

        rightPrintBox.add(cmbReportPrinter);
        rightPrintBox.add(btnPrintReportPdf);

        filterRow.add(leftFilters, BorderLayout.WEST);
        filterRow.add(rightPrintBox, BorderLayout.EAST);
        topControlCard.add(filterRow, BorderLayout.SOUTH);

        root.add(topControlCard, BorderLayout.NORTH);

        JPanel tableCard = new JPanel(new BorderLayout(0, 8));
        tableCard.setBackground(CARD_BG);
        tableCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(12, 12, 12, 12)
        ));

        String[] cols = {"Date & Time", "Bill No", "Category", "Item Name", "Qty", "Unit Price (LKR)", "Subtotal (LKR)"};
        salesTableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable salesTable = new JTable(salesTableModel);
        salesTable.setRowHeight(30);
        salesTable.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        salesTable.setSelectionBackground(new Color(224, 242, 254));

        JTableHeader th = salesTable.getTableHeader();
        th.setFont(new Font("Segoe UI", Font.BOLD, 12));
        th.setBackground(BG_MAIN);
        th.setPreferredSize(new Dimension(0, 32));

        JScrollPane scroll = new JScrollPane(salesTable);
        scroll.setBorder(new LineBorder(BORDER_LIGHT, 1));
        scroll.getVerticalScrollBar().setUnitIncrement(25);
        tableCard.add(scroll, BorderLayout.CENTER);

        JPanel summaryBar = new JPanel(new BorderLayout());
        summaryBar.setBackground(BG_MAIN);
        summaryBar.setBorder(new EmptyBorder(10, 14, 10, 14));

        lblReportSummary = new JLabel("Total Orders/Lines: 0   |   Total Qty Sold: 0   |   Total Sales: LKR 0.00");
        lblReportSummary.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblReportSummary.setForeground(TEXT_DARK);
        summaryBar.add(lblReportSummary, BorderLayout.WEST);

        tableCard.add(summaryBar, BorderLayout.SOUTH);
        root.add(tableCard, BorderLayout.CENTER);

        return root;
    }

    private void refreshSalesReportFilters() {
        if (cmbReportCategory != null) {
            String curCat = cmbReportCategory.getSelectedItem() != null ? cmbReportCategory.getSelectedItem().toString() : "All";
            cmbReportCategory.removeAllItems();
            for (String c : DatabaseHelper.getCategories()) {
                cmbReportCategory.addItem(c);
            }
            cmbReportCategory.setSelectedItem(curCat);
        }
        if (cmbReportPrinter != null) {
            cmbReportPrinter.removeAllItems();
            for (String p : ReceiptPrinter.getAvailablePrinters()) {
                cmbReportPrinter.addItem(p);
            }
            for (int i = 0; i < cmbReportPrinter.getItemCount(); i++) {
                if (cmbReportPrinter.getItemAt(i).toLowerCase().contains("pdf")) {
                    cmbReportPrinter.setSelectedIndex(i);
                    break;
                }
            }
        }
    }

    private String getSelectedReportPeriod() {
        if (periodSubTabs == null) return "Per Day";
        int idx = periodSubTabs.getSelectedIndex();
        if (idx == 1) return "Per Week";
        if (idx == 2) return "Per Month";
        return "Per Day";
    }

    private void loadSalesReportTable() {
        if (salesTableModel == null) return;
        String period = getSelectedReportPeriod();
        String refDate = txtReportDate != null ? txtReportDate.getText().trim() : LocalDate.now().toString();
        String cat = cmbReportCategory != null && cmbReportCategory.getSelectedItem() != null
                ? cmbReportCategory.getSelectedItem().toString() : "All";
        String sort = cmbReportSort != null && cmbReportSort.getSelectedItem() != null
                ? cmbReportSort.getSelectedItem().toString() : "Time (Newest First)";

        List<Object[]> rows = DatabaseHelper.getSalesReport(period, refDate, cat, sort);
        salesTableModel.setRowCount(0);

        int totalQty = 0;
        double totalSales = 0.0;

        for (Object[] r : rows) {
            int qty = (int) r[4];
            double unit = (double) r[5];
            double sub = (double) r[6];
            totalQty += qty;
            totalSales += sub;

            salesTableModel.addRow(new Object[]{
                r[0], r[1], r[2], r[3], qty,
                String.format("%.2f", unit),
                String.format("%.2f", sub)
            });
        }

        lblReportSummary.setText(String.format(
                "%s (%s)   |   Line Items: %d   |   Total Qty Sold: %d   |   Total Revenue: LKR %.2f",
                period, refDate, rows.size(), totalQty, totalSales
        ));
    }

    private void exportOrPrintSalesReport() {
        String period = getSelectedReportPeriod();
        String refDate = txtReportDate.getText().trim();
        String cat = cmbReportCategory.getSelectedItem() != null ? cmbReportCategory.getSelectedItem().toString() : "All";
        String sort = cmbReportSort.getSelectedItem() != null ? cmbReportSort.getSelectedItem().toString() : "Time (Newest First)";
        String printer = cmbReportPrinter.getSelectedItem() != null ? cmbReportPrinter.getSelectedItem().toString() : "";

        List<Object[]> rows = DatabaseHelper.getSalesReport(period, refDate, cat, sort);
        if (rows.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No sales records found for " + period + " (" + refDate + ").");
            return;
        }

        int totalQty = 0;
        double totalRev = 0.0;
        for (Object[] r : rows) {
            totalQty += (int) r[4];
            totalRev += (double) r[6];
        }

        ReceiptPrinter.printSalesReport(period + " (" + refDate + ")", cat, sort, rows, totalRev, totalQty, printer);
    }

    // =========================================================================
    // OWNER INVENTORY CRUD HELPERS
    // =========================================================================
    private void refreshOwnerData() {
        String currentFilter = cmbOwnerCategoryFilter.getSelectedItem() != null
                ? cmbOwnerCategoryFilter.getSelectedItem().toString() : "All";
        cmbOwnerCategoryFilter.removeAllItems();
        for (String cat : DatabaseHelper.getCategories()) {
            cmbOwnerCategoryFilter.addItem(cat);
        }
        cmbOwnerCategoryFilter.setSelectedItem(currentFilter);
        loadOwnerTable();
    }

    private void loadOwnerTable() {
        if (ownerTableModel == null) return;
        String catFilter = cmbOwnerCategoryFilter.getSelectedItem() != null
                ? cmbOwnerCategoryFilter.getSelectedItem().toString() : "All";
        String search = txtOwnerSearch != null ? txtOwnerSearch.getText() : "";

        ownerTableModel.setRowCount(0);
        for (Object[] row : DatabaseHelper.getAllItemsForOwner(catFilter, search)) {
            ownerTableModel.addRow(new Object[]{
                row[0],
                row[1],
                row[2],
                String.format("%.2f", (double) row[3]),
                row[4],
                ((boolean) row[5]) ? "Yes" : "No"
            });
        }
    }

    private void populateEditorFromSelectedRow() {
        int row = ownerTable.getSelectedRow();
        if (row == -1) return;
        txtEditId.setText(ownerTableModel.getValueAt(row, 0).toString());
        txtEditCategory.setText(ownerTableModel.getValueAt(row, 1).toString());
        txtEditName.setText(ownerTableModel.getValueAt(row, 2).toString());
        txtEditPrice.setText(ownerTableModel.getValueAt(row, 3).toString());
        txtEditStock.setText(ownerTableModel.getValueAt(row, 4).toString());
        chkEditAvailable.setSelected("Yes".equals(ownerTableModel.getValueAt(row, 5).toString()));
    }

    private void clearOwnerEditor() {
        ownerTable.clearSelection();
        txtEditId.setText("");
        txtEditCategory.setText("");
        txtEditName.setText("");
        txtEditPrice.setText("");
        txtEditStock.setText("100");
        chkEditAvailable.setSelected(true);
    }

    private void saveNewOwnerItem() {
        try {
            String cat = txtEditCategory.getText().trim();
            String name = txtEditName.getText().trim();
            double price = Double.parseDouble(txtEditPrice.getText().trim());
            int stock = Integer.parseInt(txtEditStock.getText().trim());
            boolean avail = chkEditAvailable.isSelected();

            if (cat.isEmpty() || name.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Category and Item Name are required.");
                return;
            }
            DatabaseHelper.addItem(cat, name, price, stock, avail);
            refreshUI();
            refreshOwnerData();
            clearOwnerEditor();
            JOptionPane.showMessageDialog(this, "New item added successfully!");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error adding item: " + ex.getMessage());
        }
    }

    private void updateExistingOwnerItem() {
        if (txtEditId.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Select an item from the table first to update.");
            return;
        }
        try {
            int id = Integer.parseInt(txtEditId.getText().trim());
            String cat = txtEditCategory.getText().trim();
            String name = txtEditName.getText().trim();
            double price = Double.parseDouble(txtEditPrice.getText().trim());
            int stock = Integer.parseInt(txtEditStock.getText().trim());
            boolean avail = chkEditAvailable.isSelected();

            if (cat.isEmpty() || name.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Category and Item Name cannot be empty.");
                return;
            }
            DatabaseHelper.updateItem(id, cat, name, price, stock, avail);
            refreshUI();
            refreshOwnerData();
            JOptionPane.showMessageDialog(this, "Item & inventory updated!");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error updating item: " + ex.getMessage());
        }
    }

    private void deleteSelectedOwnerItem() {
        if (txtEditId.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Select an item from the table first to delete.");
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete '" + txtEditName.getText() + "' permanently?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            try {
                int id = Integer.parseInt(txtEditId.getText().trim());
                DatabaseHelper.deleteItemById(id);
                refreshUI();
                refreshOwnerData();
                clearOwnerEditor();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Error deleting item: " + ex.getMessage());
            }
        }
    }

    private void showChangePasswordDialog() {
        JPasswordField pfNew = new JPasswordField();
        JPasswordField pfConfirm = new JPasswordField();
        Object[] msg = {"New Password:", pfNew, "Confirm New Password:", pfConfirm};

        int res = JOptionPane.showConfirmDialog(this, msg, "Change Admin Password", JOptionPane.OK_CANCEL_OPTION);
        if (res == JOptionPane.OK_OPTION) {
            String p1 = new String(pfNew.getPassword()).trim();
            String p2 = new String(pfConfirm.getPassword()).trim();
            if (p1.isEmpty() || !p1.equals(p2)) {
                JOptionPane.showMessageDialog(this, "Passwords do not match or are empty.");
                return;
            }
            try {
                DatabaseHelper.updateOwnerPassword(p1);
                JOptionPane.showMessageDialog(this, "Password updated successfully!");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Error updating password: " + ex.getMessage());
            }
        }
    }

    // =========================================================================
    // RECEIPT PREVIEW & SETTINGS HELPERS
    // =========================================================================
    private void chooseLogoFile() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select Black & White Receipt Logo");
        chooser.setFileFilter(new FileNameExtensionFilter("Image Files (PNG, JPG, BMP)", "png", "jpg", "jpeg", "bmp"));
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File selected = chooser.getSelectedFile();
            currentLogoPath = selected.getAbsolutePath();
            lblLogoStatus.setText(selected.getName());
            chkShowLogo.setSelected(true);
            updateLivePreview();
        }
    }

    private List<Object[]> getSampleReceiptItems() {
        List<Object[]> sample = new ArrayList<>();
        sample.add(new Object[]{"Caesar Salad", 1, 1200.00, 1200.00});
        sample.add(new Object[]{"Chicken Cheese Kottu", 1, 1800.00, 1800.00});
        return sample;
    }

    private class ReceiptPreviewCanvas extends JPanel {
        private Map<String, String> previewCfg = new HashMap<>();

        public void setConfig(Map<String, String> cfg) {
            this.previewCfg = cfg;
            String inches = cfg.getOrDefault("paper_inches", "3 inch");
            double ptWidth = ReceiptPrinter.getPaperWidthPoints(inches);
            int pixelW = (int) Math.round(ptWidth * 1.25);

            java.awt.image.BufferedImage dummy = new java.awt.image.BufferedImage(10, 10, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            Graphics2D gMeasure = dummy.createGraphics();
            int logicalH = ReceiptPrinter.renderReceipt(gMeasure, (int) ptWidth, "A-00001", getSampleReceiptItems(), 3000.00, cfg);
            gMeasure.dispose();

            int pixelH = (int) Math.round(logicalH * 1.25);
            setPreferredSize(new Dimension(pixelW, Math.max(320, pixelH)));
            revalidate();
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2d = (Graphics2D) g.create();
            g2d.setColor(Color.WHITE);
            g2d.fillRect(0, 0, getWidth(), getHeight());

            g2d.scale(1.25, 1.25);
            String inches = previewCfg.getOrDefault("paper_inches", "3 inch");
            int logicalW = (int) ReceiptPrinter.getPaperWidthPoints(inches);
            ReceiptPrinter.renderReceipt(g2d, logicalW, "A-00001", getSampleReceiptItems(), 3000.00, previewCfg);
            g2d.dispose();
        }
    }

    private void addFormRow(JPanel panel, GridBagConstraints gbc, int row, String label, Component comp) {
        gbc.gridwidth = 1;
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.32;
        JLabel lbl = new JLabel(label);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        lbl.setForeground(TEXT_DARK);
        panel.add(lbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.68;
        panel.add(comp, gbc);
    }

    private JPanel wrapLabeledControl(String title, JComponent comp) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setBackground(CARD_BG);
        JLabel lbl = new JLabel(title);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lbl.setForeground(TEXT_MUTED);
        p.add(lbl, BorderLayout.NORTH);
        p.add(comp, BorderLayout.CENTER);
        return p;
    }

    private JTextField createStyledTextField() {
        JTextField tf = new JTextField();
        tf.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        tf.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(6, 8, 6, 8)
        ));
        return tf;
    }

    private JCheckBox createStyledCheckBox(String text) {
        JCheckBox cb = new JCheckBox(text);
        cb.setBackground(BG_MAIN);
        cb.setFont(new Font("Segoe UI", Font.BOLD, 12));
        cb.setForeground(TEXT_DARK);
        cb.setFocusPainted(false);
        return cb;
    }

    private void attachLivePreviewListeners() {
        DocumentListener docListener = new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { updateLivePreview(); }
            public void removeUpdate(DocumentEvent e) { updateLivePreview(); }
            public void changedUpdate(DocumentEvent e) { updateLivePreview(); }
        };
        txtStoreName.getDocument().addDocumentListener(docListener);
        txtAddress.getDocument().addDocumentListener(docListener);
        txtPhone.getDocument().addDocumentListener(docListener);
        txtEmail.getDocument().addDocumentListener(docListener);
        txtWebsite.getDocument().addDocumentListener(docListener);
        txtFooterNote.getDocument().addDocumentListener(docListener);

        sldLogoSize.addChangeListener(e -> updateLivePreview());
        cmbPaperInches.addActionListener(e -> updateLivePreview());
        cmbFontSize.addActionListener(e -> updateLivePreview());
        spnLineSpacing.addChangeListener(e -> updateLivePreview());
        spnFeedLines.addChangeListener(e -> updateLivePreview());
        chkShowLogo.addActionListener(e -> updateLivePreview());
        chkShowStoreInfo.addActionListener(e -> updateLivePreview());
        chkShowBillNo.addActionListener(e -> updateLivePreview());
        chkShowDateTime.addActionListener(e -> updateLivePreview());
        chkShowUnitPrice.addActionListener(e -> updateLivePreview());
    }

    private Map<String, String> collectSettingsFromForm() {
        Map<String, String> s = new HashMap<>();
        String selectedPrinter = cmbPrinterName != null && cmbPrinterName.getSelectedItem() != null
                ? cmbPrinterName.getSelectedItem().toString() : "";
        s.put("printer_name", selectedPrinter);
        s.put("use_selected_printer", chkUseSelectedPrinter != null && chkUseSelectedPrinter.isSelected() ? "1" : "0");
        s.put("logo_path", currentLogoPath);
        s.put("logo_size", String.valueOf(sldLogoSize.getValue()));
        s.put("show_logo", chkShowLogo.isSelected() ? "1" : "0");
        s.put("store_name", txtStoreName.getText().trim());
        s.put("address", txtAddress.getText().trim());
        s.put("phone", txtPhone.getText().trim());
        s.put("email", txtEmail.getText().trim());
        s.put("website", txtWebsite.getText().trim());
        s.put("footer_note", txtFooterNote.getText().trim());
        s.put("paper_inches", (String) cmbPaperInches.getSelectedItem());
        s.put("font_size", (String) cmbFontSize.getSelectedItem());
        s.put("line_spacing", String.valueOf(spnLineSpacing.getValue()));
        s.put("feed_lines", String.valueOf(spnFeedLines.getValue()));
        s.put("show_store_info", chkShowStoreInfo.isSelected() ? "1" : "0");
        s.put("show_bill_no", chkShowBillNo.isSelected() ? "1" : "0");
        s.put("show_datetime", chkShowDateTime.isSelected() ? "1" : "0");
        s.put("show_unit_price", chkShowUnitPrice.isSelected() ? "1" : "0");
        return s;
    }

    private void loadSettingsIntoForm() {
        Map<String, String> s = DatabaseHelper.getReceiptSettings();
        String savedPrinter = s.getOrDefault("printer_name", "");
        refreshPrinterDropdown(savedPrinter);
        chkUseSelectedPrinter.setSelected("1".equals(s.getOrDefault("use_selected_printer", "1")));

        currentLogoPath = s.getOrDefault("logo_path", "");
        if (!currentLogoPath.isEmpty()) {
            lblLogoStatus.setText(new File(currentLogoPath).getName());
        } else {
            lblLogoStatus.setText("No logo selected");
        }
        sldLogoSize.setValue(Integer.parseInt(s.getOrDefault("logo_size", "95")));
        chkShowLogo.setSelected("1".equals(s.get("show_logo")));
        txtStoreName.setText(s.getOrDefault("store_name", ""));
        txtAddress.setText(s.getOrDefault("address", ""));
        txtPhone.setText(s.getOrDefault("phone", ""));
        txtEmail.setText(s.getOrDefault("email", ""));
        txtWebsite.setText(s.getOrDefault("website", ""));
        txtFooterNote.setText(s.getOrDefault("footer_note", ""));
        cmbPaperInches.setSelectedItem(s.getOrDefault("paper_inches", "3 inch"));
        cmbFontSize.setSelectedItem(s.getOrDefault("font_size", "Normal"));
        spnLineSpacing.setValue(Integer.parseInt(s.getOrDefault("line_spacing", "4")));
        spnFeedLines.setValue(Integer.parseInt(s.getOrDefault("feed_lines", "3")));
        chkShowStoreInfo.setSelected("1".equals(s.get("show_store_info")));
        chkShowBillNo.setSelected("1".equals(s.get("show_bill_no")));
        chkShowDateTime.setSelected("1".equals(s.get("show_datetime")));
        chkShowUnitPrice.setSelected("1".equals(s.get("show_unit_price")));
        updateLivePreview();
    }

    private void updateLivePreview() {
        if (previewCanvas != null) {
            Map<String, String> cfg = collectSettingsFromForm();
            String inches = cfg.getOrDefault("paper_inches", "3 inch");
            lblPreviewSizeTag.setText(inches + ("2 inch".equals(inches) ? " (58mm)" : ("3 inch".equals(inches) ? " (80mm)" : " (104mm)")));
            previewCanvas.setConfig(cfg);
        }
    }

    private void saveSettingsFromForm(boolean showMsg) {
        try {
            DatabaseHelper.saveReceiptSettings(collectSettingsFromForm());
            if (showMsg) {
                JOptionPane.showMessageDialog(this, "Receipt & Printer settings saved successfully!");
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error saving settings: " + ex.getMessage());
        }
    }

    // =========================================================================
    // POS BILLING DATA & CART LOGIC
    // =========================================================================
    private void refreshUI() {
        loadCategories();
        loadItems(selectedCategory);
    }

    private void loadCategories() {
        categoryPanel.removeAll();
        for (String cat : DatabaseHelper.getCategories()) {
            boolean isSelected = cat.equals(selectedCategory);
            JButton btn = new JButton(cat);
            btn.setPreferredSize(new Dimension(185, 38));
            btn.setHorizontalAlignment(SwingConstants.LEFT);
            btn.setFont(new Font("Segoe UI", isSelected ? Font.BOLD : Font.PLAIN, 13));
            btn.setFocusPainted(false);
            btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
            btn.setBackground(isSelected ? ACCENT_AMBER : CARD_BG);
            btn.setForeground(TEXT_DARK);
            btn.setBorder(BorderFactory.createCompoundBorder(
                    new LineBorder(isSelected ? ACCENT_AMBER : BORDER_LIGHT, 1, true),
                    new EmptyBorder(6, 10, 6, 10)
            ));
            btn.addActionListener(e -> {
                selectedCategory = cat;
                refreshUI();
            });
            categoryPanel.add(btn);
        }
        categoryPanel.revalidate();
        categoryPanel.repaint();
    }

    private void loadItems(String category) {
        itemsGridPanel.removeAll();
        for (Object[] item : DatabaseHelper.getAvailableItemsByCategory(category)) {
            String name = (String) item[2];
            double price = (double) item[3];

            JButton itemBtn = new JButton("<html><center><div style='padding:2px;'><b style='font-size:11px; color:#0F172A;'>"
                    + name + "</b><br><span style='font-size:10px; color:#0284C7; font-weight:bold;'>LKR "
                    + String.format("%.2f", price) + "</span></div></center></html>");
            itemBtn.setPreferredSize(new Dimension(150, 84));
            itemBtn.setBackground(CARD_BG);
            itemBtn.setFocusPainted(false);
            itemBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
            itemBtn.setBorder(new LineBorder(BORDER_LIGHT, 1, true));

            itemBtn.addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    itemBtn.setBackground(CARD_HOVER);
                    itemBtn.setBorder(new LineBorder(ACCENT_BLUE, 1, true));
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    itemBtn.setBackground(CARD_BG);
                    itemBtn.setBorder(new LineBorder(BORDER_LIGHT, 1, true));
                }
            });

            itemBtn.addActionListener(e -> addToCart(name, price));
            itemsGridPanel.add(itemBtn);
        }
        itemsGridPanel.revalidate();
        itemsGridPanel.repaint();
    }

    private void addToCart(String name, double price) {
        for (int i = 0; i < cartModel.getRowCount(); i++) {
            if (cartModel.getValueAt(i, 0).equals(name)) {
                int qty = (int) cartModel.getValueAt(i, 1) + 1;
                cartModel.setValueAt(qty, i, 1);
                cartModel.setValueAt(qty * price, i, 3);
                cartTable.setRowSelectionInterval(i, i);
                updateTotal();
                return;
            }
        }
        cartModel.addRow(new Object[]{name, 1, price, price});
        int newRow = cartModel.getRowCount() - 1;
        cartTable.setRowSelectionInterval(newRow, newRow);
        updateTotal();
    }

    private void changeSelectedQty(int delta) {
        int row = cartTable.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Please select an item in the cart first.");
            return;
        }
        int currentQty = (int) cartModel.getValueAt(row, 1);
        double unitPrice = (double) cartModel.getValueAt(row, 2);
        int newQty = currentQty + delta;

        if (newQty <= 0) {
            cartModel.removeRow(row);
            if (cartModel.getRowCount() > 0) {
                int nextSel = Math.min(row, cartModel.getRowCount() - 1);
                cartTable.setRowSelectionInterval(nextSel, nextSel);
            }
        } else {
            cartModel.setValueAt(newQty, row, 1);
            cartModel.setValueAt(newQty * unitPrice, row, 3);
        }
        updateTotal();
    }

    private void removeSelectedRow() {
        int row = cartTable.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Please select an item in the cart to remove.");
            return;
        }
        cartModel.removeRow(row);
        if (cartModel.getRowCount() > 0) {
            int nextSel = Math.min(row, cartModel.getRowCount() - 1);
            cartTable.setRowSelectionInterval(nextSel, nextSel);
        }
        updateTotal();
    }

    private void editSelectedQuantityPrompt() {
        int row = cartTable.getSelectedRow();
        if (row == -1) return;

        String itemName = (String) cartModel.getValueAt(row, 0);
        int currentQty = (int) cartModel.getValueAt(row, 1);
        double unitPrice = (double) cartModel.getValueAt(row, 2);

        String input = JOptionPane.showInputDialog(this,
                "Enter quantity for " + itemName + " (0 to remove):",
                currentQty);
        if (input != null) {
            try {
                int newQty = Integer.parseInt(input.trim());
                if (newQty <= 0) {
                    cartModel.removeRow(row);
                } else {
                    cartModel.setValueAt(newQty, row, 1);
                    cartModel.setValueAt(newQty * unitPrice, row, 3);
                }
                updateTotal();
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Please enter a valid whole number.");
            }
        }
    }

    private void updateTotal() {
        double total = 0;
        for (int i = 0; i < cartModel.getRowCount(); i++) {
            total += (double) cartModel.getValueAt(i, 3);
        }
        totalLabel.setText(String.format("LKR %.2f", total));
    }

    private void clearCart() {
        cartModel.setRowCount(0);
        updateTotal();
    }

    private void printAndClear() {
        if (cartModel.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "Cart is empty! Add items first.");
            return;
        }

        List<Object[]> items = new ArrayList<>();
        double grandTotal = 0;
        for (int i = 0; i < cartModel.getRowCount(); i++) {
            Object[] row = {
                cartModel.getValueAt(i, 0),
                cartModel.getValueAt(i, 1),
                cartModel.getValueAt(i, 2),
                cartModel.getValueAt(i, 3)
            };
            items.add(row);
            grandTotal += (double) row[3];
        }

        String billNo = "INV-" + (System.currentTimeMillis() % 100000);
        DatabaseHelper.saveSaleAndDeductStock(billNo, items, grandTotal);
        ReceiptPrinter.printReceipt(billNo, items, grandTotal);
        clearCart();
    }

    private JButton createModernButton(String text, Color bg) {
        JButton btn = new JButton(text);
        btn.setBackground(bg);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btn.setBorder(new EmptyBorder(8, 14, 8, 14));
        return btn;
    }

    // =========================================================================
    // 5-SECOND WELCOME SPLASH POP-UP BEFORE STARTING APPLICATION
    // =========================================================================
    private static void showWelcomeSplashThenLaunch() {
        JWindow splash = new JWindow();
        splash.setSize(460, 230);
        splash.setLocationRelativeTo(null);

        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(BG_DARK);
        card.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(ACCENT_BLUE, 2),
                new EmptyBorder(24, 28, 22, 28)
        ));

        JPanel textStack = new JPanel();
        textStack.setLayout(new BoxLayout(textStack, BoxLayout.Y_AXIS));
        textStack.setOpaque(false);

        JLabel lblWelcome = new JLabel("WELCOME TO");
        lblWelcome.setForeground(ACCENT_BLUE);
        lblWelcome.setFont(new Font("Segoe UI", Font.BOLD, 12));
        lblWelcome.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblApp = new JLabel("QUICK POS SYSTEM");
        lblApp.setForeground(Color.WHITE);
        lblApp.setFont(new Font("Segoe UI", Font.BOLD, 28));
        lblApp.setBorder(new EmptyBorder(4, 0, 2, 0));
        lblApp.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblPowered = new JLabel("Powered by K Fernando");
        lblPowered.setForeground(new Color(148, 163, 184));
        lblPowered.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        lblPowered.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblDesc = new JLabel("Fast Thermal Billing, Inventory Control & Sales Reporting");
        lblDesc.setForeground(new Color(203, 213, 225));
        lblDesc.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        lblDesc.setBorder(new EmptyBorder(14, 0, 0, 0));
        lblDesc.setAlignmentX(Component.LEFT_ALIGNMENT);

        textStack.add(lblWelcome);
        textStack.add(lblApp);
        textStack.add(lblPowered);
        textStack.add(lblDesc);
        card.add(textStack, BorderLayout.CENTER);

        JProgressBar progress = new JProgressBar(0, 100);
        progress.setValue(0);
        progress.setForeground(ACCENT_GREEN);
        progress.setBackground(BG_HEADER);
        progress.setBorderPainted(false);
        progress.setPreferredSize(new Dimension(0, 6));
        card.add(progress, BorderLayout.SOUTH);

        splash.setContentPane(card);
        splash.setVisible(true);

        final int[] elapsed = {0};
        Timer splashTimer = new Timer(50, e -> {
            elapsed[0] += 50;
            int pct = Math.min(100, (elapsed[0] * 100) / 5000);
            progress.setValue(pct);
            if (elapsed[0] >= 5000) {
                ((Timer) e.getSource()).stop();
                splash.dispose();
                new MainPOS().setVisible(true);
            }
        });
        splashTimer.start();
    }

    public static void main(String[] args) {
        LicenseManager.LicenseState licState = LicenseManager.loadState();
        LicenseManager.showSplashWithLicenseNote(licState);

        if (!LicenseManager.promptProductKeyDialog(null, licState, true)) {
            System.exit(0);
        }

        SwingUtilities.invokeLater(MainPOS::showWelcomeSplashThenLaunch);
    }
}