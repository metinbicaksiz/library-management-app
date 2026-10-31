import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ExcelHandler {

    /**
     * Export all books from database to Excel file
     */
    public static int exportBooks(File file) throws Exception {
        int count = 0;

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Books");

            // Create header style
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setBorderBottom(BorderStyle.THIN);
            headerStyle.setBorderTop(BorderStyle.THIN);
            headerStyle.setBorderLeft(BorderStyle.THIN);
            headerStyle.setBorderRight(BorderStyle.THIN);

            // Create data cell style
            CellStyle dataStyle = workbook.createCellStyle();
            dataStyle.setBorderBottom(BorderStyle.THIN);
            dataStyle.setBorderTop(BorderStyle.THIN);
            dataStyle.setBorderLeft(BorderStyle.THIN);
            dataStyle.setBorderRight(BorderStyle.THIN);

            // Header row
            Row headerRow = sheet.createRow(0);
            String[] headers = {"ID", "Book Code", "Title", "Author", "ISBN",
                    "Category", "Quantity", "Available"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Data rows
            String sql = "SELECT * FROM books ORDER BY id";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(sql)) {

                int rowNum = 1;
                while (rs.next()) {
                    Row row = sheet.createRow(rowNum++);

                    createCell(row, 0, rs.getInt("id"), dataStyle);
                    createCell(row, 1, rs.getString("book_code"), dataStyle);
                    createCell(row, 2, rs.getString("title"), dataStyle);
                    createCell(row, 3, rs.getString("author"), dataStyle);
                    createCell(row, 4, rs.getString("isbn"), dataStyle);
                    createCell(row, 5, rs.getString("category"), dataStyle);
                    createCell(row, 6, rs.getInt("quantity"), dataStyle);
                    createCell(row, 7, rs.getInt("available"), dataStyle);

                    count++;
                }
            }

            // Auto-size columns
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            // Freeze header row
            sheet.createFreezePane(0, 1);

            // Write to file
            try (FileOutputStream fos = new FileOutputStream(file)) {
                workbook.write(fos);
            }
        }

        return count;
    }

    /**
     * Import books from Excel file
     * Returns ImportResult with success/failure counts and error messages
     */
    public static ImportResult importBooks(File file) throws Exception {
        ImportResult result = new ImportResult();

        try (Workbook workbook = openWorkbook(file)) {

            Sheet sheet = workbook.getSheetAt(0);

            // Skip header row, start from row 1
            int firstRow = sheet.getFirstRowNum() + 1;
            int lastRow = sheet.getLastRowNum();

            String insertSql = "INSERT INTO books (book_code, title, author, isbn, category, quantity, available) VALUES (?,?,?,?,?,?,?)";
            String updateSql = "UPDATE books SET title=?, author=?, isbn=?, category=?, quantity=?, available=available+(?-quantity) WHERE book_code=?";
            String checkSql = "SELECT id FROM books WHERE book_code=?";

            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement insertStmt = conn.prepareStatement(insertSql);
                 PreparedStatement updateStmt = conn.prepareStatement(updateSql);
                 PreparedStatement checkStmt = conn.prepareStatement(checkSql)) {

                conn.setAutoCommit(false);

                for (int i = firstRow; i <= lastRow; i++) {
                    Row row = sheet.getRow(i);
                    if (row == null || isRowEmpty(row)) continue;

                    try {
                        // Read columns: Book Code, Title, Author, ISBN, Category, Quantity
                        // (ID and Available are auto-managed)
                        String bookCode = getCellString(row, 1);
                        String title = getCellString(row, 2);
                        String author = getCellString(row, 3);
                        String isbn = getCellString(row, 4);
                        String category = getCellString(row, 5);
                        int quantity = (int) getCellNumeric(row, 6);

                        // Validation
                        if (title.isEmpty() || author.isEmpty()) {
                            result.errors.add("Row " + (i + 1) + ": Title and Author are required");
                            result.failed++;
                            continue;
                        }

                        if (quantity < 1) quantity = 1;

                        // Generate book code if missing
                        if (bookCode.isEmpty()) {
                            bookCode = "GSS-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
                        }

                        // Check if book exists (by book_code)
                        checkStmt.setString(1, bookCode);
                        ResultSet rs = checkStmt.executeQuery();
                        boolean exists = rs.next();
                        rs.close();

                        if (exists) {
                            // Update existing book
                            updateStmt.setString(1, title);
                            updateStmt.setString(2, author);
                            updateStmt.setString(3, isbn);
                            updateStmt.setString(4, category);
                            updateStmt.setInt(5, quantity);
                            updateStmt.setInt(6, quantity);
                            updateStmt.setString(7, bookCode);
                            updateStmt.executeUpdate();
                            result.updated++;
                        } else {
                            // Insert new book
                            insertStmt.setString(1, bookCode);
                            insertStmt.setString(2, title);
                            insertStmt.setString(3, author);
                            insertStmt.setString(4, isbn);
                            insertStmt.setString(5, category);
                            insertStmt.setInt(6, quantity);
                            insertStmt.setInt(7, quantity);
                            insertStmt.executeUpdate();
                            result.added++;
                        }

                    } catch (Exception e) {
                        result.errors.add("Row " + (i + 1) + ": " + e.getMessage());
                        result.failed++;
                    }
                }

                conn.commit();
            }
        }

        return result;
    }

    /**
     * Generate an Excel template for users to fill in
     */
    public static void generateTemplate(File file) throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Books Template");

            // Header style
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);

            // Instructions style
            CellStyle instructStyle = workbook.createCellStyle();
            Font instructFont = workbook.createFont();
            instructFont.setItalic(true);
            instructFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
            instructStyle.setFont(instructFont);

            // Header row
            Row headerRow = sheet.createRow(0);
            String[] headers = {"ID", "Book Code", "Title", "Author", "ISBN",
                    "Category", "Quantity", "Available"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Sample data rows
            Object[][] samples = {
                    {"", "", "The Great Gatsby", "F. Scott Fitzgerald", "9780743273565", "Classic", 3, 3},
                    {"", "", "1984", "George Orwell", "9780451524935", "Dystopian", 5, 5},
                    {"", "GSS-CUSTOM01", "Custom Book Example", "Author Name", "1234567890", "Fiction", 2, 2}
            };

            for (int i = 0; i < samples.length; i++) {
                Row row = sheet.createRow(i + 1);
                for (int j = 0; j < samples[i].length; j++) {
                    Cell cell = row.createCell(j);
                    Object val = samples[i][j];
                    if (val instanceof String) cell.setCellValue((String) val);
                    else if (val instanceof Integer) cell.setCellValue((Integer) val);
                }
            }

            // Add instructions
            Row instructRow = sheet.createRow(samples.length + 3);
            Cell instructCell = instructRow.createCell(0);
            instructCell.setCellValue("INSTRUCTIONS:");
            instructCell.setCellStyle(instructStyle);

            String[] instructions = {
                    "• Required: Title, Author, Quantity",
                    "• Optional: ISBN, Category, Book Code (auto-generated if blank)",
                    "• ID and Available columns are managed automatically",
                    "• If Book Code matches an existing book, it will be UPDATED",
                    "• If Book Code is new or blank, a new book will be ADDED",
                    "• Delete the sample rows before importing your own data"
            };

            for (int i = 0; i < instructions.length; i++) {
                Row r = sheet.createRow(samples.length + 4 + i);
                Cell c = r.createCell(0);
                c.setCellValue(instructions[i]);
                c.setCellStyle(instructStyle);
            }

            // Auto-size columns
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            sheet.createFreezePane(0, 1);

            try (FileOutputStream fos = new FileOutputStream(file)) {
                workbook.write(fos);
            }
        }
    }

    /**
     * Export all members from database to Excel file
     */
    public static int exportMembers(File file) throws Exception {
        int count = 0;

        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Members");

            // Create header style
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setBorderBottom(BorderStyle.THIN);
            headerStyle.setBorderTop(BorderStyle.THIN);
            headerStyle.setBorderLeft(BorderStyle.THIN);
            headerStyle.setBorderRight(BorderStyle.THIN);

            // Create data cell style
            CellStyle dataStyle = workbook.createCellStyle();
            dataStyle.setBorderBottom(BorderStyle.THIN);
            dataStyle.setBorderTop(BorderStyle.THIN);
            dataStyle.setBorderLeft(BorderStyle.THIN);
            dataStyle.setBorderRight(BorderStyle.THIN);

            // Header row
            Row headerRow = sheet.createRow(0);
            String[] headers = {"ID", "Name", "Email", "Phone", "Address", "Join Date"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Data rows
            String sql = "SELECT * FROM members ORDER BY id";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery(sql)) {

                int rowNum = 1;
                while (rs.next()) {
                    Row row = sheet.createRow(rowNum++);

                    createCell(row, 0, rs.getInt("id"), dataStyle);
                    createCell(row, 1, rs.getString("name"), dataStyle);
                    createCell(row, 2, rs.getString("email"), dataStyle);
                    createCell(row, 3, rs.getString("phone"), dataStyle);
                    createCell(row, 4, rs.getString("address"), dataStyle);
                    createCell(row, 5, rs.getString("join_date"), dataStyle);

                    count++;
                }
            }

            // Auto-size columns
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            // Freeze header row
            sheet.createFreezePane(0, 1);

            // Write to file
            try (FileOutputStream fos = new FileOutputStream(file)) {
                workbook.write(fos);
            }
        }

        return count;
    }

    /**
     * Import members from Excel file
     * Returns ImportResult with success/failure counts and error messages
     */
    public static ImportResult importMembers(File file) throws Exception {
        ImportResult result = new ImportResult();

        try (Workbook workbook = openWorkbook(file)) {

            Sheet sheet = workbook.getSheetAt(0);

            // Skip header row, start from row 1
            int firstRow = sheet.getFirstRowNum() + 1;
            int lastRow = sheet.getLastRowNum();

            String insertSql = "INSERT INTO members (name, email, phone, address, join_date) VALUES (?,?,?,?,?)";
            String updateByIdSql = "UPDATE members SET name=?, email=?, phone=?, address=?, join_date=? WHERE id=?";
            String updateByEmailSql = "UPDATE members SET name=?, phone=?, address=?, join_date=? WHERE email=?";
            String checkIdSql = "SELECT id FROM members WHERE id=?";
            String checkEmailSql = "SELECT id FROM members WHERE email=?";

            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement insertStmt = conn.prepareStatement(insertSql);
                 PreparedStatement updateByIdStmt = conn.prepareStatement(updateByIdSql);
                 PreparedStatement updateByEmailStmt = conn.prepareStatement(updateByEmailSql);
                 PreparedStatement checkIdStmt = conn.prepareStatement(checkIdSql);
                 PreparedStatement checkEmailStmt = conn.prepareStatement(checkEmailSql)) {

                conn.setAutoCommit(false);

                for (int i = firstRow; i <= lastRow; i++) {
                    Row row = sheet.getRow(i);
                    if (row == null || isRowEmpty(row)) continue;

                    try {
                        // Read columns: ID, Name, Email, Phone, Address, Join Date
                        String idStr = getCellString(row, 0);
                        String name = getCellString(row, 1);
                        String email = getCellString(row, 2);
                        String phone = getCellString(row, 3);
                        String address = getCellString(row, 4);
                        String joinDate = getCellString(row, 5);

                        // Validation
                        if (name.isEmpty()) {
                            result.errors.add("Row " + (i + 1) + ": Name is required");
                            result.failed++;
                            continue;
                        }

                        // Determine default join date if not specified
                        if (joinDate.isEmpty()) {
                            joinDate = LocalDate.now().toString();
                        }

                        // Convert ID to integer if present
                        int id = -1;
                        if (!idStr.isEmpty()) {
                            try {
                                id = (int) Double.parseDouble(idStr);
                            } catch (NumberFormatException e) {
                                // Ignore or handle
                            }
                        }

                        // Check existence by ID first
                        boolean existsById = false;
                        if (id > 0) {
                            checkIdStmt.setInt(1, id);
                            try (ResultSet rs = checkIdStmt.executeQuery()) {
                                existsById = rs.next();
                            }
                        }

                        // Check existence by Email
                        boolean existsByEmail = false;
                        int emailId = -1;
                        if (!email.isEmpty()) {
                            checkEmailStmt.setString(1, email);
                            try (ResultSet rs = checkEmailStmt.executeQuery()) {
                                if (rs.next()) {
                                    existsByEmail = true;
                                    emailId = rs.getInt("id");
                                }
                            }
                        }

                        // Resolve whether to insert or update
                        if (existsById) {
                            // Update existing member by ID
                            updateByIdStmt.setString(1, name);
                            updateByIdStmt.setString(2, email.isEmpty() ? null : email);
                            updateByIdStmt.setString(3, phone.isEmpty() ? null : phone);
                            updateByIdStmt.setString(4, address.isEmpty() ? null : address);
                            updateByIdStmt.setString(5, joinDate);
                            updateByIdStmt.setInt(6, id);
                            updateByIdStmt.executeUpdate();
                            result.updated++;
                        } else if (existsByEmail) {
                            // Update existing member by Email
                            updateByEmailStmt.setString(1, name);
                            updateByEmailStmt.setString(2, phone.isEmpty() ? null : phone);
                            updateByEmailStmt.setString(3, address.isEmpty() ? null : address);
                            updateByEmailStmt.setString(4, joinDate);
                            updateByEmailStmt.setString(5, email);
                            updateByEmailStmt.executeUpdate();
                            result.updated++;
                        } else {
                            // Insert new member
                            insertStmt.setString(1, name);
                            insertStmt.setString(2, email.isEmpty() ? null : email);
                            insertStmt.setString(3, phone.isEmpty() ? null : phone);
                            insertStmt.setString(4, address.isEmpty() ? null : address);
                            insertStmt.setString(5, joinDate);
                            insertStmt.executeUpdate();
                            result.added++;
                        }

                    } catch (Exception e) {
                        result.errors.add("Row " + (i + 1) + ": " + e.getMessage());
                        result.failed++;
                    }
                }

                conn.commit();
            }
        }

        return result;
    }

    /**
     * Generate an Excel template for importing members
     */
    public static void generateMemberTemplate(File file) throws Exception {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Members Template");

            // Header style
            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);

            // Instructions style
            CellStyle instructStyle = workbook.createCellStyle();
            Font instructFont = workbook.createFont();
            instructFont.setItalic(true);
            instructFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
            instructStyle.setFont(instructFont);

            // Header row
            Row headerRow = sheet.createRow(0);
            String[] headers = {"ID", "Name", "Email", "Phone", "Address", "Join Date"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // Sample data rows
            Object[][] samples = {
                    {"", "John Doe", "john.doe@example.com", "555-0199", "123 Main St, New York", "2026-06-01"},
                    {"", "Jane Smith", "jane.smith@example.com", "555-0144", "456 Elm St, Boston", ""},
                    {1, "Existing Member Update", "update.me@example.com", "555-0100", "Updated Address", "2026-05-15"}
            };

            for (int i = 0; i < samples.length; i++) {
                Row row = sheet.createRow(i + 1);
                for (int j = 0; j < samples[i].length; j++) {
                    Cell cell = row.createCell(j);
                    Object val = samples[i][j];
                    if (val instanceof String) cell.setCellValue((String) val);
                    else if (val instanceof Integer) cell.setCellValue((Integer) val);
                }
            }

            // Add instructions
            Row instructRow = sheet.createRow(samples.length + 3);
            Cell instructCell = instructRow.createCell(0);
            instructCell.setCellValue("INSTRUCTIONS:");
            instructCell.setCellStyle(instructStyle);

            String[] instructions = {
                    "• Required: Name",
                    "• Optional: Email, Phone, Address, Join Date",
                    "• Email must be unique if provided (sqlite constraint)",
                    "• ID column is managed automatically; leave blank for new members",
                    "• If ID matches an existing member, they will be UPDATED",
                    "• If ID is blank but Email matches an existing member, they will be UPDATED",
                    "• If Join Date is blank, it defaults to today's date (format: YYYY-MM-DD)",
                    "• Delete the sample rows before importing your own data"
            };

            for (int i = 0; i < instructions.length; i++) {
                Row r = sheet.createRow(samples.length + 4 + i);
                Cell c = r.createCell(0);
                c.setCellValue(instructions[i]);
                c.setCellStyle(instructStyle);
            }

            // Auto-size columns
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            sheet.createFreezePane(0, 1);

            try (FileOutputStream fos = new FileOutputStream(file)) {
                workbook.write(fos);
            }
        }
    }

    // ============ HELPER METHODS ============

    /**
     * Open an .xlsx or .xls file for reading.
     * Picks the reader from the file's signature directly instead of relying on
     * WorkbookFactory's service lookup, and explains clearly when the file isn't Excel.
     */
    private static Workbook openWorkbook(File file) throws Exception {
        String name = "\"" + file.getName() + "\"";

        if (file.getName().startsWith("~$")) {
            throw new IOException(name + " is a temporary lock file Excel creates while a workbook is open.\n"
                    + "Select the real file (the one without \"~$\" in its name).");
        }
        if (file.length() == 0) {
            throw new IOException(name + " is empty (0 bytes). Save it again from Excel and retry.");
        }

        FileMagic magic;
        try (InputStream in = FileMagic.prepareToCheckMagic(new FileInputStream(file))) {
            magic = FileMagic.valueOf(in);
        }

        switch (magic) {
            case OOXML:
                try (InputStream in = new FileInputStream(file)) {
                    return new XSSFWorkbook(in);
                }
            case OLE2:
                try (InputStream in = new FileInputStream(file)) {
                    return new HSSFWorkbook(in);
                } catch (EncryptedDocumentException | IllegalArgumentException e) {
                    // A password-protected .xlsx is also stored as an OLE2 container
                    throw new IOException(name + " is password-protected or encrypted.\n"
                            + "Remove the protection in Excel, save it again and retry.", e);
                }
            default:
                throw new IOException(name + " is not an Excel workbook (detected format: " + magic + ").\n"
                        + "Open it in Excel and use File > Save As > \"Excel Workbook (*.xlsx)\".");
        }
    }

    private static void createCell(Row row, int col, Object value, CellStyle style) {
        Cell cell = row.createCell(col);
        if (value == null) {
            cell.setCellValue("");
        } else if (value instanceof Number) {
            cell.setCellValue(((Number) value).doubleValue());
        } else {
            cell.setCellValue(value.toString());
        }
        cell.setCellStyle(style);
    }

    private static String getCellString(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell == null) return "";

        switch (cell.getCellType()) {
            case STRING: return cell.getStringCellValue().trim();
            case NUMERIC: return String.valueOf((long) cell.getNumericCellValue());
            case BOOLEAN: return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                try { return cell.getStringCellValue(); }
                catch (Exception e) { return String.valueOf(cell.getNumericCellValue()); }
            default: return "";
        }
    }

    private static double getCellNumeric(Row row, int col) {
        Cell cell = row.getCell(col);
        if (cell == null) return 0;

        try {
            switch (cell.getCellType()) {
                case NUMERIC: return cell.getNumericCellValue();
                case STRING:
                    String s = cell.getStringCellValue().trim();
                    return s.isEmpty() ? 0 : Double.parseDouble(s);
                default: return 0;
            }
        } catch (Exception e) {
            return 0;
        }
    }

    private static boolean isRowEmpty(Row row) {
        for (int c = row.getFirstCellNum(); c < row.getLastCellNum(); c++) {
            Cell cell = row.getCell(c);
            if (cell != null && cell.getCellType() != CellType.BLANK
                    && !getCellString(row, c).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Result class to track import statistics
     */
    public static class ImportResult {
        public int added = 0;
        public int updated = 0;
        public int failed = 0;
        public List<String> errors = new ArrayList<>();

        public int getTotal() { return added + updated + failed; }

        public String getSummary() {
            return getSummary("books");
        }

        public String getSummary(String entityName) {
            StringBuilder sb = new StringBuilder();
            sb.append("Import completed!\n\n");
            sb.append("✓ Added:    ").append(added).append(" ").append(entityName).append("\n");
            sb.append("✓ Updated:  ").append(updated).append(" ").append(entityName).append("\n");
            sb.append("✗ Failed:   ").append(failed).append(" rows\n");

            if (!errors.isEmpty()) {
                sb.append("\nErrors:\n");
                int max = Math.min(errors.size(), 10);
                for (int i = 0; i < max; i++) {
                    sb.append("  • ").append(errors.get(i)).append("\n");
                }
                if (errors.size() > 10) {
                    sb.append("  ... and ").append(errors.size() - 10).append(" more\n");
                }
            }
            return sb.toString();
        }
    }
}