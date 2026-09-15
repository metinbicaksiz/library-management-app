import javax.swing.*;
import java.awt.*;

public class MainFrame extends JFrame {

    public MainFrame() {
        User currentUser = Session.getCurrentUser();
        setTitle("Library Management System - " + currentUser.getRole() +
                " (" + currentUser.getFullName() + ")");
        setSize(1150, 720);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // Header panel showing user info
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBackground(new Color(40, 60, 120));
        headerPanel.setBorder(BorderFactory.createEmptyBorder(8, 15, 8, 15));

        JLabel welcomeLbl = new JLabel("Welcome, " + currentUser.getFullName() +
                " | Role: " + currentUser.getRole());
        welcomeLbl.setForeground(Color.WHITE);
        welcomeLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        headerPanel.add(welcomeLbl, BorderLayout.WEST);

        JButton logoutBtn = new JButton("Logout");
        logoutBtn.setFocusPainted(false);
        logoutBtn.addActionListener(e -> {
            Session.logout();
            new LoginFrame().setVisible(true);
            dispose();
        });
        headerPanel.add(logoutBtn, BorderLayout.EAST);

        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.setFont(new Font("Segoe UI", Font.PLAIN, 14));

        // Tabs visible to all roles
        tabbedPane.addTab("📚 Books", new BooksPanel());
        tabbedPane.addTab("👥 Members", new MembersPanel());
        tabbedPane.addTab("🔄 Issue/Return", new IssueReturnPanel());
        tabbedPane.addTab("📷 QR Scanner", new QRScannerPanel());

        // Admin-only tab
        if (currentUser.isAdmin()) {
            tabbedPane.addTab("⚙ User Management", new UserManagementPanel());
        }

        // Menu bar
        JMenuBar menuBar = new JMenuBar();
        JMenu fileMenu = new JMenu("File");
        JMenuItem logoutItem = new JMenuItem("Logout");
        JMenuItem exitItem = new JMenuItem("Exit");

        logoutItem.addActionListener(e -> {
            Session.logout();
            new LoginFrame().setVisible(true);
            dispose();
        });
        exitItem.addActionListener(e -> System.exit(0));

        fileMenu.add(logoutItem);
        fileMenu.add(exitItem);
        menuBar.add(fileMenu);
        setJMenuBar(menuBar);

        add(headerPanel, BorderLayout.NORTH);
        add(tabbedPane, BorderLayout.CENTER);
    }
}