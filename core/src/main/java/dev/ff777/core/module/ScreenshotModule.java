package dev.ff777.core.module;

import dev.ff777.core.module.setting.BoolSetting;
import dev.ff777.core.render.Canvas;
import dev.ff777.core.render.Theme;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * After the game saves a screenshot (F2): a small preview in the corner and, if wanted, the image put on the
 * clipboard. New files are noticed by looking at the screenshots folder once a second, so every version works the
 * same way without hooking the game's screenshot code.
 * <p>Minecraft runs Java with {@code java.awt.headless=true}, so the image cannot go through Java's clipboard; it is
 * handed to the system's own tool instead (PowerShell on Windows, osascript on macOS, wl-copy or xclip on Linux).
 */
public final class ScreenshotModule extends Module {
	private static final Logger LOG = Logger.getLogger("FF777");
	private static final long PREVIEW_NANOS = 4_000_000_000L;
	private static final long SCAN_NANOS = 1_000_000_000L;

	private final BoolSetting preview = setting(new BoolSetting("preview", true));
	private final BoolSetting clipboard = setting(new BoolSetting("clipboard", true));

	private File folder;
	private long newestSeen = -1;
	private long lastScan;
	private File latest;
	private long latestAt;
	private volatile String status;

	public ScreenshotModule() {
		super("screenshot", Category.UTILITY, true);
	}

	public void setFolder(File folder) {
		this.folder = folder;
	}

	public File folder() {
		return folder;
	}

	/** Looks for new screenshots at most once a second. */
	public void poll(long nowNanos) {
		if (folder == null || !isActive() || nowNanos - lastScan < SCAN_NANOS) {
			return;
		}
		lastScan = nowNanos;
		File[] files = folder.listFiles();
		if (files == null) {
			if (newestSeen < 0) {
				newestSeen = 0;
			}
			return;
		}
		File newest = null;
		long newestTime = newestSeen;
		for (File f : files) {
			if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(".png") && f.lastModified() > newestTime) {
				newest = f;
				newestTime = f.lastModified();
			}
		}
		if (newestSeen < 0) {
			// First look: whatever is already there is old.
			newestSeen = Math.max(0, newestTime);
			return;
		}
		if (newest != null) {
			newestSeen = newestTime;
			latest = newest;
			latestAt = nowNanos;
			status = null;
			if (clipboard.on()) {
				copyAsync(newest);
			}
		}
	}

	/** The screenshot to preview right now, or null. */
	public File previewFile(long nowNanos) {
		if (!isActive() || !preview.on() || latest == null || nowNanos - latestAt > PREVIEW_NANOS) {
			return null;
		}
		return latest;
	}

	/** Draws the preview card in the top-right corner. */
	public void render(Canvas canvas, long nowNanos, String savedText, String copiedText) {
		File file = previewFile(nowNanos);
		if (file == null) {
			return;
		}
		int w = Math.min(160, canvas.width() / 4);
		int h = w * 9 / 16;
		int x = canvas.width() - w - 8;
		int y = 8;
		int lines = canvas.lineHeight() + 2;
		canvas.rect(x - 3, y - 3, w + 6, h + 6 + lines * 2, Theme.withAlpha(Theme.BLUE_900, 0xDD));
		canvas.rect(x - 3, y - 3, 2, h + 6 + lines * 2, Theme.GOLD_500);
		if (!canvas.image(file, x, y, w, h)) {
			canvas.rect(x, y, w, h, Theme.withAlpha(Theme.WHITE, 0x22));
		}
		canvas.text(canvas.fit(savedText, w), x, y + h + 3, Theme.WHITE, false);
		String s = status;
		if (s != null) {
			canvas.text(canvas.fit("copied".equals(s) ? copiedText : s, w), x, y + h + 3 + lines, Theme.BLUE_300, false);
		}
	}

	private void copyAsync(final File file) {
		Thread t = new Thread(new Runnable() {
			@Override
			public void run() {
				try {
					status = copyImage(file) ? "copied" : null;
				} catch (Exception e) {
					LOG.log(Level.FINE, "Could not copy the screenshot to the clipboard", e);
					status = null;
				}
			}
		}, "FF777 screenshot clipboard");
		t.setDaemon(true);
		t.start();
	}

	/** Puts the PNG on the system clipboard with the OS's own tool. Returns false when no tool is available. */
	static boolean copyImage(File file) throws IOException, InterruptedException {
		List<String> cmd = clipboardCommand(System.getProperty("os.name", ""), file.getAbsolutePath(), linuxTool());
		if (cmd == null) {
			return false;
		}
		ProcessBuilder pb = new ProcessBuilder(cmd);
		pb.redirectErrorStream(true);
		if (cmd.get(0).equals("wl-copy")) {
			pb.redirectInput(file);
		}
		Process p = pb.start();
		p.getOutputStream().close();
		drain(p);
		return p.waitFor() == 0;
	}

	/** The command that copies the image at {@code path}, or null. Paths go in as arguments, never through a shell. */
	static List<String> clipboardCommand(String osName, String path, String linuxTool) {
		String os = osName.toLowerCase(Locale.ROOT);
		List<String> cmd = new ArrayList<String>();
		if (os.contains("win")) {
			// The path is passed as a script argument ($args[0]), so no quoting of user text is needed.
			cmd.add("powershell");
			cmd.add("-NoProfile");
			cmd.add("-NonInteractive");
			cmd.add("-STA");
			cmd.add("-Command");
			cmd.add("& { Add-Type -AssemblyName System.Windows.Forms; Add-Type -AssemblyName System.Drawing; "
				+ "$img = [System.Drawing.Image]::FromFile($args[0]); [System.Windows.Forms.Clipboard]::SetImage($img); $img.Dispose() }");
			cmd.add(path);
			return cmd;
		}
		if (os.contains("mac")) {
			cmd.add("osascript");
			cmd.add("-e");
			cmd.add("on run argv");
			cmd.add("-e");
			cmd.add("set the clipboard to (read (POSIX file (item 1 of argv)) as \u00ABclass PNGf\u00BB)");
			cmd.add("-e");
			cmd.add("end run");
			cmd.add(path);
			return cmd;
		}
		if ("wl-copy".equals(linuxTool)) {
			cmd.add("wl-copy");
			cmd.add("--type");
			cmd.add("image/png");
			return cmd;
		}
		if ("xclip".equals(linuxTool)) {
			cmd.add("xclip");
			cmd.add("-selection");
			cmd.add("clipboard");
			cmd.add("-t");
			cmd.add("image/png");
			cmd.add("-i");
			cmd.add(path);
			return cmd;
		}
		return null;
	}

	private static String linuxTool() {
		if (System.getenv("WAYLAND_DISPLAY") != null && onPath("wl-copy")) {
			return "wl-copy";
		}
		return onPath("xclip") ? "xclip" : null;
	}

	private static boolean onPath(String tool) {
		String path = System.getenv("PATH");
		if (path == null) {
			return false;
		}
		for (String dir : path.split(File.pathSeparator)) {
			if (new File(dir, tool).canExecute()) {
				return true;
			}
		}
		return false;
	}

	private static void drain(Process p) throws IOException {
		byte[] buf = new byte[1024];
		java.io.InputStream in = p.getInputStream();
		while (in.read(buf) >= 0) {
			// discard
		}
	}
}
