import javax.swing.*;
import java.awt.*;

public class LoginFrame extends JFrame {
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JComboBox<String> roleCombo;

    public LoginFrame() {
        setTitle("GSS Library Management - Login");
        setSize(420, 390);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(245, 245, 250));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 10, 8, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("<html>Gobind Sarvar School<br>Library Management System</html>");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        title.setForeground(new Color(40, 60, 120));
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        panel.add(title, gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 1; gbc.gridx = 0;
        panel.add(new JLabel("Login as:"), gbc);
        gbc.gridx = 1;
        roleCombo = new JComboBox<>(new String[]{"ADMIN", "LIBRARIAN"});
        panel.add(roleCombo, gbc);

        gbc.gridy = 2; gbc.gridx = 0;
        panel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        usernameField = new JTextField(15);
        panel.add(usernameField, gbc);

        gbc.gridy = 3; gbc.gridx = 0;
        panel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1;
        passwordField = new JPasswordField(15);
        panel.add(passwordField, gbc);

        JButton loginBtn = new JButton("Login");
        loginBtn.setBackground(new Color(40, 60, 120));
        loginBtn.setForeground(Color.BLUE);
        loginBtn.setFocusPainted(false);
        loginBtn.setFont(new Font("Segoe UI", Font.BOLD, 18));
        gbc.gridy = 4; gbc.gridx = 0; gbc.gridwidth = 2;
        panel.add(loginBtn, gbc);

        JButton forgotBtn = new JButton("Forgot admin password?");
        forgotBtn.setBorderPainted(false);
        forgotBtn.setContentAreaFilled(false);
        forgotBtn.setFocusPainted(false);
        forgotBtn.setForeground(new Color(40, 60, 120));
        forgotBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        gbc.gridy = 5;
        panel.add(forgotBtn, gbc);
        forgotBtn.addActionListener(e -> {
            if (PasswordResetDialog.prompt(this, usernameField.getText())) {
                roleCombo.setSelectedItem("ADMIN");
                passwordField.requestFocusInWindow();
            }
        });

        add(panel);

        loginBtn.addActionListener(e -> doLogin());
        passwordField.addActionListener(e -> doLogin());
    }

    private void doLogin() {
        String user = usernameField.getText();
        String pass = new String(passwordField.getPassword());
        String selectedRole = (String) roleCombo.getSelectedItem();

        DatabaseManager.AuthResult result = DatabaseManager.getInstance().authenticate(user, pass);
        passwordField.setText("");

        switch (result.status) {
            case LOCKED -> {
                long minutes = Math.max(1, (result.lockedUntil - System.currentTimeMillis() + 59_999) / 60_000);
                JOptionPane.showMessageDialog(this,
                        "Too many failed attempts. Account locked for " + minutes + " minute(s).",
                        "Account Locked", JOptionPane.ERROR_MESSAGE);
                return;
            }
            case ERROR -> {
                JOptionPane.showMessageDialog(this, "Login failed due to a database error.",
                        "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            case INVALID -> {
                JOptionPane.showMessageDialog(this, "Invalid credentials!",
                        "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            default -> { }
        }
        User authUser = result.user;

        if (!authUser.getRole().equals(selectedRole)) {
            JOptionPane.showMessageDialog(this,
                    "You don't have " + selectedRole + " access!",
                    "Access Denied", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (authUser.mustChangePassword() && !ChangePasswordDialog.prompt(this, authUser, pass)) {
            JOptionPane.showMessageDialog(this, "You must change your password to log in.",
                    "Password Change Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Session.setCurrentUser(authUser);
        new MainFrame().setVisible(true);
        dispose();
    }
}