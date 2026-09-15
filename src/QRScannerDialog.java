import org.bytedeco.javacv.Java2DFrameConverter;
import org.bytedeco.javacv.OpenCVFrameGrabber;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

public class QRScannerDialog extends JDialog {
    private OpenCVFrameGrabber grabber;
    private String scannedCode = null;
    private volatile boolean scanning = true;
    private JLabel videoLabel;
    private JLabel statusLabel;
    private Thread captureThread;
    private int cameraIndex = 0;

    public QRScannerDialog(Component parent) {
        // Use fully qualified java.awt.Frame to avoid conflict with org.bytedeco.javacv.Frame
        super(SwingUtilities.getWindowAncestor(parent) instanceof java.awt.Frame
                        ? (java.awt.Frame) SwingUtilities.getWindowAncestor(parent) : null,
                "Scan QR Code", true);
        setLayout(new BorderLayout());
        setSize(700, 600);
        setLocationRelativeTo(parent);

        // Video display label
        videoLabel = new JLabel("Initializing camera...", SwingConstants.CENTER);
        videoLabel.setPreferredSize(new Dimension(640, 480));
        videoLabel.setBackground(Color.BLACK);
        videoLabel.setOpaque(true);
        videoLabel.setForeground(Color.WHITE);
        add(videoLabel, BorderLayout.CENTER);

        // Bottom panel with controls
        JPanel bottomPanel = new JPanel(new FlowLayout());
        statusLabel = new JLabel("Point QR code at camera...");
        statusLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));

        JButton switchCamBtn = new JButton("🔄 Switch Camera");
        JButton manualBtn = new JButton("Enter Manually");
        JButton uploadBtn = new JButton("Upload Image");
        JButton cancelBtn = new JButton("Cancel");

        bottomPanel.add(statusLabel);
        bottomPanel.add(switchCamBtn);
        bottomPanel.add(uploadBtn);
        bottomPanel.add(manualBtn);
        bottomPanel.add(cancelBtn);
        add(bottomPanel, BorderLayout.SOUTH);

        // Button listeners
        switchCamBtn.addActionListener(e -> switchCamera());

        manualBtn.addActionListener(e -> {
            String code = JOptionPane.showInputDialog(this, "Enter book code:");
            if (code != null && !code.trim().isEmpty()) {
                scannedCode = code.trim();
                closeScanner();
            }
        });

        cancelBtn.addActionListener(e -> closeScanner());

        uploadBtn.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                    "Image Files", "png", "jpg", "jpeg", "bmp", "gif"));
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                String result = QRCodeUtil.decodeQRFromFile(fc.getSelectedFile());
                if (result != null) {
                    scannedCode = result;
                    closeScanner();
                } else {
                    JOptionPane.showMessageDialog(this, "Could not read QR code!");
                }
            }
        });

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                closeScanner();
            }
        });

        // Start camera in background
        startCamera();
    }

    private String getCameraName() {
        return cameraIndex == 0 ? "PC" : "QRScanner";
    }

    private void startCamera() {
        captureThread = new Thread(() -> {
            try {
                grabber = new OpenCVFrameGrabber(cameraIndex);  // uses cameraIndex
                grabber.setImageWidth(640);
                grabber.setImageHeight(480);
                grabber.start();

                Java2DFrameConverter converter = new Java2DFrameConverter();

                int frameCount = 0;
                while (scanning) {
                    // Use fully qualified name to avoid Frame conflict
                    org.bytedeco.javacv.Frame frame = grabber.grab();
                    if (frame == null) continue;

                    BufferedImage img = converter.convert(frame);
                    if (img == null) continue;

                    // Display frame
                    final BufferedImage displayImg = img;
                    SwingUtilities.invokeLater(() -> {
                        if (videoLabel != null) {
                            videoLabel.setText("");
                            videoLabel.setIcon(new ImageIcon(displayImg));
                        }
                    });

                    // Try to decode QR every 5 frames (~5 times per second)
                    frameCount++;
                    if (frameCount % 5 == 0) {
                        String result = QRCodeUtil.decodeQRImage(img);
                        if (result != null) {
                            scannedCode = result;
                            SwingUtilities.invokeLater(() -> {
                                Toolkit.getDefaultToolkit().beep();
                                statusLabel.setText("✓ Scanned: " + result);
                                statusLabel.setForeground(new Color(40, 100, 40));
                            });
                            Thread.sleep(800);
                            closeScanner();
                            break;
                        }
                    }

                    Thread.sleep(30);  // ~30 FPS
                }
            } catch (InterruptedException e) {
                // Normal closure
            } catch (Exception e) {
                e.printStackTrace();
                SwingUtilities.invokeLater(() -> {
                    videoLabel.setIcon(null);
                    videoLabel.setText("<html><center>Camera error (" + getCameraName() + "):<br>" +
                            e.getMessage() + "<br><br>Use 'Switch Camera', 'Upload Image', or 'Enter Manually'</center></html>");
                });
            }
        });
        captureThread.setDaemon(true);
        captureThread.start();
    }

    private void switchCamera() {
        // Run in background thread so UI doesn't freeze
        new Thread(() -> {
            try {
                scanning = false;
                if (captureThread != null) {
                    captureThread.interrupt();
                    captureThread.join(1500); // Wait for thread to end
                }
                if (grabber != null) {
                    grabber.stop();
                    grabber.release();
                    grabber = null;
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            }

            // Toggle camera index between 0 and 1
            cameraIndex = (cameraIndex == 0) ? 1 : 0;
            scanning = true;

            SwingUtilities.invokeLater(() -> {
                videoLabel.setIcon(null);
                videoLabel.setText("Switching to " + getCameraName() + "...");
            });

            startCamera();
        }).start();
    }

    private void closeScanner() {
        scanning = false;
        if (captureThread != null) {
            captureThread.interrupt();
        }
        if (grabber != null) {
            try {
                grabber.stop();
                grabber.release();
            } catch (Exception e) {
                // Ignore
            }
        }
        dispose();
    }

    public String getScannedCode() {
        return scannedCode;
    }

    public static String showScanner(Component parent) {
        QRScannerDialog dialog = new QRScannerDialog(parent);
        dialog.setVisible(true);
        return dialog.getScannedCode();
    }
}