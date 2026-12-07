package id.ac.unp.chatnet.client;

import com.formdev.flatlaf.FlatLightLaf;
import id.ac.unp.chatnet.client.ui.LoginFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Entry point aplikasi client Java Swing ChatNet.
 */
public class ClientMain {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                FlatLightLaf.setup();
            } catch (Exception e) {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Exception ignored) {
                }
            }
            new LoginFrame().setVisible(true);
        });
    }
}
