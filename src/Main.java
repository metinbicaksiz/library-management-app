import javax.swing.*;
import java.awt.*;
import java.util.Enumeration;

public class Main {
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            setUIFont(new Font("Segoe UI Emoji", Font.PLAIN, 13));
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Initialize database
        DatabaseManager.getInstance().initializeDatabase();

        // Load dummy data only if database is empty
        DummyDataLoader.loadIfEmpty();

        SwingUtilities.invokeLater(() -> {
            // No built-in accounts: the first run must create an administrator
            if (!DatabaseManager.getInstance().hasUsers() && !FirstRunSetupDialog.showSetup()) {
                System.exit(0);
            }
            new LoginFrame().setVisible(true);
        });
    }

    public static void setUIFont(Font font) {
        Enumeration<Object> keys = UIManager.getDefaults().keys();
        while (keys.hasMoreElements()) {
            Object key = keys.nextElement();
            Object value = UIManager.get(key);
            if (value instanceof Font) {
                UIManager.put(key, font);
            }
        }
    }
}