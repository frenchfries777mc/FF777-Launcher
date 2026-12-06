package dev.ff777.launcher.app;

import dev.ff777.launcher.FF777Launcher;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.util.OsInfo;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.nio.file.Path;

/** Entry point of the graphical launcher. */
public final class LauncherApp {
    private LauncherApp() {
    }

    public static void main(String[] args) {
        if (System.getProperty("java.net.useSystemProxies") == null) System.setProperty("java.net.useSystemProxies", "true");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        OsInfo os = OsInfo.current();
        LauncherHome home = LauncherHome.detect(os);
        Path settingsFile = home.root.resolve("launcher-settings.json");
        AppSettings settings = AppSettings.load(settingsFile);
        I18n.setLanguage(settings.language);

        SwingUtilities.invokeLater(() -> {
            Theme.install();
            dev.ff777.launcher.app.ui.KeyboardFocus.install();
            if (os.family == OsInfo.Family.LINUX) {
                // FlatLaf's own title bar looks the same on every Linux desktop.
                JFrame.setDefaultLookAndFeelDecorated(true);
                JDialog.setDefaultLookAndFeelDecorated(true);
            }
            AppController controller = new AppController(new FF777Launcher(home, os), settings, settingsFile);
            MainWindow window = new MainWindow(controller);
            window.setVisible(true);
        });
    }
}
