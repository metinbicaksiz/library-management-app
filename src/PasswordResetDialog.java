import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;

// Lets an admin who forgot their password set a new one by confirming the school's recovery email
public class PasswordResetDialog extends JDialog {
    public static final String RECOVERY_EMAIL = "metin@gobindsarvar.ca";
    private static final int MAX_ATTEMPTS = 3;

    private final JTextField usernameField = new JTextField(18);
    private final JTextField emailField = new JTextField(18);
    private int attempts;
    private boolean reset;

    public PasswordResetDialog(Window owner, String username) {
        super(owner, "Reset Admin Password", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel info = new JLabel("<html>Enter the admin username and the<br>recovery email address to reset the password.</html>");
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        panel.add(info, gbc);
        gbc.gridwidth = 1;

        usernameField.setText(username == null ? "" : username.trim());
        gbc.gridx = 0; gbc.gridy = 1; panel.add(new JLabel("Admin Username:"), gbc);
        gbc.gridx = 1; panel.add(usernameField, gbc);
        gbc.gridx = 0; gbc.gridy = 2; panel.add(new JLabel("Recovery Email:"), gbc);
        gbc.gridx = 1; panel.add(emailField, gbc);

        JButton continueBtn = new JButton("Continue");
        gbc.gridx = 0; gbc.gridy = 3; gbc.gridwidth = 2;
        panel.add(continueBtn, gbc);

        continueBtn.addActionListener(e -> verify());
        emailField.addActionListener(e -> verify());

        add(panel);
        pack();
        setLocationRelativeTo(owner);
    }

    private void verify() {
        String username = usernameField.getText().trim();
        String email = emailField.getText().trim();

        User admin;
        try {
            admin = DatabaseManager.getInstance().findAdmin(username);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Database error: " + e.getMessage());
            return;
        }

        if (admin == null || !RECOVERY_EMAIL.equalsIgnoreCase(email)) {
            attempts++;
            if (attempts >= MAX_ATTEMPTS) {
                JOptionPane.showMessageDialog(this, "Too many incorrect attempts.",
                        "Reset Failed", JOptionPane.ERROR_MESSAGE);
                dispose();
            } else {
                JOptionPane.showMessageDialog(this, "The username or recovery email is incorrect.",
                        "Reset Failed", JOptionPane.ERROR_MESSAGE);
            }
            return;
        }

        if (ChangePasswordDialog.prompt(this, admin, null)) {
            reset = true;
            JOptionPane.showMessageDialog(this, "Password reset. You can now log in with your new password.");
            dispose();
        }
    }

    // Shows the dialog; returns true if a password was reset
    public static boolean prompt(Window owner, String username) {
        PasswordResetDialog dialog = new PasswordResetDialog(owner, username);
        dialog.setVisible(true);
        return dialog.reset;
    }
}
