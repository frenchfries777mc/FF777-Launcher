package dev.ff777.launcher.app;

import dev.ff777.launcher.FF777Launcher;
import dev.ff777.launcher.LauncherHome;
import dev.ff777.launcher.auth.AccountManager;
import dev.ff777.launcher.app.ui.Theme;
import dev.ff777.launcher.util.OsInfo;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import dev.ff777.launcher.BuildInfo;
import dev.ff777.launcher.update.Updater;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Entry point of the graphical launcher. */
public final class LauncherApp {
    private LauncherApp() {
    }

    public static void main(String[] args) {
        if (System.getProperty("java.net.useSystemProxies") == null) System.setProperty("java.net.useSystemProxies", "true");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        OsInfo os = OsInfo.current();
        LauncherHome home = LauncherHome.detect(os);
        if (handOver(home, args)) return;
        Path settingsFile = home.root.resolve("launcher-settings.json");
        AppSettings settings = AppSettings.load(settingsFile);
        I18n.setLanguage(settings.language);

        SwingUtilities.invokeLater(() -> {
            Theme.install("dark".equals(settings.theme));
            // Standard dialogs (confirmations, errors) follow the launcher's language, not the system's.
            for (String key : new String[]{"ok", "cancel", "yes", "no"}) {
                javax.swing.UIManager.put("OptionPane." + key + "ButtonText", I18n.t("dialog." + key));
            }
            dev.ff777.launcher.app.ui.KeyboardFocus.install();
            if (os.family == OsInfo.Family.LINUX) {
                // FlatLaf's own title bar looks the same on every Linux desktop.
                JFrame.setDefaultLookAndFeelDecorated(true);
                JDialog.setDefaultLookAndFeelDecorated(true);
            }
            AccountManager accounts;
            try {
                accounts = AccountManager.official(home, os);
            } catch (IOException | RuntimeException e) {
                accounts = null; // Sign-in is unavailable; the window still opens and says so.
            }
            AppController controller = new AppController(new FF777Launcher(home, os), accounts, settings, settingsFile);
            MainWindow window = new MainWindow(controller);
            window.setVisible(true);
        });
    }

    /**
     * Starts a newer, signature-checked launcher version unpacked by the updater (see {@link Updater}) and returns
     * true, or returns false to go on with this version. If the new version fails within a few seconds, it is marked
     * as broken and this version starts instead, so a bad update never locks the player out.
     */
    private static boolean handOver(LauncherHome home, String[] args) {
        if ("1".equals(System.getenv("FF777_NO_HANDOVER"))) return false;
        // A version that fails is marked and the next newest one is tried; after three, this version starts.
        for (int attempt = 0; attempt < 3; attempt++) {
            Path version = Updater.installedNewer(home, BuildInfo.VERSION);
            if (version == null) return false;
            try {
                if (start(version, args)) return true;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            } catch (IOException | RuntimeException e) {
                // Marked as failed below.
            }
            Updater.markFailed(version);
        }
        return false;
    }

    /** Starts the launcher in {@code version}; false if it ended with an error within a few seconds. */
    private static boolean start(Path version, String[] args) throws IOException, InterruptedException {
        Path java = Path.of(System.getProperty("java.home"), "bin", File.separatorChar == '\\' ? "javaw.exe" : "java");
        if (!Files.isRegularFile(java)) java = Path.of(System.getProperty("java.home"), "bin", "java");
        List<String> command = new ArrayList<>();
        command.add(java.toString());
        command.add("-cp");
        command.add(version.resolve("lib").toAbsolutePath() + File.separator + "*");
        command.add(LauncherApp.class.getName());
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command).inheritIO();
        builder.environment().put("FF777_NO_HANDOVER", "1");
        Process process = builder.start();
        return !(process.waitFor(6, TimeUnit.SECONDS) && process.exitValue() != 0);
    }
}
