import java.sql.*;
import java.time.LocalDate;
import java.util.UUID;

public class DummyDataLoader {

    /**
     * Loads dummy data only if the database is empty
     */
    public static void loadIfEmpty() {
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement stmt = conn.createStatement()) {

            // Check if books already exist
            ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM books");
            if (rs.next() && rs.getInt(1) > 0) {
                System.out.println("Database already has data. Skipping dummy data load.");
                return;
            }

            System.out.println("Loading dummy data...");
            loadBooks(conn);
            loadMembers(conn);
            loadTransactions(conn);
            System.out.println("✓ Dummy data loaded successfully!");

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /**
     * Force-reload dummy data (clears existing data first)
     */
    public static void forceReload() {
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement stmt = conn.createStatement()) {

            System.out.println("Clearing existing data...");
            stmt.execute("DELETE FROM transactions");
            stmt.execute("DELETE FROM books");
            stmt.execute("DELETE FROM members");
            // Reset auto-increment counters
            stmt.execute("DELETE FROM sqlite_sequence WHERE name IN ('books','members','transactions')");

            System.out.println("Loading fresh dummy data...");
            loadBooks(conn);
            loadMembers(conn);
            loadTransactions(conn);
            System.out.println("✓ Fresh dummy data loaded!");

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static void loadBooks(Connection conn) throws SQLException {
        Object[][] books = {
                // {title, author, isbn, category, quantity}
        };

        String sql = "INSERT INTO books (book_code, title, author, isbn, category, quantity, available) VALUES (?,?,?,?,?,?,?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (Object[] book : books) {
                pstmt.setString(1, generateBookCode());
                pstmt.setString(2, (String) book[0]);
                pstmt.setString(3, (String) book[1]);
                pstmt.setString(4, (String) book[2]);
                pstmt.setString(5, (String) book[3]);
                pstmt.setInt(6, (Integer) book[4]);
                pstmt.setInt(7, (Integer) book[4]); // available = quantity initially
                pstmt.addBatch();
            }
            pstmt.executeBatch();
            System.out.println("  → Loaded " + books.length + " books");
        }
    }

    private static void loadMembers(Connection conn) throws SQLException {
        Object[][] members = {
                // {name, email, phone, address, joinDateOffsetDays}
        };

        String sql = "INSERT INTO members (name, email, phone, address, join_date) VALUES (?,?,?,?,?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            for (Object[] member : members) {
                pstmt.setString(1, (String) member[0]);
                pstmt.setString(2, (String) member[1]);
                pstmt.setString(3, (String) member[2]);
                pstmt.setString(4, (String) member[3]);
                pstmt.setString(5, LocalDate.now().plusDays((Integer) member[4]).toString());
                pstmt.addBatch();
            }
            pstmt.executeBatch();
            System.out.println("  → Loaded " + members.length + " members");
        }
    }

    private static void loadTransactions(Connection conn) throws SQLException {
        // Transaction format: {bookId, memberId, issueDateOffset, status}
        // status: "RETURNED", "ISSUED", or "OVERDUE"
        Object[][] transactions = {
                // === RETURNED books (history) ===
        };

        String insertTrans = "INSERT INTO transactions (book_id, member_id, issue_date, due_date, return_date, status, issued_by) VALUES (?,?,?,?,?,?,?)";
        String updateBook = "UPDATE books SET available = available - 1 WHERE id = ?";

        try (PreparedStatement pstmt = conn.prepareStatement(insertTrans);
             PreparedStatement updateStmt = conn.prepareStatement(updateBook)) {

            int issuedCount = 0, returnedCount = 0;

            for (Object[] trans : transactions) {
                int bookId = (Integer) trans[0];
                int memberId = (Integer) trans[1];
                int issueOffset = (Integer) trans[2];
                String status = (String) trans[3];
                Integer returnOffset = (Integer) trans[4];

                LocalDate issueDate = LocalDate.now().plusDays(issueOffset);
                LocalDate dueDate = issueDate.plusDays(14);

                pstmt.setInt(1, bookId);
                pstmt.setInt(2, memberId);
                pstmt.setString(3, issueDate.toString());
                pstmt.setString(4, dueDate.toString());

                if ("RETURNED".equals(status) && returnOffset != null) {
                    pstmt.setString(5, LocalDate.now().plusDays(returnOffset).toString());
                    pstmt.setString(6, "RETURNED");
                    returnedCount++;
                } else {
                    pstmt.setNull(5, Types.VARCHAR);
                    pstmt.setString(6, "ISSUED");
                    // Decrement availability for active issues
                    updateStmt.setInt(1, bookId);
                    updateStmt.executeUpdate();
                    issuedCount++;
                }

                pstmt.setString(7, "admin");
                pstmt.executeUpdate();
            }

            System.out.println("  → Loaded " + transactions.length + " transactions");
            System.out.println("    • " + returnedCount + " returned");
            System.out.println("    • " + issuedCount + " active (some overdue)");
        }
    }

    private static String generateBookCode() {
        return "GSS-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }
}