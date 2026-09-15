import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.sql.*;
import javax.imageio.ImageIO;

public class BooksPanel extends JPanel {
    private DefaultTableModel tableModel;
    private JTable table;
    private JTextField codeField, titleField, authorField, isbnField, categoryField, qtyField, searchField;
    private JLabel qrPreviewLabel;

    public BooksPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        boolean isAdmin = Session.isAdmin();

        // ============ LOAD LOGO ============
        ImageIcon logoIcon = loadLogo("/logo.png", 100, 100);

        JLabel leftLogo = new JLabel(logoIcon);
        leftLogo.setHorizontalAlignment(SwingConstants.CENTER);
        leftLogo.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel rightLogo = new JLabel(logoIcon);
        rightLogo.setHorizontalAlignment(SwingConstants.CENTER);
        rightLogo.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // ============ FORM PANEL (existing code) ============
        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Book Details"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        codeField = new JTextField(15);
        codeField.setEditable(false);
        codeField.setBackground(new Color(240, 240, 240));
        titleField = new JTextField(15);
        authorField = new JTextField(15);
        isbnField = new JTextField(15);
        categoryField = new JTextField(15);
        qtyField = new JTextField(5);

        JButton genCodeBtn = new JButton("Generate Code");
        genCodeBtn.addActionListener(e -> codeField.setText(QRCodeUtil.generateBookCode()));

        gbc.gridx = 0; gbc.gridy = 0; formPanel.add(new JLabel("Book Code:"), gbc);
        gbc.gridx = 1; formPanel.add(codeField, gbc);
        gbc.gridx = 2; formPanel.add(genCodeBtn, gbc);

        addFormRow(formPanel, gbc, 1, "Title:", titleField);
        addFormRow(formPanel, gbc, 2, "Author:", authorField);
        addFormRow(formPanel, gbc, 3, "ISBN:", isbnField);
        addFormRow(formPanel, gbc, 4, "Category:", categoryField);
        addFormRow(formPanel, gbc, 5, "Quantity:", qtyField);

        // QR Preview
        qrPreviewLabel = new JLabel("", SwingConstants.CENTER);
        qrPreviewLabel.setPreferredSize(new Dimension(150, 150));
        qrPreviewLabel.setBorder(BorderFactory.createTitledBorder("QR Code"));
        gbc.gridx = 3; gbc.gridy = 0; gbc.gridheight = 5;
        formPanel.add(qrPreviewLabel, gbc);
        gbc.gridheight = 1;

        // Buttons panel (your existing button code)
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton addBtn = new JButton("Add");
        JButton updateBtn = new JButton("Update");
        JButton deleteBtn = new JButton("Delete");
        JButton clearBtn = new JButton("Clear");
        JButton saveQRBtn = new JButton("Save QR Code");
        JButton printQRBtn = new JButton("View Large QR");

        styleButton(addBtn, new Color(46, 125, 50));
        styleButton(updateBtn, new Color(25, 118, 210));
        styleButton(deleteBtn, new Color(198, 40, 40));
        styleButton(clearBtn, new Color(120, 120, 120));
        styleButton(saveQRBtn, new Color(123, 31, 162));
        styleButton(printQRBtn, new Color(255, 143, 0));

        if (!isAdmin) {
            deleteBtn.setEnabled(false);
            deleteBtn.setToolTipText("Admin access required");
        }

        // ============ MAIN ACTION BUTTONS ============
        btnPanel.add(addBtn);
        btnPanel.add(updateBtn);
        btnPanel.add(deleteBtn);
        btnPanel.add(clearBtn);
        btnPanel.add(saveQRBtn);
        btnPanel.add(printQRBtn);

// Add the main button panel to row 6
        gbc.gridx = 0; gbc.gridy = 6; gbc.gridwidth = 4;
        formPanel.add(btnPanel, gbc);

// ============ EXCEL BUTTONS PANEL (NEW SEPARATE ROW) ============
        JPanel excelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        excelPanel.setBorder(BorderFactory.createTitledBorder("Excel Operations"));

        JButton exportBtn = new JButton("📤 Export to Excel");
        JButton importBtn = new JButton("📥 Import from Excel");
        JButton templateBtn = new JButton("📄 Download Template");

        styleButton(exportBtn, new Color(13, 110, 73));
        styleButton(importBtn, new Color(180, 95, 6));
        styleButton(templateBtn, new Color(123, 31, 162));

        if (isAdmin) {
            excelPanel.add(exportBtn);
            excelPanel.add(importBtn);
            excelPanel.add(templateBtn);
        } else {
            // Librarians can only export
            excelPanel.add(exportBtn);

            JLabel infoLabel = new JLabel("(Admin access required for Import/Template)");
            infoLabel.setFont(new Font("Segoe UI", Font.ITALIC, 11));
            infoLabel.setForeground(Color.GRAY);
            excelPanel.add(infoLabel);
        }

// Add Excel panel to row 7 (new line below main buttons)
        gbc.gridx = 0; gbc.gridy = 7; gbc.gridwidth = 4;
        formPanel.add(excelPanel, gbc);

        exportBtn.addActionListener(e -> exportToExcel());
        importBtn.addActionListener(e -> importFromExcel());
        templateBtn.addActionListener(e -> downloadTemplate());
        // ============ WRAP FORM PANEL WITH LOGOS ============
        JPanel detailsWithLogos = new JPanel(new BorderLayout(10, 10));
        detailsWithLogos.add(leftLogo, BorderLayout.WEST);
        detailsWithLogos.add(formPanel, BorderLayout.CENTER);
        detailsWithLogos.add(rightLogo, BorderLayout.EAST);

        // ============ SEARCH PANEL (existing) ============
        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        searchField = new JTextField(20);
        JButton searchBtn = new JButton("Search");
        JButton scanSearchBtn = new JButton("Scan to Find");
        searchPanel.add(new JLabel("Search:"));
        searchPanel.add(searchField);
        searchPanel.add(searchBtn);
        searchPanel.add(scanSearchBtn);

        // ============ TABLE (existing) ============
        String[] columns = {"ID", "Code", "Title", "Author", "ISBN", "Category", "Qty", "Available"};
        tableModel = new DefaultTableModel(columns, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        table.setRowHeight(25);
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        JScrollPane scrollPane = new JScrollPane(table);

        // ============ LAYOUT ============
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(detailsWithLogos, BorderLayout.CENTER);  // ← Now uses panel with logos
        topPanel.add(searchPanel, BorderLayout.SOUTH);

        add(topPanel, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);

        // Listeners (existing)
        addBtn.addActionListener(e -> addBook());
        updateBtn.addActionListener(e -> updateBook());
        deleteBtn.addActionListener(e -> deleteBook());
        clearBtn.addActionListener(e -> clearForm());
        searchBtn.addActionListener(e -> searchBooks());
        saveQRBtn.addActionListener(e -> saveQRCode());
        printQRBtn.addActionListener(e -> showLargeQR());
        scanSearchBtn.addActionListener(e -> scanToSearch());

        table.getSelectionModel().addListSelectionListener(e -> loadSelectedRow());

        loadBooks();
    }

    private void addFormRow(JPanel p, GridBagConstraints gbc, int row, String label, JTextField field) {
        gbc.gridx = 0; gbc.gridy = row;
        p.add(new JLabel(label), gbc);
        gbc.gridx = 1; gbc.gridwidth = 2;
        p.add(field, gbc);
        gbc.gridwidth = 1;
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

    private void updateQRPreview(String code) {
        if (code == null || code.isEmpty()) {
            qrPreviewLabel.setIcon(null);
            return;
        }
        try {
            BufferedImage img = QRCodeUtil.generateQRImage(code, 140);
            qrPreviewLabel.setIcon(new ImageIcon(img));
            qrPreviewLabel.setText("");
        } catch (Exception e) {
            qrPreviewLabel.setIcon(null);
            qrPreviewLabel.setText("Error");
        }
    }

    private void loadBooks() {
        tableModel.setRowCount(0);
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT * FROM books")) {
            while (rs.next()) {
                tableModel.addRow(new Object[]{
                        rs.getInt("id"), rs.getString("book_code"),
                        rs.getString("title"), rs.getString("author"),
                        rs.getString("isbn"), rs.getString("category"),
                        rs.getInt("quantity"), rs.getInt("available")
                });
            }
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void addBook() {
        if (codeField.getText().isEmpty()) {
            codeField.setText(QRCodeUtil.generateBookCode());
        }
        if (titleField.getText().isEmpty() || authorField.getText().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Title and Author required!");
            return;
        }
        try {
            int qty = Integer.parseInt(qtyField.getText().isEmpty() ? "1" : qtyField.getText());
            String sql = "INSERT INTO books (book_code, title, author, isbn, category, quantity, available) VALUES (?,?,?,?,?,?,?)";
            try (Connection conn = DatabaseManager.getInstance().getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, codeField.getText());
                pstmt.setString(2, titleField.getText());
                pstmt.setString(3, authorField.getText());
                pstmt.setString(4, isbnField.getText());
                pstmt.setString(5, categoryField.getText());
                pstmt.setInt(6, qty);
                pstmt.setInt(7, qty);
                pstmt.executeUpdate();
                JOptionPane.showMessageDialog(this, "Book added with code: " + codeField.getText());
                updateQRPreview(codeField.getText());
                loadBooks();
            }
        } catch (SQLException | NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }

    private void updateBook() {
        int row = table.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Select a book!"); return; }
        int id = (int) tableModel.getValueAt(row, 0);
        String sql = "UPDATE books SET title=?, author=?, isbn=?, category=?, quantity=? WHERE id=?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, titleField.getText());
            pstmt.setString(2, authorField.getText());
            pstmt.setString(3, isbnField.getText());
            pstmt.setString(4, categoryField.getText());
            pstmt.setInt(5, Integer.parseInt(qtyField.getText()));
            pstmt.setInt(6, id);
            pstmt.executeUpdate();
            JOptionPane.showMessageDialog(this, "Updated!");
            loadBooks();
        } catch (Exception e) { e.printStackTrace(); }
    }

    private void deleteBook() {
        if (!Session.isAdmin()) {
            JOptionPane.showMessageDialog(this, "Admin access required!");
            return;
        }
        int row = table.getSelectedRow();
        if (row < 0) return;
        if (JOptionPane.showConfirmDialog(this, "Delete this book?") != JOptionPane.YES_OPTION) return;
        int id = (int) tableModel.getValueAt(row, 0);
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement("DELETE FROM books WHERE id=?")) {
            pstmt.setInt(1, id);
            pstmt.executeUpdate();
            loadBooks();
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void searchBooks() {
        String keyword = "%" + searchField.getText() + "%";
        tableModel.setRowCount(0);
        String sql = "SELECT * FROM books WHERE title LIKE ? OR author LIKE ? OR isbn LIKE ? OR book_code LIKE ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, keyword);
            pstmt.setString(2, keyword);
            pstmt.setString(3, keyword);
            pstmt.setString(4, keyword);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    tableModel.addRow(new Object[]{
                            rs.getInt("id"), rs.getString("book_code"),
                            rs.getString("title"), rs.getString("author"),
                            rs.getString("isbn"), rs.getString("category"),
                            rs.getInt("quantity"), rs.getInt("available")
                    });
                }
            }
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void scanToSearch() {
        String code = QRScannerDialog.showScanner(this);
        if (code != null && !code.isEmpty()) {
            searchField.setText(code);
            searchBooks();
        }
    }

    private void saveQRCode() {
        if (codeField.getText().isEmpty()) {
            JOptionPane.showMessageDialog(this, "No code to save!");
            return;
        }
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(codeField.getText() + ".png"));
        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                QRCodeUtil.saveQRToFile(codeField.getText(),
                        fc.getSelectedFile().getAbsolutePath(), 300);
                JOptionPane.showMessageDialog(this, "QR Code saved!");
            } catch (Exception e) {
                JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
            }
        }
    }

    private void showLargeQR() {
        if (codeField.getText().isEmpty()) {
            JOptionPane.showMessageDialog(this, "No code selected!");
            return;
        }
        try {
            BufferedImage img = QRCodeUtil.generateQRImage(codeField.getText(), 400);
            JDialog dialog = new JDialog((Frame) SwingUtilities.getWindowAncestor(this),
                    "QR Code: " + codeField.getText(), true);
            dialog.setLayout(new BorderLayout());
            JLabel imgLabel = new JLabel(new ImageIcon(img));
            imgLabel.setHorizontalAlignment(SwingConstants.CENTER);
            JLabel infoLabel = new JLabel(titleField.getText() + " - " + codeField.getText(),
                    SwingConstants.CENTER);
            infoLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
            dialog.add(infoLabel, BorderLayout.NORTH);
            dialog.add(imgLabel, BorderLayout.CENTER);
            dialog.pack();
            dialog.setLocationRelativeTo(this);
            dialog.setVisible(true);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadSelectedRow() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        codeField.setText(getStr(row, 1));
        titleField.setText(getStr(row, 2));
        authorField.setText(getStr(row, 3));
        isbnField.setText(getStr(row, 4));
        categoryField.setText(getStr(row, 5));
        qtyField.setText(tableModel.getValueAt(row, 6).toString());
        updateQRPreview(codeField.getText());
    }

    private String getStr(int row, int col) {
        Object v = tableModel.getValueAt(row, col);
        return v == null ? "" : v.toString();
    }

    private void clearForm() {
        codeField.setText(""); titleField.setText(""); authorField.setText("");
        isbnField.setText(""); categoryField.setText(""); qtyField.setText("");
        qrPreviewLabel.setIcon(null);
        table.clearSelection();
    }

    /**
     * Loads and resizes a logo image from the resources folder
     */
    private ImageIcon loadLogo(String resourcePath, int width, int height) {
        try {
            java.net.URL imgUrl = getClass().getResource(resourcePath);
            if (imgUrl != null) {
                ImageIcon original = new ImageIcon(imgUrl);
                Image scaled = original.getImage().getScaledInstance(width, height, Image.SCALE_SMOOTH);
                return new ImageIcon(scaled);
            } else {
                System.err.println("Logo not found at: " + resourcePath);
                return createPlaceholderIcon(width, height);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return createPlaceholderIcon(width, height);
        }
    }

    /**
     * Creates a placeholder icon if logo is missing
     */
    private ImageIcon createPlaceholderIcon(int width, int height) {
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(
                width, height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(40, 60, 120));
        g.fillOval(5, 5, width - 10, height - 10);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Segoe UI", Font.BOLD, 30));
        FontMetrics fm = g.getFontMetrics();
        String text = "📚";
        int x = (width - fm.stringWidth(text)) / 2;
        int y = ((height - fm.getHeight()) / 2) + fm.getAscent();
        g.drawString(text, x, y);
        g.dispose();
        return new ImageIcon(img);
    }

    private void exportToExcel() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Save Books to Excel");
        fc.setSelectedFile(new java.io.File("books_export_" +
                java.time.LocalDate.now() + ".xlsx"));
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Excel Files (*.xlsx)", "xlsx"));

        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            java.io.File file = fc.getSelectedFile();

            // Ensure .xlsx extension
            if (!file.getName().toLowerCase().endsWith(".xlsx")) {
                file = new java.io.File(file.getAbsolutePath() + ".xlsx");
            }

            try {
                int count = ExcelHandler.exportBooks(file);
                int choice = JOptionPane.showConfirmDialog(this,
                        "✓ Exported " + count + " books successfully!\n\n" +
                                "File: " + file.getName() + "\n\nOpen file location?",
                        "Export Complete", JOptionPane.YES_NO_OPTION,
                        JOptionPane.INFORMATION_MESSAGE);

                if (choice == JOptionPane.YES_OPTION) {
                    java.awt.Desktop.getDesktop().open(file.getParentFile());
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Export failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
                ex.printStackTrace();
            }
        }
    }

    private void importFromExcel() {
        if (!Session.isAdmin()) {
            JOptionPane.showMessageDialog(this, "Admin access required!");
            return;
        }

        // Confirmation
        int confirm = JOptionPane.showConfirmDialog(this,
                "Import books from Excel?\n\n" +
                        "• Existing books (matched by Book Code) will be UPDATED\n" +
                        "• New books will be ADDED\n" +
                        "• This action cannot be undone\n\nContinue?",
                "Confirm Import", JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (confirm != JOptionPane.YES_OPTION) return;

        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Select Excel File to Import");
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Excel Files (*.xlsx, *.xls)", "xlsx", "xls"));

        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            java.io.File file = fc.getSelectedFile();

            // Show progress
            JDialog progressDialog = new JDialog(
                    (Frame) SwingUtilities.getWindowAncestor(this),
                    "Importing...", false);
            progressDialog.setSize(300, 100);
            progressDialog.setLocationRelativeTo(this);
            JLabel progressLabel = new JLabel("Importing books, please wait...",
                    SwingConstants.CENTER);
            progressDialog.add(progressLabel);
            progressDialog.setVisible(true);

            // Run in background thread
            SwingWorker<ExcelHandler.ImportResult, Void> worker =
                    new SwingWorker<>() {
                        @Override
                        protected ExcelHandler.ImportResult doInBackground() throws Exception {
                            return ExcelHandler.importBooks(file);
                        }

                        @Override
                        protected void done() {
                            progressDialog.dispose();
                            try {
                                ExcelHandler.ImportResult result = get();

                                JTextArea textArea = new JTextArea(result.getSummary());
                                textArea.setEditable(false);
                                textArea.setFont(new Font("Consolas", Font.PLAIN, 12));
                                JScrollPane scroll = new JScrollPane(textArea);
                                scroll.setPreferredSize(new Dimension(450, 300));

                                JOptionPane.showMessageDialog(BooksPanel.this, scroll,
                                        "Import Result",
                                        result.failed > 0 ? JOptionPane.WARNING_MESSAGE
                                                : JOptionPane.INFORMATION_MESSAGE);

                                loadBooks();  // Refresh table
                            } catch (Exception ex) {
                                JOptionPane.showMessageDialog(BooksPanel.this,
                                        "Import failed: " + ex.getMessage(),
                                        "Error", JOptionPane.ERROR_MESSAGE);
                                ex.printStackTrace();
                            }
                        }
                    };
            worker.execute();
        }
    }

    private void downloadTemplate() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Save Excel Template");
        fc.setSelectedFile(new java.io.File("books_template.xlsx"));
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Excel Files (*.xlsx)", "xlsx"));

        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            java.io.File file = fc.getSelectedFile();

            if (!file.getName().toLowerCase().endsWith(".xlsx")) {
                file = new java.io.File(file.getAbsolutePath() + ".xlsx");
            }

            try {
                ExcelHandler.generateTemplate(file);
                int choice = JOptionPane.showConfirmDialog(this,
                        "✓ Template saved successfully!\n\n" +
                                "File: " + file.getName() + "\n\nOpen the template now?",
                        "Template Created", JOptionPane.YES_NO_OPTION,
                        JOptionPane.INFORMATION_MESSAGE);

                if (choice == JOptionPane.YES_OPTION) {
                    java.awt.Desktop.getDesktop().open(file);
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this,
                        "Failed to create template: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
                ex.printStackTrace();
            }
        }
    }
}