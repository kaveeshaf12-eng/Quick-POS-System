import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class DatabaseHelper {
    private static final String DB_URL = "jdbc:sqlite:pos_data.db";

    public static Connection connect() throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            e.printStackTrace();
        }
        return DriverManager.getConnection(DB_URL);
    }

    public static void initDatabase() {
        String createItemsTable = """
            CREATE TABLE IF NOT EXISTS items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                category TEXT NOT NULL,
                name TEXT NOT NULL UNIQUE,
                price REAL NOT NULL,
                stock_qty INTEGER NOT NULL DEFAULT 100,
                available INTEGER NOT NULL DEFAULT 1
            );
        """;

        String createSalesTable = """
            CREATE TABLE IF NOT EXISTS sales (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                bill_no TEXT NOT NULL,
                total REAL NOT NULL,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
        """;

        String createSaleItemsTable = """
            CREATE TABLE IF NOT EXISTS sale_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                bill_no TEXT NOT NULL,
                category TEXT NOT NULL,
                item_name TEXT NOT NULL,
                qty INTEGER NOT NULL,
                unit_price REAL NOT NULL,
                subtotal REAL NOT NULL,
                sold_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            );
        """;

        String createPendingCartTable = """
            CREATE TABLE IF NOT EXISTS pending_cart (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                item_name TEXT NOT NULL,
                qty INTEGER NOT NULL,
                unit_price REAL NOT NULL,
                subtotal REAL NOT NULL
            );
        """;

        String createAuthTable = """
            CREATE TABLE IF NOT EXISTS owner_auth (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                password TEXT NOT NULL
            );
        """;

        try (Connection conn = connect(); Statement stmt = conn.createStatement()) {
            stmt.execute(createItemsTable);
            stmt.execute(createSalesTable);
            stmt.execute(createSaleItemsTable);
            stmt.execute(createPendingCartTable);
            stmt.execute(createAuthTable);

            createAndSeedSettingsTable(conn);

            stmt.execute("INSERT OR IGNORE INTO owner_auth (id, password) VALUES (1, 'pos-k.f')");
            stmt.execute("UPDATE owner_auth SET password = 'pos-k.f' WHERE id = 1 AND password = 'ocean14admin'");

            ensureColumnExists(conn, "items", "stock_qty", "INTEGER NOT NULL DEFAULT 100");
            ensureColumnExists(conn, "items", "available", "INTEGER NOT NULL DEFAULT 1");
            ensureColumnExists(conn, "receipt_settings_v2", "printer_name", "TEXT NOT NULL DEFAULT ''");
            ensureColumnExists(conn, "receipt_settings_v2", "use_selected_printer", "INTEGER NOT NULL DEFAULT 1");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static void createAndSeedSettingsTable(Connection conn) throws SQLException {
        String createSettingsTable = """
            CREATE TABLE IF NOT EXISTS receipt_settings_v2 (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                printer_name TEXT NOT NULL DEFAULT '',
                use_selected_printer INTEGER NOT NULL DEFAULT 1,
                logo_path TEXT NOT NULL,
                logo_size INTEGER NOT NULL,
                show_logo INTEGER NOT NULL,
                store_name TEXT NOT NULL,
                address TEXT NOT NULL,
                phone TEXT NOT NULL,
                email TEXT NOT NULL,
                website TEXT NOT NULL,
                footer_note TEXT NOT NULL,
                paper_inches TEXT NOT NULL,
                font_size TEXT NOT NULL,
                line_spacing INTEGER NOT NULL,
                feed_lines INTEGER NOT NULL,
                show_store_info INTEGER NOT NULL,
                show_bill_no INTEGER NOT NULL,
                show_datetime INTEGER NOT NULL,
                show_unit_price INTEGER NOT NULL
            );
        """;

        String insertDefaultSettings = """
            INSERT OR IGNORE INTO receipt_settings_v2 (
                id, printer_name, use_selected_printer,
                logo_path, logo_size, show_logo,
                store_name, address, phone, email, website, footer_note,
                paper_inches, font_size, line_spacing, feed_lines,
                show_store_info, show_bill_no, show_datetime, show_unit_price
            ) VALUES (
                1, '', 1,
                '', 95, 1,
                'OCEAN 14 BEACH RESTAURANT',
                'Beach Road, Palangathure, Negombo',
                '0779286549 / 0777472306',
                '',
                '',
                'Thank you for joining with us\nCome Again !!!!!!',
                '3 inch',
                'Normal',
                4,
                3,
                1, 1, 1, 1
            );
        """;

        try (Statement stmt = conn.createStatement()) {
            stmt.execute(createSettingsTable);
            stmt.execute(insertDefaultSettings);
        }
    }

    private static void ensureColumnExists(Connection conn, String tableName, String columnName, String colDef) {
        boolean found = false;
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("PRAGMA table_info(" + tableName + ")")) {
            while (rs.next()) {
                if (columnName.equalsIgnoreCase(rs.getString("name"))) {
                    found = true;
                    break;
                }
            }
        } catch (SQLException ignored) {}

        if (!found) {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + colDef);
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    public static void saveReceiptSettings(Map<String, String> s) throws SQLException {
        try {
            executeSaveSettingsUpdate(s);
        } catch (SQLException ex) {
            // Auto-repair schema if an older receipt_settings_v2 table lacked printer_name
            if (ex.getMessage() != null && ex.getMessage().toLowerCase().contains("no such column")) {
                try (Connection conn = connect(); Statement stmt = conn.createStatement()) {
                    stmt.execute("DROP TABLE IF EXISTS receipt_settings_v2");
                    createAndSeedSettingsTable(conn);
                }
                executeSaveSettingsUpdate(s);
            } else {
                throw ex;
            }
        }
    }

    private static void executeSaveSettingsUpdate(Map<String, String> s) throws SQLException {
        String sql = """
            UPDATE receipt_settings_v2 SET
                printer_name = ?, use_selected_printer = ?,
                logo_path = ?, logo_size = ?, show_logo = ?,
                store_name = ?, address = ?, phone = ?, email = ?, website = ?,
                footer_note = ?, paper_inches = ?, font_size = ?, line_spacing = ?, feed_lines = ?,
                show_store_info = ?, show_bill_no = ?, show_datetime = ?, show_unit_price = ?
            WHERE id = 1
        """;
        try (Connection conn = connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, s.getOrDefault("printer_name", ""));
            pstmt.setInt(2, Integer.parseInt(s.getOrDefault("use_selected_printer", "1")));
            pstmt.setString(3, s.get("logo_path"));
            pstmt.setInt(4, Integer.parseInt(s.get("logo_size")));
            pstmt.setInt(5, Integer.parseInt(s.get("show_logo")));
            pstmt.setString(6, s.get("store_name"));
            pstmt.setString(7, s.get("address"));
            pstmt.setString(8, s.get("phone"));
            pstmt.setString(9, s.get("email"));
            pstmt.setString(10, s.get("website"));
            pstmt.setString(11, s.get("footer_note"));
            pstmt.setString(12, s.get("paper_inches"));
            pstmt.setString(13, s.get("font_size"));
            pstmt.setInt(14, Integer.parseInt(s.get("line_spacing")));
            pstmt.setInt(15, Integer.parseInt(s.get("feed_lines")));
            pstmt.setInt(16, Integer.parseInt(s.get("show_store_info")));
            pstmt.setInt(17, Integer.parseInt(s.get("show_bill_no")));
            pstmt.setInt(18, Integer.parseInt(s.get("show_datetime")));
            pstmt.setInt(19, Integer.parseInt(s.get("show_unit_price")));
            pstmt.executeUpdate();
        }
    }

    public static void savePendingCart(List<Object[]> cartItems) throws SQLException {
        try (Connection conn = connect()) {
            conn.setAutoCommit(false);
            try (Statement clearStmt = conn.createStatement();
                 PreparedStatement pstmt = conn.prepareStatement(
                         "INSERT INTO pending_cart (item_name, qty, unit_price, subtotal) VALUES (?, ?, ?, ?)")) {
                clearStmt.execute("DELETE FROM pending_cart");
                for (Object[] row : cartItems) {
                    pstmt.setString(1, row[0].toString());
                    pstmt.setInt(2, (int) row[1]);
                    pstmt.setDouble(3, (double) row[2]);
                    pstmt.setDouble(4, (double) row[3]);
                    pstmt.addBatch();
                }
                pstmt.executeBatch();
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    public static List<Object[]> loadAndClearPendingCart() {
        List<Object[]> items = new ArrayList<>();
        try (Connection conn = connect();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT item_name, qty, unit_price, subtotal FROM pending_cart ORDER BY id")) {
            while (rs.next()) {
                items.add(new Object[]{
                    rs.getString("item_name"),
                    rs.getInt("qty"),
                    rs.getDouble("unit_price"),
                    rs.getDouble("subtotal")
                });
            }
            if (!items.isEmpty()) {
                stmt.execute("DELETE FROM pending_cart");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return items;
    }

    public static boolean verifyOwnerPassword(String input) {
        String sql = "SELECT password FROM owner_auth WHERE id = 1";
        try (Connection conn = connect();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getString("password").equals(input);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "pos-k.f".equals(input);
    }

    public static void updateOwnerPassword(String newPass) throws SQLException {
        String sql = "UPDATE owner_auth SET password = ? WHERE id = 1";
        try (Connection conn = connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, newPass);
            pstmt.executeUpdate();
        }
    }

    public static Map<String, String> getReceiptSettings() {
        Map<String, String> map = new HashMap<>();
        String sql = "SELECT * FROM receipt_settings_v2 WHERE id = 1";
        try (Connection conn = connect();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) {
                map.put("printer_name", rs.getString("printer_name"));
                map.put("use_selected_printer", String.valueOf(rs.getInt("use_selected_printer")));
                map.put("logo_path", rs.getString("logo_path"));
                map.put("logo_size", String.valueOf(rs.getInt("logo_size")));
                map.put("show_logo", String.valueOf(rs.getInt("show_logo")));
                map.put("store_name", rs.getString("store_name"));
                map.put("address", rs.getString("address"));
                map.put("phone", rs.getString("phone"));
                map.put("email", rs.getString("email"));
                map.put("website", rs.getString("website"));
                map.put("footer_note", rs.getString("footer_note"));
                map.put("paper_inches", rs.getString("paper_inches"));
                map.put("font_size", rs.getString("font_size"));
                map.put("line_spacing", String.valueOf(rs.getInt("line_spacing")));
                map.put("feed_lines", String.valueOf(rs.getInt("feed_lines")));
                map.put("show_store_info", String.valueOf(rs.getInt("show_store_info")));
                map.put("show_bill_no", String.valueOf(rs.getInt("show_bill_no")));
                map.put("show_datetime", String.valueOf(rs.getInt("show_datetime")));
                map.put("show_unit_price", String.valueOf(rs.getInt("show_unit_price")));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return map;
    }

    public static List<String> getCategories() {
        List<String> categories = new ArrayList<>();
        categories.add("All");
        try (Connection conn = connect();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT DISTINCT category FROM items ORDER BY category")) {
            while (rs.next()) {
                categories.add(rs.getString("category"));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return categories;
    }

    public static String getItemCategoryByName(String itemName) {
        String sql = "SELECT category FROM items WHERE name = ? LIMIT 1";
        try (Connection conn = connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, itemName);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getString("category");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "General";
    }

    public static List<Object[]> getAvailableItemsByCategory(String category) {
        List<Object[]> list = new ArrayList<>();
        String sql = category.equals("All")
                ? "SELECT id, category, name, price, stock_qty FROM items WHERE available = 1 ORDER BY name"
                : "SELECT id, category, name, price, stock_qty FROM items WHERE available = 1 AND category = ? ORDER BY name";

        try (Connection conn = connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            if (!category.equals("All")) {
                pstmt.setString(1, category);
            }
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                list.add(new Object[]{
                    rs.getInt("id"),
                    rs.getString("category"),
                    rs.getString("name"),
                    rs.getDouble("price"),
                    rs.getInt("stock_qty")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    public static List<Object[]> getAllItemsForOwner(String categoryFilter, String searchKeyword) {
        List<Object[]> list = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT id, category, name, price, stock_qty, available FROM items WHERE 1=1");
        if (categoryFilter != null && !categoryFilter.equals("All")) {
            sql.append(" AND category = ?");
        }
        if (searchKeyword != null && !searchKeyword.trim().isEmpty()) {
            sql.append(" AND LOWER(name) LIKE ?");
        }
        sql.append(" ORDER BY category, name");

        try (Connection conn = connect(); PreparedStatement pstmt = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            if (categoryFilter != null && !categoryFilter.equals("All")) {
                pstmt.setString(idx++, categoryFilter);
            }
            if (searchKeyword != null && !searchKeyword.trim().isEmpty()) {
                pstmt.setString(idx, "%" + searchKeyword.trim().toLowerCase() + "%");
            }
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                list.add(new Object[]{
                    rs.getInt("id"),
                    rs.getString("category"),
                    rs.getString("name"),
                    rs.getDouble("price"),
                    rs.getInt("stock_qty"),
                    rs.getInt("available") == 1
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    public static void addItem(String category, String name, double price, int stockQty, boolean available) throws SQLException {
        String sql = "INSERT INTO items (category, name, price, stock_qty, available) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, category);
            pstmt.setString(2, name);
            pstmt.setDouble(3, price);
            pstmt.setInt(4, stockQty);
            pstmt.setInt(5, available ? 1 : 0);
            pstmt.executeUpdate();
        }
    }

    public static void updateItem(int id, String category, String name, double price, int stockQty, boolean available) throws SQLException {
        String sql = "UPDATE items SET category = ?, name = ?, price = ?, stock_qty = ?, available = ? WHERE id = ?";
        try (Connection conn = connect(); PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, category);
            pstmt.setString(2, name);
            pstmt.setDouble(3, price);
            pstmt.setInt(4, stockQty);
            pstmt.setInt(5, available ? 1 : 0);
            pstmt.setInt(6, id);
            pstmt.executeUpdate();
        }
    }

    public static void deleteItemById(int id) throws SQLException {
        try (Connection conn = connect();
             PreparedStatement pstmt = conn.prepareStatement("DELETE FROM items WHERE id = ?")) {
            pstmt.setInt(1, id);
            pstmt.executeUpdate();
        }
    }

    public static void saveSaleAndDeductStock(String billNo, List<Object[]> cartItems, double total) {
        String insertSale = "INSERT INTO sales (bill_no, total, created_at) VALUES (?, ?, datetime('now', 'localtime'))";
        String insertSaleItem = "INSERT INTO sale_items (bill_no, category, item_name, qty, unit_price, subtotal, sold_at) VALUES (?, ?, ?, ?, ?, ?, datetime('now', 'localtime'))";
        String deductStock = "UPDATE items SET stock_qty = MAX(0, stock_qty - ?) WHERE name = ?";

        try (Connection conn = connect()) {
            conn.setAutoCommit(false);
            try (PreparedStatement psSale = conn.prepareStatement(insertSale);
                 PreparedStatement psLine = conn.prepareStatement(insertSaleItem);
                 PreparedStatement psStock = conn.prepareStatement(deductStock)) {

                psSale.setString(1, billNo);
                psSale.setDouble(2, total);
                psSale.executeUpdate();

                for (Object[] item : cartItems) {
                    String name = item[0].toString();
                    int qty = (int) item[1];
                    double unit = (double) item[2];
                    double sub = (double) item[3];
                    String category = getItemCategoryByName(name);

                    psLine.setString(1, billNo);
                    psLine.setString(2, category);
                    psLine.setString(3, name);
                    psLine.setInt(4, qty);
                    psLine.setDouble(5, unit);
                    psLine.setDouble(6, sub);
                    psLine.addBatch();

                    psStock.setInt(1, qty);
                    psStock.setString(2, name);
                    psStock.addBatch();
                }
                psLine.executeBatch();
                psStock.executeBatch();
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                ex.printStackTrace();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static List<Object[]> getSalesReport(String periodType, String refDateStr, String categoryFilter, String sortBy) {
        List<Object[]> rows = new ArrayList<>();
        LocalDate refDate;
        try {
            refDate = LocalDate.parse(refDateStr.trim(), DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (Exception e) {
            refDate = LocalDate.now();
        }

        String startDate;
        String endDate;
        if ("Per Week".equals(periodType)) {
            LocalDate startOfWeek = refDate.minusDays(6);
            startDate = startOfWeek.toString() + " 00:00:00";
            endDate = refDate.toString() + " 23:59:59";
        } else if ("Per Month".equals(periodType)) {
            LocalDate firstDay = refDate.withDayOfMonth(1);
            LocalDate lastDay = refDate.withDayOfMonth(refDate.lengthOfMonth());
            startDate = firstDay.toString() + " 00:00:00";
            endDate = lastDay.toString() + " 23:59:59";
        } else {
            startDate = refDate.toString() + " 00:00:00";
            endDate = refDate.toString() + " 23:59:59";
        }

        StringBuilder sql = new StringBuilder("""
            SELECT sold_at, bill_no, category, item_name, qty, unit_price, subtotal
            FROM sale_items
            WHERE sold_at BETWEEN ? AND ?
        """);

        if (categoryFilter != null && !"All".equals(categoryFilter)) {
            sql.append(" AND category = ?");
        }

        if ("Time (Oldest First)".equals(sortBy)) {
            sql.append(" ORDER BY sold_at ASC");
        } else if ("Amount (High to Low)".equals(sortBy)) {
            sql.append(" ORDER BY subtotal DESC");
        } else if ("Amount (Low to High)".equals(sortBy)) {
            sql.append(" ORDER BY subtotal ASC");
        } else if ("Category (A - Z)".equals(sortBy)) {
            sql.append(" ORDER BY category ASC, sold_at DESC");
        } else {
            sql.append(" ORDER BY sold_at DESC");
        }

        try (Connection conn = connect(); PreparedStatement pstmt = conn.prepareStatement(sql.toString())) {
            pstmt.setString(1, startDate);
            pstmt.setString(2, endDate);
            if (categoryFilter != null && !"All".equals(categoryFilter)) {
                pstmt.setString(3, categoryFilter);
            }
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                rows.add(new Object[]{
                    rs.getString("sold_at"),
                    rs.getString("bill_no"),
                    rs.getString("category"),
                    rs.getString("item_name"),
                    rs.getInt("qty"),
                    rs.getDouble("unit_price"),
                    rs.getDouble("subtotal")
                });
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return rows;
    }
}