import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class UIHelper {

    public static final Font EMOJI_FONT = new Font("Segoe UI Emoji", Font.PLAIN, 13);

    /**
     * Creates a styled button that properly displays custom colors on Windows
     */
    public static JButton createButton(String text, Color bgColor) {
        JButton btn = new JButton(text);
        btn.setFont(EMOJI_FONT);
        btn.setBackground(bgColor);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setBorder(new EmptyBorder(8, 16, 8, 16));
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }

    /**
     * Style an existing button properly
     */
    public static void styleButton(JButton btn, Color bgColor) {
        btn.setFont(EMOJI_FONT);
        btn.setBackground(bgColor);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setBorder(new EmptyBorder(8, 16, 8, 16));
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
    }

    /**
     * Wraps a panel with the library logo on its left and right sides
     */
    public static JPanel wrapWithLogos(JComponent content) {
        ImageIcon logoIcon = loadLogo("/logo.png", 100, 100);

        JLabel leftLogo = new JLabel(logoIcon);
        leftLogo.setHorizontalAlignment(SwingConstants.CENTER);
        leftLogo.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel rightLogo = new JLabel(logoIcon);
        rightLogo.setHorizontalAlignment(SwingConstants.CENTER);
        rightLogo.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel wrapper = new JPanel(new BorderLayout(10, 10));
        wrapper.add(leftLogo, BorderLayout.WEST);
        wrapper.add(content, BorderLayout.CENTER);
        wrapper.add(rightLogo, BorderLayout.EAST);
        return wrapper;
    }

    /**
     * Loads and resizes a logo image from the resources folder
     */
    public static ImageIcon loadLogo(String resourcePath, int width, int height) {
        try {
            java.net.URL imgUrl = UIHelper.class.getResource(resourcePath);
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
    private static ImageIcon createPlaceholderIcon(int width, int height) {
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
}