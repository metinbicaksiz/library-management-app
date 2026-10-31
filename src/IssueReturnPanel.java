import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.time.LocalDate;

public class IssueReturnPanel extends JPanel {
    private DefaultTableModel tableModel;
    private JTable table;
    private JTextField bookCodeField, memberIdField;
    private JLabel bookInfoLabel, memberInfoLabel;

    public IssueReturnPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Issue Book"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        bookCodeField = new JTextField(15);
        memberIdField = new JTextField(10);
        bookInfoLabel = new JLabel(" ");
        memberInfoLabel = new JLabel(" ");
        bookInfoLabel.setForeground(new Color(40, 100, 40));
        memberInfoLabel.setForeground(new Color(40, 100, 40));

        JButton scanBookBtn = new JButton("📷 Scan");
        JButton verifyBookBtn = new JButton("Verify");
        JButton verifyMemberBtn = new JButton("Verify");

        gbc.gridx = 0; gbc.gridy = 0; formPanel.add(new JLabel("Book Code:"), gbc);
        gbc.gridx = 1; formPanel.add(bookCodeField, gbc);
        gbc.gridx = 2; formPanel.add(scanBookBtn, gbc);
        gbc.gridx = 3; formPanel.add(verifyBookBtn, gbc);
        gbc.gridx = 4; formPanel.add(bookInfoLabel, gbc);

        gbc.gridx = 0; gbc.gridy = 1; formPanel.add(new JLabel("Member ID:"), gbc);
        gbc.gridx = 1; formPanel.add(memberIdField, gbc);
        gbc.gridx = 3; formPanel.add(verifyMemberBtn, gbc);
        gbc.gridx = 4; formPanel.add(memberInfoLabel, gbc);

        JButton issueBtn = new JButton("Issue Book");
        JButton returnBtn = new JButton("Return Selected");
        JButton scanReturnBtn = new JButton("📷 Scan to Return");
        JButton refreshBtn = new JButton("Refresh");

        styleButton(issueBtn, new Color(46, 125, 50));
        styleButton(returnBtn, new Color(25, 118, 210));
        styleButton(scanReturnBtn, new Color(198, 40, 40));
        styleButton(refreshBtn, new Color(123, 31, 162));

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        actionPanel.add(issueBtn);
        actionPanel.add(returnBtn);
        actionPanel.add(scanReturnBtn);
        actionPanel.add(refreshBtn);

        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 5;
        formPanel.add(actionPanel, gbc);

        String[] cols = {"ID", "Book Code", "Book", "Member", "Issue Date", "Due Date", "Return Date", "Status", "Issued By"};
        tableModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        table.setRowHeight(25);

        add(UIHelper.wrapWithLogos(formPanel), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        scanBookBtn.addActionListener(e -> {
            String code = QRScannerDialog.showScanner(this);
            if (code != null) {
                bookCodeField.setText(code);
                verifyBook();
            }
        });

        verifyBookBtn.addActionListener(e -> verifyBook());
        verifyMemberBtn.addActionListener(e -> verifyMember());
        issueBtn.addActionListener(e -> issueBook());
        returnBtn.addActionListener(e -> returnBook());
        scanReturnBtn.addActionListener(e -> scanToReturn());
        refreshBtn.addActionListener(e -> loadTransactions());

        loadTransactions();
    }

    // Compares ISBNs with dashes and spaces stripped, so "978-0-13" matches "978013"
    static final String ISBN_MATCH = "REPLACE(REPLACE(isbn, '-', ''), ' ', '')=?";

    static String normalizeIsbn(String s) {
        return s.replaceAll("[-\\s]", "");
    }

    private void verifyBook() {
        String code = bookCodeField.getText().trim();
        if (code.isEmpty()) {
            bookInfoLabel.setText("Enter or scan a code");
            bookInfoLabel.setForeground(Color.RED);
            return;
        }
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(
                     "SELECT * FROM books WHERE book_code=? OR " + ISBN_MATCH +
                     " ORDER BY (book_code=?) DESC, available DESC LIMIT 1")) {
            pstmt.setString(1, code);
            pstmt.setString(2, normalizeIsbn(code));
            pstmt.setString(3, code);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    int avail = rs.getInt("available");
                    bookInfoLabel.setText("✓ " + rs.getString("title") + " (Available: " + avail + ")");
                    bookInfoLabel.setForeground(avail > 0 ? new Color(40, 100, 40) : Color.RED);
                } else {
                    bookInfoLabel.setText("✗ Book not found");
                    bookInfoLabel.setForeground(Color.RED);
                }
            }
        } catch (SQLException e) {
            bookInfoLabel.setText("Error: " + e.getMessage());
        }
    }

    private void verifyMember() {
        String id = memberIdField.getText().trim();
        if (id.isEmpty()) {
            memberInfoLabel.setText("Enter Member ID");
            memberInfoLabel.setForeground(Color.RED);
            return;
        }
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement("SELECT * FROM members WHERE id=?")) {
            pstmt.setInt(1, Integer.parseInt(id));
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    memberInfoLabel.setText("✓ " + rs.getString("name"));
                    memberInfoLabel.setForeground(new Color(40, 100, 40));
                } else {
                    memberInfoLabel.setText("✗ Member not found");
                    memberInfoLabel.setForeground(Color.RED);
                }
            }
        } catch (Exception e) {
            memberInfoLabel.setText("Error: " + e.getMessage());
        }
    }

    private void issueBook() {
        try {
            String bookCode = bookCodeField.getText().trim();
            int memberId = Integer.parseInt(memberIdField.getText().trim());

            if (bookCode.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Enter book code!");
                return;
            }

            try (Connection conn = DatabaseManager.getInstance().getConnection()) {
                int bookId = -1;
                int available = 0;

                // Get book by code or ISBN (exact code match first, then an available copy)
                try (PreparedStatement bookStmt = conn.prepareStatement(
                        "SELECT id, available FROM books WHERE book_code=? OR " + ISBN_MATCH +
                        " ORDER BY (book_code=?) DESC, available DESC LIMIT 1")) {
                    bookStmt.setString(1, bookCode);
                    bookStmt.setString(2, normalizeIsbn(bookCode));
                    bookStmt.setString(3, bookCode);
                    try (ResultSet bookRs = bookStmt.executeQuery()) {
                        if (!bookRs.next()) {
                            JOptionPane.showMessageDialog(this, "Book code or ISBN not found!");
                            return;
                        }
                        bookId = bookRs.getInt("id");
                        available = bookRs.getInt("available");
                    }
                }

                if (available <= 0) {
                    JOptionPane.showMessageDialog(this, "Book not available!");
                    return;
                }

                // Verify member exists
                try (PreparedStatement memStmt = conn.prepareStatement("SELECT id FROM members WHERE id=?")) {
                    memStmt.setInt(1, memberId);
                    try (ResultSet memRs = memStmt.executeQuery()) {
                        if (!memRs.next()) {
                            JOptionPane.showMessageDialog(this, "Member not found!");
                            return;
                        }
                    }
                }

                // Insert transaction
                String sql = "INSERT INTO transactions (book_id, member_id, issue_date, due_date, status, issued_by) VALUES (?,?,?,?,?,?)";
                try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    pstmt.setInt(1, bookId);
                    pstmt.setInt(2, memberId);
                    pstmt.setString(3, LocalDate.now().toString());
                    pstmt.setString(4, LocalDate.now().plusDays(14).toString());
                    pstmt.setString(5, "ISSUED");
                    pstmt.setString(6, Session.getCurrentUser().getUsername());
                    pstmt.executeUpdate();
                }

                // Update availability
                try (PreparedStatement upd = conn.prepareStatement(
                        "UPDATE books SET available=available-1 WHERE id=?")) {
                    upd.setInt(1, bookId);
                    upd.executeUpdate();
                }

                JOptionPane.showMessageDialog(this, "Book issued! Due in 14 days.");
                bookCodeField.setText(""); memberIdField.setText("");
                bookInfoLabel.setText(" "); memberInfoLabel.setText(" ");
                loadTransactions();
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }

    private void returnBook() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a transaction!");
            return;
        }
        int id = (int) tableModel.getValueAt(row, 0);
        String status = tableModel.getValueAt(row, 7).toString();
        if ("RETURNED".equals(status)) {
            JOptionPane.showMessageDialog(this, "Already returned!");
            return;
        }
        processReturn(id);
    }

    private void scanToReturn() {
        String code = QRScannerDialog.showScanner(this);
        if (code == null) return;

        int transId = -1;
        try (Connection conn = DatabaseManager.getInstance().getConnection()) {
            String sql = "SELECT t.id FROM transactions t " +
                    "JOIN books b ON t.book_id = b.id " +
                    "WHERE (b.book_code=? OR " + ISBN_MATCH.replace("isbn", "b.isbn") + ") " +
                    "AND t.status='ISSUED' ORDER BY (b.book_code=?) DESC LIMIT 1";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, code);
                pstmt.setString(2, normalizeIsbn(code));
                pstmt.setString(3, code);
                try (ResultSet rs = pstmt.executeQuery()) {
                    if (rs.next()) {
                        transId = rs.getInt("id");
                    }
                }
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
            return;
        }

        if (transId != -1) {
            if (JOptionPane.showConfirmDialog(this,
                    "Return book " + code + "?", "Confirm",
                    JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
                processReturn(transId);
            }
        } else {
            JOptionPane.showMessageDialog(this, "No active issue found for this book!");
        }
    }

    private void processReturn(int transactionId) {
        try (Connection conn = DatabaseManager.getInstance().getConnection()) {
            int bookId = -1;
            try (PreparedStatement get = conn.prepareStatement(
                    "SELECT book_id FROM transactions WHERE id=?")) {
                get.setInt(1, transactionId);
                try (ResultSet rs = get.executeQuery()) {
                    if (rs.next()) {
                        bookId = rs.getInt("book_id");
                    }
                }
            }

            try (PreparedStatement upd = conn.prepareStatement(
                    "UPDATE transactions SET return_date=?, status='RETURNED' WHERE id=?")) {
                upd.setString(1, LocalDate.now().toString());
                upd.setInt(2, transactionId);
                upd.executeUpdate();
            }

            if (bookId > 0) {
                try (PreparedStatement bookUpd = conn.prepareStatement(
                        "UPDATE books SET available=available+1 WHERE id=?")) {
                    bookUpd.setInt(1, bookId);
                    bookUpd.executeUpdate();
                }
            }

            JOptionPane.showMessageDialog(this, "Book returned successfully!");
            loadTransactions();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }

    private void loadTransactions() {
        tableModel.setRowCount(0);
        String sql = "SELECT t.id, b.book_code, b.title, m.name, t.issue_date, t.due_date, " +
                "t.return_date, t.status, t.issued_by " +
                "FROM transactions t " +
                "LEFT JOIN books b ON t.book_id = b.id " +
                "LEFT JOIN members m ON t.member_id = m.id " +
                "ORDER BY t.id DESC";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                tableModel.addRow(new Object[]{
                        rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), rs.getString(6),
                        rs.getString(7), rs.getString(8), rs.getString(9)
                });
            }
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void styleButton(JButton btn, Color color) {
        btn.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 13));
        btn.setBackground(color);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
    }
}