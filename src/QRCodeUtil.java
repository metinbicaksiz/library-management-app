import com.google.zxing.*;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeWriter;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.util.UUID;
import javax.imageio.ImageIO;

public class QRCodeUtil {

    public static String generateBookCode() {
        // Format: BK-XXXXXXXX
        return "GSS-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    public static BufferedImage generateQRImage(String text, int size) throws Exception {
        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix matrix = writer.encode(text, BarcodeFormat.QR_CODE, size, size);
        return MatrixToImageWriter.toBufferedImage(matrix);
    }

    public static void saveQRToFile(String text, String filePath, int size) throws Exception {
        QRCodeWriter writer = new QRCodeWriter();
        BitMatrix matrix = writer.encode(text, BarcodeFormat.QR_CODE, size, size);
        Path path = new File(filePath).toPath();
        MatrixToImageWriter.writeToPath(matrix, "PNG", path);
    }

    public static String decodeQRImage(BufferedImage image) {
        try {
            LuminanceSource source = new BufferedImageLuminanceSource(image);
            BinaryBitmap bitmap = new BinaryBitmap(new HybridBinarizer(source));
            Result result = new MultiFormatReader().decode(bitmap);
            return result.getText();
        } catch (Exception e) {
            return null;
        }
    }

    public static String decodeQRFromFile(File file) {
        try {
            BufferedImage image = ImageIO.read(file);
            return decodeQRImage(image);
        } catch (Exception e) {
            return null;
        }
    }
}