import javax.swing.*;
import java.io.*;
import java.sql.*;

public class CsvManager {

    public static void exportItemsToCSV(JFrame parent) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Save Items CSV");
        fileChooser.setSelectedFile(new File("menu_items.csv"));

        if (fileChooser.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            try (PrintWriter writer = new PrintWriter(new FileWriter(file));
                 Connection conn = DatabaseHelper.connect();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT category, name, price FROM items ORDER BY category, name")) {

                writer.println("Category,ItemName,Price");
                while (rs.next()) {
                    String cat = escapeCsv(rs.getString("category"));
                    String name = escapeCsv(rs.getString("name"));
                    double price = rs.getDouble("price");
                    writer.printf("%s,%s,%.2f%n", cat, name, price);
                }
                JOptionPane.showMessageDialog(parent, "CSV Export à·ƒà·à¶»à·Šà¶®à¶šà¶ºà·’!");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(parent, "Export Error: " + ex.getMessage());
            }
        }
    }

    public static void importItemsFromCSV(JFrame parent, Runnable onComplete) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select CSV File to Import");

        if (fileChooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            String sql = "INSERT OR REPLACE INTO items (category, name, price) VALUES (?, ?, ?)";
            int count = 0;

            try (BufferedReader br = new BufferedReader(new FileReader(file));
                 Connection conn = DatabaseHelper.connect();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {

                conn.setAutoCommit(false);
                String line;
                boolean isHeader = true;

                while ((line = br.readLine()) != null) {
                    if (isHeader) {
                        isHeader = false;
                        if (line.toLowerCase().startsWith("category")) continue;
                    }
                    String[] parts = line.split(",");
                    if (parts.length >= 3) {
                        String category = parts[0].trim();
                        String name = parts[1].trim();
                        double price = Double.parseDouble(parts[2].trim());

                        pstmt.setString(1, category);
                        pstmt.setString(2, name);
                        pstmt.setDouble(3, price);
                        pstmt.addBatch();
                        count++;
                    }
                }
                pstmt.executeBatch();
                conn.commit();
                JOptionPane.showMessageDialog(parent, "Items " + count + " has been imported successfully!");
                onComplete.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(parent, "Import Error: " + ex.getMessage());
            }
        }
    }

    private static String escapeCsv(String val) {
        if (val.contains(",")) {
            return "\"" + val + "\"";
        }
        return val;
    }
}