import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.Properties;

public class LicenseManager {
    private static final long TWO_DAYS_MS = 2L * 24L * 60L * 60L * 1000L;
    private static final int KEY_CHECKSUM = 22942; // 8842 + 9910 + 1980 + 2210
    private static final String BACKUP_FILE = ".sys_lic.dat";

    public static class LicenseState {
        public boolean isPaid;
        public long installTime;
        public long lastSeenTime;
        public String activatedKey;

        public long getRemainingMs() {
            long now = Math.max(System.currentTimeMillis(), lastSeenTime);
            return Math.max(0L, (installTime + TWO_DAYS_MS) - now);
        }

        public boolean isExpired() {
            return !isPaid && getRemainingMs() <= 0L;
        }

        public String getSplashNote() {
            if (isPaid) {
                return "PAID VERSION ACTIVATED -Licensed";
            }
            if (isExpired()) {
                return "2-DAY TRIAL EXPIRED — Product Key Activation is Required";
            }
            long rem = getRemainingMs();
            long hours = rem / (1000L * 60L * 60L);
            long mins = (rem / (1000L * 60L)) % 60L;
            return "2-DAY FREE TRIAL ACTIVE — " + hours + "h " + mins + "m Remaining";
        }

        public String getHeaderBadgeText() {
            if (isPaid) {
                return " PAID VERSION ";
            }
            if (isExpired()) {
                return " TRIAL EXPIRED ";
            }
            long rem = getRemainingMs();
            long hours = rem / (1000L * 60L * 60L);
            return " TRIAL VERSION (" + hours + "h left) ";
        }
    }

    public static LicenseState loadState() {
        long now = System.currentTimeMillis();
        LicenseState state = new LicenseState();
        state.isPaid = false;
        state.installTime = now;
        state.lastSeenTime = now;
        state.activatedKey = "";

        // 1. Read backup file (survives DB deletion)
        File backup = new File(BACKUP_FILE);
        if (backup.exists()) {
            try (FileInputStream fis = new FileInputStream(backup)) {
                Properties p = new Properties();
                p.load(fis);
                state.isPaid = Boolean.parseBoolean(p.getProperty("paid", "false"));
                state.installTime = Long.parseLong(p.getProperty("inst", String.valueOf(now)));
                state.lastSeenTime = Long.parseLong(p.getProperty("seen", String.valueOf(now)));
                state.activatedKey = p.getProperty("key", "");
            } catch (Exception ignored) {}
        }

        // 2. Read SQLite table and take earliest install / latest seen / paid status
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:pos_data.db");
             Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS app_license (" +
                    "id INTEGER PRIMARY KEY CHECK (id = 1), " +
                    "is_paid INTEGER DEFAULT 0, " +
                    "install_time INTEGER NOT NULL, " +
                    "last_seen INTEGER NOT NULL, " +
                    "product_key TEXT)");

            ResultSet rs = st.executeQuery("SELECT is_paid, install_time, last_seen, product_key FROM app_license WHERE id = 1");
            if (rs.next()) {
                boolean dbPaid = rs.getInt("is_paid") == 1;
                long dbInst = rs.getLong("install_time");
                long dbSeen = rs.getLong("last_seen");
                String dbKey = rs.getString("product_key");

                if (dbPaid) {
                    state.isPaid = true;
                    state.activatedKey = dbKey != null ? dbKey : state.activatedKey;
                }
                state.installTime = Math.min(state.installTime, dbInst);
                state.lastSeenTime = Math.max(state.lastSeenTime, Math.max(dbSeen, now));
            } else {
                state.lastSeenTime = Math.max(state.lastSeenTime, now);
            }
        } catch (Exception ignored) {}

        saveState(state);
        return state;
    }

    public static void saveState(LicenseState state) {
        // Save to SQLite
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:pos_data.db");
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO app_license (id, is_paid, install_time, last_seen, product_key) VALUES (1, ?, ?, ?, ?) " +
                     "ON CONFLICT(id) DO UPDATE SET is_paid=excluded.is_paid, install_time=excluded.install_time, last_seen=excluded.last_seen, product_key=excluded.product_key")) {
            ps.setInt(1, state.isPaid ? 1 : 0);
            ps.setLong(2, state.installTime);
            ps.setLong(3, state.lastSeenTime);
            ps.setString(4, state.activatedKey);
            ps.executeUpdate();
        } catch (Exception ignored) {}

        // Save to hidden backup file
        try {
            File backup = new File(BACKUP_FILE);
            Properties p = new Properties();
            p.setProperty("paid", String.valueOf(state.isPaid));
            p.setProperty("inst", String.valueOf(state.installTime));
            p.setProperty("seen", String.valueOf(state.lastSeenTime));
            p.setProperty("key", state.activatedKey != null ? state.activatedKey : "");
            try (FileOutputStream fos = new FileOutputStream(backup)) {
                p.store(fos, "Quick POS License Metadata");
            }
            try {
                Files.setAttribute(backup.toPath(), "dos:hidden", true);
            } catch (Exception ignored) {}
        } catch (Exception ignored) {}
    }

    public static boolean validateProductKey(String rawKey) {
        if (rawKey == null) return false;
        String key = rawKey.trim().toUpperCase();
        if (!key.matches("^POS-\\d{4}-\\d{4}-\\d{4}-\\d{4}$")) {
            return false;
        }
        String[] parts = key.split("-");
        int sum = Integer.parseInt(parts[1]) + Integer.parseInt(parts[2]) +
                  Integer.parseInt(parts[3]) + Integer.parseInt(parts[4]);
        return sum == KEY_CHECKSUM;
    }

    public static void showSplashWithLicenseNote(LicenseState state) {
        JWindow splash = new JWindow();
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(new Color(15, 23, 42));
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(56, 189, 248), 2),
                new EmptyBorder(24, 32, 24, 32)
        ));

        JLabel title = new JLabel("QUICK POS SYSTEM", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 25));
        title.setForeground(Color.WHITE);

        JLabel sub = new JLabel("Powered and Designed by K Fernando", SwingConstants.CENTER);
        sub.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        sub.setForeground(new Color(148, 163, 184));

        JPanel centerBox = new JPanel(new GridLayout(2, 1, 0, 4));
        centerBox.setOpaque(false);
        centerBox.add(title);
        centerBox.add(sub);

        JLabel noteLabel = new JLabel(state.getSplashNote(), SwingConstants.CENTER);
        noteLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        noteLabel.setOpaque(true);
        noteLabel.setBorder(new EmptyBorder(8, 14, 8, 14));
        if (state.isPaid) {
            noteLabel.setBackground(new Color(22, 101, 52));
            noteLabel.setForeground(new Color(187, 247, 208));
        } else if (state.isExpired()) {
            noteLabel.setBackground(new Color(153, 27, 27));
            noteLabel.setForeground(new Color(254, 202, 202));
        } else {
            noteLabel.setBackground(new Color(146, 64, 14));
            noteLabel.setForeground(new Color(254, 243, 199));
        }

        panel.add(centerBox, BorderLayout.CENTER);
        panel.add(noteLabel, BorderLayout.SOUTH);

        splash.setContentPane(panel);
        splash.pack();
        splash.setLocationRelativeTo(null);
        splash.setVisible(true);

        try {
            Thread.sleep(5000);
        } catch (InterruptedException ignored) {}
        splash.dispose();
    }

    /**
     * Shows the Product Key pop-up after the welcome splash.
     * Returns true if the user can enter the app (Paid, Active Trial, or newly Activated).
     * Returns false if Trial Expired and user cancels/closes without a valid key.
     */
    public static boolean promptProductKeyDialog(Component parent, LicenseState state, boolean forceLockIfExpired) {
        if (state.isPaid) return true;

        boolean expired = state.isExpired();
        JDialog dialog = new JDialog((Frame) null, expired ? "Trial Expired — Product Activation Required" : "Quick POS System — License Activation", true);
        dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(Color.WHITE);
        root.setBorder(new EmptyBorder(18, 22, 18, 22));

        JLabel heading = new JLabel(expired
                ? "Your 2-Day Free Trial Has Ended"
                : "2-Day Trial Mode Active (" + (state.getRemainingMs() / (1000L * 60L * 60L)) + " hours left)");
        heading.setFont(new Font("Segoe UI", Font.BOLD, 16));
        heading.setForeground(expired ? new Color(185, 28, 28) : new Color(15, 23, 42));

        JLabel info = new JLabel("<html>Enter your Product Key to unlock Paid Version permanently.</html>");
        info.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        info.setForeground(new Color(71, 85, 105));

        JTextField keyField = new JTextField(22);
        keyField.setFont(new Font("Consolas", Font.BOLD, 15));
        keyField.setHorizontalAlignment(JTextField.CENTER);
        keyField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(148, 163, 184), 1),
                new EmptyBorder(8, 10, 8, 10)
        ));

        JPanel center = new JPanel(new GridLayout(3, 1, 0, 8));
        center.setOpaque(false);
        center.add(heading);
        center.add(info);
        center.add(keyField);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnRow.setOpaque(false);

        final boolean[] allowed = {false};

        JButton activateBtn = new JButton("Activate Product Key");
        activateBtn.setBackground(new Color(22, 163, 74));
        activateBtn.setForeground(Color.WHITE);
        activateBtn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        activateBtn.setFocusPainted(false);

        JButton secondaryBtn = new JButton(expired && forceLockIfExpired ? "Exit Application" : "Continue Trial");
        secondaryBtn.setBackground(new Color(71, 85, 105));
        secondaryBtn.setForeground(Color.WHITE);
        secondaryBtn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        secondaryBtn.setFocusPainted(false);

        activateBtn.addActionListener(e -> {
            String entered = keyField.getText().trim().toUpperCase();
            if (validateProductKey(entered)) {
                state.isPaid = true;
                state.activatedKey = entered;
                saveState(state);
                JOptionPane.showMessageDialog(dialog,
                        "Product Key Accepted!\nQuick POS System is now unlocked as PAID VERSION.",
                        "Activation Successful", JOptionPane.INFORMATION_MESSAGE);
                allowed[0] = true;
                dialog.dispose();
            } else {
                JOptionPane.showMessageDialog(dialog,
                        "Invalid Product Key.\nPlease enter a valid key in format: POS-XXXX-XXXX-XXXX-XXXX",
                        "Invalid Key", JOptionPane.ERROR_MESSAGE);
            }
        });

        secondaryBtn.addActionListener(e -> {
            if (expired && forceLockIfExpired) {
                allowed[0] = false;
            } else {
                allowed[0] = true;
            }
            dialog.dispose();
        });

        btnRow.add(secondaryBtn);
        btnRow.add(activateBtn);

        root.add(center, BorderLayout.CENTER);
        root.add(btnRow, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);

        return allowed[0];
    }

    /**
     * Creates the small highlighted status badge placed to the left of Date & Time.
     * Clicking it lets a trial user enter a Product Key anytime.
     */
    public static JLabel createHeaderStatusBadge(LicenseState state) {
        JLabel badge = new JLabel(state.getHeaderBadgeText());
        badge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        badge.setOpaque(true);
        badge.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        badge.setToolTipText(state.isPaid ? "Licensed Paid Version" : "Click to enter Product Key");
        applyBadgeStyle(badge, state);

        badge.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (!state.isPaid) {
                    promptProductKeyDialog(badge, state, false);
                    badge.setText(state.getHeaderBadgeText());
                    applyBadgeStyle(badge, state);
                }
            }
        });
        return badge;
    }

    private static void applyBadgeStyle(JLabel badge, LicenseState state) {
        if (state.isPaid) {
            badge.setBackground(new Color(22, 163, 74));   // Highlighted Emerald Green
            badge.setForeground(Color.WHITE);
            badge.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(134, 239, 172), 1),
                    new EmptyBorder(2, 8, 2, 8)
            ));
        } else {
            badge.setBackground(new Color(217, 119, 6));   // Highlighted Amber/Orange
            badge.setForeground(Color.WHITE);
            badge.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(253, 224, 71), 1),
                    new EmptyBorder(2, 8, 2, 8)
            ));
        }
    }
}
