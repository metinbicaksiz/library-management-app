import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

// Forces a user to choose a new password (after a reset or a migrated plaintext password)
public class ChangePasswordDialog extends JDialog {
    private final User user;
    private final String currentPassword;
    private final JPasswordField passwordField = new JPasswordField(15);
    private final JPasswordField confirmField = new JPasswordField(15);
    private boolean changed;

    public ChangePasswordDialog(Window owner, User user, String currentPassword) {
        super(owner, "Change Password", ModalityType.APPLICATION_MODAL);
        this.user = user;
        this.currentPassword = currentPassword;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel info = new JLabel("<html>You must set a new password before continuing.<br>" +
                "At least " + PasswordUtil.MIN_LENGTH + " characters, with a letter and a digit.</html>");
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        panel.add(info, gbc);
        gbc.gridwidth = 1;

        gbc.gridx = 0; gbc.gridy = 1; panel.add(new JLabel("New Password:"), gbc);
        gbc.gridx = 1; panel.add(passwordField, gbc);
        gbc.gridx = 0; gbc.gridy = 2; panel.add(new JLabel("Confirm:"), gbc);
        gbc.gridx = 1; panel.add(confirmField, gbc);

        JButton saveBtn = new JButton("Save");
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        panel.add(saveBtn, gbc);

        saveBtn.addActionListener(e -> save());
        confirmField.addActionListener(e -> save());

        add(panel);
        pack();
        setLocationRelativeTo(owner);
    }

    private void save() {
        String password = new String(passwordField.getPassword());
        String confirm = new String(confirmField.getPassword());

        String error = PasswordUtil.validate(password);
        if (error != null) {
            JOptionPane.showMessageDialog(this, error);
            return;
        }
        if (!password.equals(confirm)) {
            JOptionPane.showMessageDialog(this, "Passwords do not match!");
            return;
        }
        if (password.equals(currentPassword)) {
            JOptionPane.showMessageDialog(this, "New password must be different from the current one!");
            return;
        }

        try {
            DatabaseManager.getInstance().setPassword(user.getId(), password, false);
            user.setMustChangePassword(false);
            changed = true;
            dispose();
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Could not change password: " + e.getMessage());
        }
    }

    // Shows the dialog; returns true if the password was changed
    public static boolean prompt(Window owner, User user, String currentPassword) {
        ChangePasswordDialog dialog = new ChangePasswordDialog(owner, user, currentPassword);
        dialog.setVisible(true);
        return dialog.changed;
    }
}
