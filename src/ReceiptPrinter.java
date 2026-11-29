import javax.imageio.ImageIO;
import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.print.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

public class ReceiptPrinter implements Printable {
    private final String billNo;
    private final List<Object[]> cartItems;
    private final double grandTotal;
    private final Map<String, String> cfg;

    public ReceiptPrinter(String billNo, List<Object[]> cartItems, double grandTotal, Map<String, String> cfg) {
        this.billNo = billNo;
        this.cartItems = cartItems;
        this.grandTotal = grandTotal;
        this.cfg = cfg;
    }

    public static List<String> getAvailablePrinters() {
        List<String> names = new ArrayList<>();
        PrintService[] services = PrintServiceLookup.lookupPrintServices(null, null);
        for (PrintService ps : services) {
            names.add(ps.getName());
        }
        return names;
    }

    public static PrintService findPrintServiceByName(String targetName) {
        if (targetName == null || targetName.trim().isEmpty()) return null;
        PrintService[] services = PrintServiceLookup.lookupPrintServices(null, null);
        for (PrintService ps : services) {
            if (ps.getName().equalsIgnoreCase(targetName.trim())) {
                return ps;
            }
        }
        return null;
    }

    public static double getPaperWidthPoints(String inchesStr) {
        if ("2 inch".equals(inchesStr)) return 144.0;
        if ("4 inch".equals(inchesStr)) return 288.0;
        return 216.0;
    }

    public static void printReceipt(String billNo, List<Object[]> cartItems, double grandTotal) {
        Map<String, String> cfg = DatabaseHelper.getReceiptSettings();
        PrinterJob job = PrinterJob.getPrinterJob();

        boolean useSelected = "1".equals(cfg.getOrDefault("use_selected_printer", "1"));
        String selectedPrinter = cfg.getOrDefault("printer_name", "");
        if (useSelected && !selectedPrinter.isEmpty()) {
            PrintService matchedService = findPrintServiceByName(selectedPrinter);
            if (matchedService != null) {
                try {
                    job.setPrintService(matchedService);
                } catch (PrinterException e) {
                    e.printStackTrace();
                }
            }
        }

        PageFormat pf = job.defaultPage();
        Paper paper = new Paper();

        double width = getPaperWidthPoints(cfg.getOrDefault("paper_inches", "3 inch"));
        double height = 1600;
        paper.setSize(width, height);
        paper.setImageableArea(6, 6, width - 12, height - 12);
        pf.setPaper(paper);

        job.setPrintable(new ReceiptPrinter(billNo, cartItems, grandTotal, cfg), pf);
        try {
            job.print();
        } catch (PrinterException e) {
            e.printStackTrace();
        }
    }

    /**
     * Prints or exports a Sales Report (A4 / Standard Page) to the selected Printer or Microsoft Print to PDF.
     */
    public static void printSalesReport(String periodTitle, String categoryFilter, String sortLabel,
                                        List<Object[]> reportRows, double totalRevenue, int totalQty,
                                        String targetPrinterName) {
        PrinterJob job = PrinterJob.getPrinterJob();
        if (targetPrinterName != null && !targetPrinterName.isEmpty()) {
            PrintService ps = findPrintServiceByName(targetPrinterName);
            if (ps != null) {
                try {
                    job.setPrintService(ps);
                } catch (PrinterException e) {
                    e.printStackTrace();
                }
            }
        }

        Map<String, String> cfg = DatabaseHelper.getReceiptSettings();
        String storeTitle = cfg.getOrDefault("store_name", "QUICK POS SYSTEM");

        job.setPrintable((graphics, pageFormat, pageIndex) -> {
            int rowsPerPage = 32;
            int totalPages = Math.max(1, (int) Math.ceil((double) reportRows.size() / rowsPerPage));
            if (pageIndex >= totalPages) return Printable.NO_SUCH_PAGE;

            Graphics2D g2d = (Graphics2D) graphics;
            g2d.translate(pageFormat.getImageableX(), pageFormat.getImageableY());
            int w = (int) pageFormat.getImageableWidth();
            int y = 24;

            g2d.setColor(Color.BLACK);
            g2d.setFont(new Font("SansSerif", Font.BOLD, 15));
            g2d.drawString(storeTitle + " - SALES REPORT", 10, y);
            y += 18;

            g2d.setFont(new Font("SansSerif", Font.PLAIN, 10));
            String meta = "Period: " + periodTitle + "   |   Category: " + categoryFilter + "   |   Sort: " + sortLabel;
            g2d.drawString(meta, 10, y);
            y += 14;
            g2d.drawString("Generated: " + new SimpleDateFormat("yyyy-MM-dd hh:mm:ss a").format(new Date())
                    + "   |   Page " + (pageIndex + 1) + " of " + totalPages, 10, y);
            y += 12;

            g2d.drawLine(10, y, w - 10, y);
            y += 16;

            // Table Header
            g2d.setFont(new Font("SansSerif", Font.BOLD, 9));
            g2d.drawString("Date / Time", 10, y);
            g2d.drawString("Bill No", 125, y);
            g2d.drawString("Category", 190, y);
            g2d.drawString("Item Name", 285, y);
            g2d.drawString("Qty", w - 115, y);
            g2d.drawString("Subtotal (LKR)", w - 80, y);
            y += 6;
            g2d.drawLine(10, y, w - 10, y);
            y += 14;

            // Rows for this page
            g2d.setFont(new Font("SansSerif", Font.PLAIN, 9));
            int start = pageIndex * rowsPerPage;
            int end = Math.min(start + rowsPerPage, reportRows.size());
            for (int i = start; i < end; i++) {
                Object[] r = reportRows.get(i);
                String timeStr = r[0].toString();
                String bill = r[1].toString();
                String cat = r[2].toString();
                String item = r[3].toString();
                if (cat.length() > 15) cat = cat.substring(0, 15);
                if (item.length() > 26) item = item.substring(0, 26);

                g2d.drawString(timeStr, 10, y);
                g2d.drawString(bill, 125, y);
                g2d.drawString(cat, 190, y);
                g2d.drawString(item, 285, y);
                g2d.drawString(r[4].toString(), w - 110, y);
                g2d.drawString(String.format("%.2f", (double) r[6]), w - 75, y);
                y += 16;
            }

            if (pageIndex == totalPages - 1) {
                y += 6;
                g2d.drawLine(10, y, w - 10, y);
                y += 18;
                g2d.setFont(new Font("SansSerif", Font.BOLD, 11));
                g2d.drawString("Total Items Sold: " + totalQty + "      |      Total Sales Revenue: LKR "
                        + String.format("%.2f", totalRevenue), 10, y);
            }

            return Printable.PAGE_EXISTS;
        });

        try {
            job.print();
        } catch (PrinterException e) {
            e.printStackTrace();
        }
    }

    @Override
    public int print(Graphics graphics, PageFormat pageFormat, int pageIndex) {
        if (pageIndex > 0) return NO_SUCH_PAGE;

        Graphics2D g2d = (Graphics2D) graphics;
        g2d.translate(pageFormat.getImageableX(), pageFormat.getImageableY());
        int printableWidth = (int) pageFormat.getImageableWidth();

        renderReceipt(g2d, printableWidth, billNo, cartItems, grandTotal, cfg);
        return PAGE_EXISTS;
    }

    public static int renderReceipt(Graphics2D g2d, int areaWidth, String billNo,
                                    List<Object[]> cartItems, double grandTotal,
                                    Map<String, String> cfg) {
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2d.setColor(Color.BLACK);

        String inches = cfg.getOrDefault("paper_inches", "3 inch");
        boolean is2Inch = "2 inch".equals(inches);
        boolean is4Inch = "4 inch".equals(inches);

        String fontChoice = cfg.getOrDefault("font_size", "Normal");
        int baseFontSize = fontChoice.equals("Small") ? 8 : (fontChoice.equals("Large") ? 11 : 9);
        if (is2Inch && baseFontSize > 8) baseFontSize -= 1;
        if (is4Inch) baseFontSize += 1;

        int extraSpacing = Integer.parseInt(cfg.getOrDefault("line_spacing", "4"));
        int lineStep = baseFontSize + extraSpacing;
        int marginX = 4;
        int usableWidth = areaWidth - (marginX * 2);

        int y = 10;

        if ("1".equals(cfg.get("show_logo"))) {
            String logoPath = cfg.getOrDefault("logo_path", "").trim();
            if (!logoPath.isEmpty()) {
                File imgFile = new File(logoPath);
                if (imgFile.exists()) {
                    try {
                        BufferedImage logoImg = ImageIO.read(imgFile);
                        if (logoImg != null) {
                            int targetSize = Integer.parseInt(cfg.getOrDefault("logo_size", "95"));
                            targetSize = Math.min(targetSize, usableWidth - 10);
                            double ratio = (double) logoImg.getHeight() / logoImg.getWidth();
                            int drawW = targetSize;
                            int drawH = (int) Math.round(targetSize * ratio);
                            int drawX = (areaWidth - drawW) / 2;

                            g2d.drawImage(logoImg, drawX, y, drawW, drawH, null);
                            y += drawH + lineStep;
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        if ("1".equals(cfg.get("show_store_info"))) {
            String storeName = cfg.getOrDefault("store_name", "").trim();
            if (!storeName.isEmpty()) {
                g2d.setFont(new Font("SansSerif", Font.BOLD, baseFontSize + 2));
                drawCenteredWrapped(g2d, storeName, areaWidth, usableWidth, y, lineStep + 2);
                y += getWrappedHeight(g2d, storeName, usableWidth, lineStep + 2) + 2;
            }

            g2d.setFont(new Font("SansSerif", Font.PLAIN, baseFontSize));
            String[] infoLines = {
                cfg.getOrDefault("address", "").trim(),
                cfg.getOrDefault("phone", "").trim(),
                cfg.getOrDefault("email", "").trim(),
                cfg.getOrDefault("website", "").trim()
            };
            for (String line : infoLines) {
                if (!line.isEmpty()) {
                    drawCenteredWrapped(g2d, line, areaWidth, usableWidth, y, lineStep);
                    y += getWrappedHeight(g2d, line, usableWidth, lineStep);
                }
            }
            y += 3;
        }

        drawDashedLine(g2d, marginX, areaWidth - marginX, y);
        y += lineStep;

        g2d.setFont(new Font("SansSerif", Font.PLAIN, baseFontSize));
        if ("1".equals(cfg.get("show_bill_no"))) {
            g2d.drawString("Invoice: " + billNo, marginX, y);
            y += lineStep;
        }
        if ("1".equals(cfg.get("show_datetime"))) {
            String dateStr = new SimpleDateFormat("MM/dd/yyyy hh:mm a").format(new Date());
            g2d.drawString("Time: " + dateStr, marginX, y);
            y += lineStep;
        }

        boolean showUnit = "1".equals(cfg.get("show_unit_price")) && !is2Inch;
        g2d.setFont(new Font("SansSerif", Font.BOLD, baseFontSize));
        FontMetrics fmBold = g2d.getFontMetrics();

        int colAmtRight = areaWidth - marginX;
        int colPriceRight = colAmtRight - (is4Inch ? 68 : 54);
        int colQtyRight = showUnit ? (colPriceRight - (is4Inch ? 62 : 48)) : (colAmtRight - (is2Inch ? 48 : 60));
        int itemColMaxW = colQtyRight - marginX - 18;

        g2d.drawString("Item", marginX, y);
        drawRightAligned(g2d, fmBold, "Qty", colQtyRight, y);
        if (showUnit) {
            drawRightAligned(g2d, fmBold, "Price", colPriceRight, y);
        }
        drawRightAligned(g2d, fmBold, "Amt", colAmtRight, y);

        y += 4;
        drawDashedLine(g2d, marginX, areaWidth - marginX, y);
        y += lineStep;

        g2d.setFont(new Font("SansSerif", Font.PLAIN, baseFontSize));
        FontMetrics fmPlain = g2d.getFontMetrics();

        int totalItemsCount = cartItems.size();
        int totalQtyCount = 0;

        for (Object[] item : cartItems) {
            String name = item[0].toString();
            int qty = (int) item[1];
            double unit = (double) item[2];
            double sub = (double) item[3];
            totalQtyCount += qty;

            List<String> nameLines = wrapText(name, fmPlain, itemColMaxW);
            g2d.drawString(nameLines.get(0), marginX, y);
            drawRightAligned(g2d, fmPlain, String.valueOf(qty), colQtyRight, y);
            if (showUnit) {
                drawRightAligned(g2d, fmPlain, String.format("%.2f", unit), colPriceRight, y);
            }
            drawRightAligned(g2d, fmPlain, String.format("%.2f", sub), colAmtRight, y);
            y += lineStep;

            for (int k = 1; k < nameLines.size(); k++) {
                g2d.drawString(nameLines.get(k), marginX, y);
                y += lineStep;
            }
        }

        drawDashedLine(g2d, marginX, areaWidth - marginX, y - (lineStep / 2));
        y += lineStep - 2;

        g2d.setFont(new Font("SansSerif", Font.PLAIN, baseFontSize));
        g2d.drawString("Items: " + totalItemsCount, marginX, y);
        y += lineStep;
        g2d.drawString("Qty:   " + totalQtyCount, marginX, y);
        y += 4;

        drawDashedLine(g2d, marginX, areaWidth - marginX, y);
        y += lineStep + 4;

        g2d.setFont(new Font("SansSerif", Font.BOLD, baseFontSize + 4));
        FontMetrics fmTotal = g2d.getFontMetrics();
        g2d.drawString("Total:", marginX + 10, y);
        drawRightAligned(g2d, fmTotal, String.format("LKR %.2f", grandTotal), colAmtRight, y);
        y += 8;

        drawDashedLine(g2d, marginX, areaWidth - marginX, y);
        y += lineStep + 4;

        String footer = cfg.getOrDefault("footer_note", "").trim();
        if (!footer.isEmpty()) {
            g2d.setFont(new Font("SansSerif", Font.BOLD, baseFontSize));
            for (String rawLine : footer.split("\\R")) {
                if (!rawLine.trim().isEmpty()) {
                    drawCenteredWrapped(g2d, rawLine.trim(), areaWidth, usableWidth, y, lineStep);
                    y += getWrappedHeight(g2d, rawLine.trim(), usableWidth, lineStep);
                }
            }
        }

        int feed = Integer.parseInt(cfg.getOrDefault("feed_lines", "3"));
        y += feed * lineStep;

        return y + 10;
    }

    private static void drawDashedLine(Graphics2D g2d, int x1, int x2, int y) {
        Stroke oldStroke = g2d.getStroke();
        g2d.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0, new float[]{3f, 2f}, 0));
        g2d.drawLine(x1, y, x2, y);
        g2d.setStroke(oldStroke);
    }

    private static void drawRightAligned(Graphics2D g2d, FontMetrics fm, String text, int rightX, int y) {
        int x = rightX - fm.stringWidth(text);
        g2d.drawString(text, x, y);
    }

    private static void drawCenteredWrapped(Graphics2D g2d, String text, int areaWidth, int maxW, int startY, int step) {
        FontMetrics fm = g2d.getFontMetrics();
        int y = startY;
        for (String line : wrapText(text, fm, maxW)) {
            int x = Math.max(2, (areaWidth - fm.stringWidth(line)) / 2);
            g2d.drawString(line, x, y);
            y += step;
        }
    }

    private static int getWrappedHeight(Graphics2D g2d, String text, int maxW, int step) {
        return wrapText(text, g2d.getFontMetrics(), maxW).size() * step;
    }

    private static List<String> wrapText(String text, FontMetrics fm, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (maxWidth <= 20) {
            lines.add(text);
            return lines;
        }
        String[] words = text.split("\\s+");
        StringBuilder current = new StringBuilder();
        for (String w : words) {
            String test = current.length() == 0 ? w : current + " " + w;
            if (fm.stringWidth(test) <= maxWidth) {
                current = new StringBuilder(test);
            } else {
                if (current.length() > 0) lines.add(current.toString());
                current = new StringBuilder(w);
            }
        }
        if (current.length() > 0) lines.add(current.toString());
        if (lines.isEmpty()) lines.add("");
        return lines;
    }
}