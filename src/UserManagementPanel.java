import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class UserManagementPanel extends JPanel {
    private DefaultTableModel tableModel;
    private JTable table;
    private JTextField usernameField, fullNameField;
    private JPasswordField passwordField;
    private JComboBox<String> roleCombo;

    public UserManagementPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel header = new JLabel("User Management (Admin Only)", SwingConstants.LEFT);
        header.setFont(new Font("Segoe UI", Font.BOLD, 16));
        header.setForeground(new Color(40, 60, 120));
        header.setBorder(BorderFactory.createEmptyBorder(5, 5, 10, 5));

        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBorder(BorderFactory.createTitledBorder("Add/Edit User"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        usernameField = new JTextField(15);
        passwordField = new JPasswordField(15);
        fullNameField = new JTextField(15);
        roleCombo = new JComboBox<>(new String[]{"LIBRARIAN", "ADMIN"});

        gbc.gridx = 0; gbc.gridy = 0; formPanel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1; formPanel.add(usernameField, gbc);
        passwordField.setToolTipText("At least " + PasswordUtil.MIN_LENGTH + " characters, with a letter and a digit");
        gbc.gridx = 0; gbc.gridy = 1; formPanel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1; formPanel.add(passwordField, gbc);
        gbc.gridx = 0; gbc.gridy = 2; formPanel.add(new JLabel("Full Name:"), gbc);
        gbc.gridx = 1; formPanel.add(fullNameField, gbc);
        gbc.gridx = 0; gbc.gridy = 3; formPanel.add(new JLabel("Role:"), gbc);
        gbc.gridx = 1; formPanel.add(roleCombo, gbc);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton addBtn = new JButton("📚 Add");
        JButton resetBtn = new JButton("Reset Password");
        JButton deleteBtn = new JButton("Delete User");
        JButton clearBtn = new JButton("Clear");

        styleButton(addBtn, new Color(46, 125, 50));
        styleButton(resetBtn, new Color(25, 118, 210));
        styleButton(deleteBtn, new Color(198, 40, 40));
        styleButton(clearBtn, new Color(123, 31, 162));


        btnPanel.add(addBtn); btnPanel.add(resetBtn); btnPanel.add(deleteBtn); btnPanel.add(clearBtn);

        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        formPanel.add(btnPanel, gbc);

        String[] cols = {"ID", "Username", "Full Name", "Role"};
        tableModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        table.setRowHeight(25);

        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(header, BorderLayout.NORTH);
        topPanel.add(UIHelper.wrapWithLogos(formPanel), BorderLayout.CENTER);

        add(topPanel, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        addBtn.addActionListener(e -> addUser());
        resetBtn.addActionListener(e -> resetPassword());
        deleteBtn.addActionListener(e -> deleteUser());
        clearBtn.addActionListener(e -> clearForm());
        table.getSelectionModel().addListSelectionListener(e -> loadSelectedRow());

        loadUsers();
    }

    private void loadUsers() {
        tableModel.setRowCount(0);
        try (Connection conn = DatabaseManager.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT id, username, full_name, role FROM users")) {
            while (rs.next()) {
                tableModel.addRow(new Object[]{
                        rs.getInt("id"), rs.getString("username"),
                        rs.getString("full_name"), rs.getString("role")
                });
            }
        } catch (SQLException e) { e.printStackTrace(); }
    }

    private void addUser() {
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());
        String fullName = fullNameField.getText().trim();
        String role = (String) roleCombo.getSelectedItem();

        if (username.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Username and password required!");
            return;
        }

        String error = PasswordUtil.validate(password);
        if (error != null) {
            JOptionPane.showMessageDialog(this, error);
            return;
        }

        // Admin-chosen passwords are temporary: the user must replace it at first login
        try {
            DatabaseManager.getInstance().createUser(username, password, fullName, role, true);
            JOptionPane.showMessageDialog(this, "User added! They will be asked to change the password at first login.");
            clearForm();
            loadUsers();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }

    private void resetPassword() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a user!");
            return;
        }
        String newPass = new String(passwordField.getPassword());
        if (newPass.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter new password!");
            return;
        }
        String error = PasswordUtil.validate(newPass);
        if (error != null) {
            JOptionPane.showMessageDialog(this, error);
            return;
        }
        int id = (int) tableModel.getValueAt(row, 0);
        try {
            DatabaseManager.getInstance().setPassword(id, newPass, true);
            passwordField.setText("");
            JOptionPane.showMessageDialog(this, "Password reset! The user must change it at next login.");
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }

    private void deleteUser() {
        int row = table.getSelectedRow();
        if (row < 0) return;

        int id = (int) tableModel.getValueAt(row, 0);
        String username = tableModel.getValueAt(row, 1).toString();

        if (id == Session.getCurrentUser().getId()) {
            JOptionPane.showMessageDialog(this, "You cannot delete yourself!");
            return;
        }

        try {
            if ("ADMIN".equals(tableModel.getValueAt(row, 3))
                    && DatabaseManager.getInstance().countAdmins() <= 1) {
                JOptionPane.showMessageDialog(this, "Cannot delete the last administrator!");
                return;
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
            return;
        }

        if (JOptionPane.showConfirmDialog(this, "Delete user '" + username + "'?",
                "Confirm", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;

        try (Connection conn = DatabaseManager.getInstance().getConnection();
             PreparedStatement pstmt = conn.prepareStatement("DELETE FROM users WHERE id=?")) {
            pstmt.setInt(1, id);
            pstmt.executeUpdate();
            loadUsers();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Error: " + e.getMessage());
        }
    }

    private void loadSelectedRow() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        usernameField.setText(tableModel.getValueAt(row, 1).toString());
        fullNameField.setText(tableModel.getValueAt(row, 2) != null ?
                tableModel.getValueAt(row, 2).toString() : "");
        roleCombo.setSelectedItem(tableModel.getValueAt(row, 3).toString());
        passwordField.setText("");
    }

    private void clearForm() {
        usernameField.setText(""); passwordField.setText("");
        fullNameField.setText(""); roleCombo.setSelectedIndex(0);
        table.clearSelection();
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