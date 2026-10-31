import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.time.LocalDate;

public class MembersPanel extends JPanel {
    private DefaultTableModel tableModel;
    private JTable table;
    private JTextField nameField, emailField, phoneField, addressField, searchField;
    BooksPanel booksPanel;

    public MembersPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Member Details"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        nameField = new JTextField(15);
        emailField = new JTextField(15);
        phoneField = new JTextField(15);
        addressField = new JTextField(15);

        gbc.gridx = 0; gbc.gridy = 0; formPanel.add(new JLabel("Name:"), gbc);
        gbc.gridx = 1; formPanel.add(nameField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; formPanel.add(new JLabel("Email:"), gbc);
        gbc.gridx = 1; formPanel.add(emailField, gbc);
        gbc.gridx = 0; gbc.gridy = 2; formPanel.add(new JLabel("Phone:"), gbc);
        gbc.gridx = 1; formPanel.add(phoneField, gbc);
        gbc.gridx = 0; gbc.gridy = 3; formPanel.add(new JLabel("Address:"), gbc);
        gbc.gridx = 1; formPanel.add(addressField, gbc);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton addBtn = new JButton("Add Member");
        JButton updateBtn = new JButton("Update");
        JButton deleteBtn = new JButton("Delete");
        JButton clearBtn = new JButton("Clear");

        styleButton(addBtn, new Color(46, 125, 50));
        styleButton(updateBtn, new Color(25, 118, 210));
        styleButton(deleteBtn, new Color(198, 40, 40));
        styleButton(clearBtn, new Color(255, 143, 0));

        if (!Session.isAdmin()) {
            deleteBtn.setEnabled(false);
            deleteBtn.setToolTipText("Admin access required");
        }

        btnPanel.add(addBtn); btnPanel.add(updateBtn); btnPanel.add(deleteBtn); btnPanel.add(clearBtn);
        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        formPanel.add(btnPanel, gbc);

        // ============ EXCEL OPERATIONS PANEL (NEW SEPARATE ROW) ============
        JPanel excelPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        excelPanel.setBorder(BorderFactory.createTitledBorder("Excel Operations"));

        JButton exportBtn = new JButton("📤 Export to Excel");
        JButton importBtn = new JButton("📥 Import from Excel");
        JButton templateBtn = new JButton("📄 Download Template");

        styleButton(exportBtn, new Color(13, 110, 73));
        styleButton(importBtn, new Color(180, 95, 6));
        styleButton(templateBtn, new Color(123, 31, 162));

        boolean isAdmin = Session.isAdmin();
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

        gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 2;
        formPanel.add(excelPanel, gbc);

        exportBtn.addActionListener(e -> exportToExcel());
        importBtn.addActionListener(e -> importFromExcel());
        templateBtn.addActionListener(e -> downloadTemplate());

        // ============ SEARCH PANEL ============
        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        searchField = new JTextField(20);
        JButton searchBtn = new JButton("Search");
        searchPanel.add(new JLabel("Search:"));
        searchPanel.add(searchField);
        searchPanel.add(searchBtn);

        String[] cols = {"ID", "Name", "Email", "Phone", "Address", "Join Date"};
        tableModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        table.setRowHeight(25);

        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(UIHelper.wrapWithLogos(formPanel), BorderLayout.CENTER);
        topPanel.add(searchPanel, BorderLayout.SOUTH);

        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        addBtn.addActionListener(e -> addMember());
        updateBtn.addActionListener(e -> updateMember());
        deleteBtn.addActionListener(e -> deleteMember());
        clearBtn.addActionListener(e -> clearForm());
        searchBtn.addActionListener(e -> searchMembers());
        searchField.addActionListener(e -> searchMembers());  // Enter key
        table.getSelectionModel().addListSelectionListener(e -> loadSelectedRow());

        loadMembers();
    }

    private void loadMembers() {
        tableModel.setRowCount(0);
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT * FROM members")) {
            while (rs.next()) {
                tableModel.addRow(new Object[]{
                        rs.getInt("id"), rs.getString("name"), rs.getString("email"),
                        rs.getString("phone"), rs.getString("address"), rs.getString("join_date")
                });
            }
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void searchMembers() {
        String keyword = "%" + searchField.getText().trim() + "%";
        tableModel.setRowCount(0);
        String sql = "SELECT * FROM members WHERE name LIKE ? OR email LIKE ? OR phone LIKE ? OR address LIKE ?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, keyword);
            pstmt.setString(2, keyword);
            pstmt.setString(3, keyword);
            pstmt.setString(4, keyword);
            try (ResultSet rs = pstmt.executeQuery()) {
                while (rs.next()) {
                    tableModel.addRow(new Object[]{
                            rs.getInt("id"), rs.getString("name"), rs.getString("email"),
                            rs.getString("phone"), rs.getString("address"), rs.getString("join_date")
                    });
                }
            }
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void addMember() {
        if (nameField.getText().isEmpty()) {
            JOptionPane.showMessageDialog(this, "Name required!");
            return;
        }
        String sql = "INSERT INTO members (name, email, phone, address, join_date) VALUES (?,?,?,?,?)";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, nameField.getText());
            pstmt.setString(2, emailField.getText());
            pstmt.setString(3, phoneField.getText());
            pstmt.setString(4, addressField.getText());
            pstmt.setString(5, LocalDate.now().toString());
            pstmt.executeUpdate();
            JOptionPane.showMessageDialog(this, "Member added!");
            clearForm();
            loadMembers();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }

    private void updateMember() {
        int row = table.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Select a member!"); return; }
        int id = (int) tableModel.getValueAt(row, 0);
        String sql = "UPDATE members SET name=?, email=?, phone=?, address=? WHERE id=?";
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, nameField.getText());
            pstmt.setString(2, emailField.getText());
            pstmt.setString(3, phoneField.getText());
            pstmt.setString(4, addressField.getText());
            pstmt.setInt(5, id);
            pstmt.executeUpdate();
            loadMembers();
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void deleteMember() {
        if (!Session.isAdmin()) {
            JOptionPane.showMessageDialog(this, "Admin access required!");
            return;
        }
        int row = table.getSelectedRow();
        if (row < 0) return;
        if (JOptionPane.showConfirmDialog(this, "Delete?") != JOptionPane.YES_OPTION) return;
        int id = (int) tableModel.getValueAt(row, 0);
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement check = conn.prepareStatement(
                     "SELECT COUNT(*) FROM transactions WHERE member_id=? AND status='ISSUED'");
             PreparedStatement pstmt = conn.prepareStatement("DELETE FROM members WHERE id=?")) {
            check.setInt(1, id);
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    JOptionPane.showMessageDialog(this,
                            "This member has books that are not returned yet. Return them before deleting.");
                    return;
                }
            }
            pstmt.setInt(1, id);
            pstmt.executeUpdate();
            loadMembers();
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void loadSelectedRow() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        nameField.setText(getStr(row, 1));
        emailField.setText(getStr(row, 2));
        phoneField.setText(getStr(row, 3));
        addressField.setText(getStr(row, 4));
    }

    private String getStr(int row, int col) {
        Object v = tableModel.getValueAt(row, col);
        return v == null ? "" : v.toString();
    }

    private void clearForm() {
        nameField.setText(""); emailField.setText("");
        phoneField.setText(""); addressField.setText("");
    }

    private void exportToExcel() {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Save Members to Excel");
        fc.setSelectedFile(new java.io.File("members_export_" +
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
                int count = ExcelHandler.exportMembers(file);
                int choice = JOptionPane.showConfirmDialog(this,
                        "✓ Exported " + count + " members successfully!\n\n" +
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
                "Import members from Excel?\n\n" +
                        "• Existing members (matched by ID or Email) will be UPDATED\n" +
                        "• New members will be ADDED\n" +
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
            JLabel progressLabel = new JLabel("Importing members, please wait...",
                    SwingConstants.CENTER);
            progressDialog.add(progressLabel);
            progressDialog.setVisible(true);

            // Run in background thread
            SwingWorker<ExcelHandler.ImportResult, Void> worker =
                    new SwingWorker<>() {
                        @Override
                        protected ExcelHandler.ImportResult doInBackground() throws Exception {
                            return ExcelHandler.importMembers(file);
                        }

                        @Override
                        protected void done() {
                            progressDialog.dispose();
                            try {
                                ExcelHandler.ImportResult result = get();

                                JTextArea textArea = new JTextArea(result.getSummary("members"));
                                textArea.setEditable(false);
                                textArea.setFont(new Font("Consolas", Font.PLAIN, 12));
                                JScrollPane scroll = new JScrollPane(textArea);
                                scroll.setPreferredSize(new Dimension(450, 300));

                                JOptionPane.showMessageDialog(MembersPanel.this, scroll,
                                        "Import Result",
                                        result.failed > 0 ? JOptionPane.WARNING_MESSAGE
                                                : JOptionPane.INFORMATION_MESSAGE);

                                loadMembers();  // Refresh table
                            } catch (Exception ex) {
                                JOptionPane.showMessageDialog(MembersPanel.this,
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
        fc.setSelectedFile(new java.io.File("members_template.xlsx"));
        fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Excel Files (*.xlsx)", "xlsx"));

        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            java.io.File file = fc.getSelectedFile();

            if (!file.getName().toLowerCase().endsWith(".xlsx")) {
                file = new java.io.File(file.getAbsolutePath() + ".xlsx");
            }

            try {
                ExcelHandler.generateMemberTemplate(file);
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