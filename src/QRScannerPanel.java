import javax.swing.*;
import java.awt.*;
import java.sql.*;

public class QRScannerPanel extends JPanel {
    private JTextArea resultArea;
    private JTextField codeField;

    public QRScannerPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel topPanel = new JPanel(new GridBagLayout());
        topPanel.setBorder(BorderFactory.createTitledBorder("QR Code Scanner"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel info = new JLabel("<html>Scan a book's QR code to view its details instantly. " +
                "You can use a webcam or upload a QR image.</html>");
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 3;
        topPanel.add(info, gbc);

        codeField = new JTextField(20);
        gbc.gridy = 1; gbc.gridx = 0; gbc.gridwidth = 1;
        topPanel.add(new JLabel("Book Code:"), gbc);
        gbc.gridx = 1;
        topPanel.add(codeField, gbc);

        JButton lookupBtn = new JButton("Lookup");
        styleButton(lookupBtn, new Color(46, 125, 50));
        gbc.gridx = 2;
        topPanel.add(lookupBtn, gbc);

        JButton scanBtn = new JButton("📷 Open Camera Scanner");
        styleButton(scanBtn, new Color(123, 31, 162));
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 3;
        topPanel.add(scanBtn, gbc);

        resultArea = new JTextArea(15, 50);
        resultArea.setEditable(false);
        resultArea.setFont(new Font("Consolas", Font.PLAIN, 13));
        resultArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JScrollPane scroll = new JScrollPane(resultArea);
        scroll.setBorder(BorderFactory.createTitledBorder("Book Details"));

        add(UIHelper.wrapWithLogos(topPanel), BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);

        scanBtn.addActionListener(e -> {
            String code = QRScannerDialog.showScanner(this);
            if (code != null) {
                codeField.setText(code);
                lookupBook(code);
            }
        });

        lookupBtn.addActionListener(e -> lookupBook(codeField.getText()));
    }

    private void lookupBook(String code) {
        if (code != null) code = code.trim();
        if (code == null || code.isEmpty()) {
            resultArea.setText("Please scan or enter a book code or ISBN.");
            return;
        }

        String sql = "SELECT * FROM books WHERE book_code=? OR " + IssueReturnPanel.ISBN_MATCH +
                " ORDER BY (book_code=?) DESC, available DESC LIMIT 1";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, code);
            pstmt.setString(2, IssueReturnPanel.normalizeIsbn(code));
            pstmt.setString(3, code);
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                StringBuilder sb = new StringBuilder();
                sb.append("═══════════════════════════════════════\n");
                sb.append("  BOOK FOUND\n");
                sb.append("═══════════════════════════════════════\n\n");
                sb.append("  ID:         ").append(rs.getInt("id")).append("\n");
                sb.append("  Code:       ").append(rs.getString("book_code")).append("\n");
                sb.append("  Title:      ").append(rs.getString("title")).append("\n");
                sb.append("  Author:     ").append(rs.getString("author")).append("\n");
                sb.append("  ISBN:       ").append(rs.getString("isbn")).append("\n");
                sb.append("  Category:   ").append(rs.getString("category")).append("\n");
                sb.append("  Quantity:   ").append(rs.getInt("quantity")).append("\n");
                sb.append("  Available:  ").append(rs.getInt("available")).append("\n\n");

                int avail = rs.getInt("available");
                sb.append("  Status: ").append(avail > 0 ? "✓ AVAILABLE" : "✗ NOT AVAILABLE").append("\n");

                resultArea.setText(sb.toString());
            } else {
                resultArea.setText("⚠ No book found with code or ISBN: " + code);
            }
        } catch (SQLException e) {
            resultArea.setText("Error: " + e.getMessage());
        }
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