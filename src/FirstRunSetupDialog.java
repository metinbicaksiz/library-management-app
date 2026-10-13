import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

// Shown when the database has no users: creates the first administrator account
public class FirstRunSetupDialog extends JDialog {
    private final JTextField usernameField = new JTextField(15);
    private final JTextField fullNameField = new JTextField(15);
    private final JPasswordField passwordField = new JPasswordField(15);
    private final JPasswordField confirmField = new JPasswordField(15);
    private boolean created;

    public FirstRunSetupDialog() {
        super((Frame) null, "GSS Library - First-Time Setup", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel info = new JLabel("<html>Create the administrator account.<br>" +
                "Password: at least " + PasswordUtil.MIN_LENGTH +
                " characters, with a letter and a digit.</html>");
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        panel.add(info, gbc);
        gbc.gridwidth = 1;

        addRow(panel, gbc, 1, "Username:", usernameField);
        addRow(panel, gbc, 2, "Full Name:", fullNameField);
        addRow(panel, gbc, 3, "Password:", passwordField);
        addRow(panel, gbc, 4, "Confirm:", confirmField);

        JButton createBtn = new JButton("Create Admin");
        gbc.gridx = 0; gbc.gridy = 5; gbc.gridwidth = 2;
        panel.add(createBtn, gbc);

        createBtn.addActionListener(e -> create());
        confirmField.addActionListener(e -> create());

        add(panel);
        pack();
        setLocationRelativeTo(null);
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int y, String label, JComponent field) {
        gbc.gridx = 0; gbc.gridy = y;
        panel.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        panel.add(field, gbc);
    }

    private void create() {
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());
        String confirm = new String(confirmField.getPassword());

        if (username.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Username is required!");
            return;
        }
        String error = PasswordUtil.validate(password);
        if (error != null) {
            JOptionPane.showMessageDialog(this, error);
            return;
        }
        if (!password.equals(confirm)) {
            JOptionPane.showMessageDialog(this, "Passwords do not match!");
            return;
        }

        try {
            DatabaseManager.getInstance().createUser(username, password,
                    fullNameField.getText().trim(), "ADMIN", false);
            created = true;
            dispose();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Could not create user: " + e.getMessage());
        }
    }

    // Shows the dialog; returns true if an admin account was created
    public static boolean showSetup() {
        FirstRunSetupDialog dialog = new FirstRunSetupDialog();
        dialog.setVisible(true);
        return dialog.created;
    }
}
