package dev.ff777.core.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.ff777.core.module.Module;
import dev.ff777.core.module.ModuleManager;
import dev.ff777.core.widget.HudProfiles;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;

/**
 * Persists module state as JSON. Uses only Gson 2.2.4 API (the oldest version we run on).
 * A corrupt file is moved aside as a backup and defaults are used, so a bad edit never crashes the game.
 */
public final class ConfigStore {
	public static final int FORMAT_VERSION = 1;
	private static final Charset UTF8 = Charset.forName("UTF-8");

	private final File file;

	public ConfigStore(File file) {
		this.file = file;
	}

	public File file() {
		return file;
	}

	/** Returns a warning message when the file was unreadable, otherwise null. */
	public String load(ModuleManager modules) {
		return load(modules, null);
	}

	/** Like {@link #load(ModuleManager)}, also reading the HUD layout profiles when {@code profiles} is given. */
	public String load(ModuleManager modules, HudProfiles profiles) {
		if (!file.isFile()) {
			return null;
		}
		JsonObject root;
		try {
			Reader reader = new InputStreamReader(new FileInputStream(file), UTF8);
			try {
				JsonElement parsed = new JsonParser().parse(reader);
				if (!parsed.isJsonObject()) {
					throw new IllegalStateException("root is not an object");
				}
				root = parsed.getAsJsonObject();
			} finally {
				reader.close();
			}
		} catch (Exception e) {
			File backup = new File(file.getParentFile(), file.getName() + ".broken-" + System.currentTimeMillis());
			file.renameTo(backup);
			return "Config was unreadable and has been reset (backup: " + backup.getName() + "): " + e;
		}
		if (profiles != null) {
			try {
				profiles.load(root.get("hudProfiles"));
			} catch (RuntimeException ignored) {
				// Profiles are optional; the live layout still comes from the modules below.
			}
		}
		JsonElement section = root.get("modules");
		if (section == null || !section.isJsonObject()) {
			return null;
		}
		for (Map.Entry<String, JsonElement> entry : section.getAsJsonObject().entrySet()) {
			Module module = modules.byId(entry.getKey());
			if (module != null && entry.getValue().isJsonObject()) {
				try {
					module.load(entry.getValue().getAsJsonObject());
				} catch (RuntimeException ignored) {
					// One bad entry must not discard the rest of the settings.
				}
			}
		}
		return null;
	}

	public void save(ModuleManager modules) throws IOException {
		save(modules, null);
	}

	public void save(ModuleManager modules, HudProfiles profiles) throws IOException {
		JsonObject root = new JsonObject();
		root.addProperty("formatVersion", FORMAT_VERSION);
		JsonObject section = new JsonObject();
		for (Module module : modules.all()) {
			JsonObject json = new JsonObject();
			module.save(json);
			section.add(module.id(), json);
		}
		root.add("modules", section);
		if (profiles != null) {
			root.add("hudProfiles", profiles.save(modules.widgets()));
		}

		File parent = file.getAbsoluteFile().getParentFile();
		if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
			throw new IOException("Cannot create " + parent);
		}
		File temp = new File(parent, file.getName() + ".tmp");
		Writer writer = new OutputStreamWriter(new FileOutputStream(temp), UTF8);
		try {
			writer.write(new GsonBuilder().setPrettyPrinting().create().toJson(root));
		} finally {
			writer.close();
		}
		try {
			Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException atomicNotSupported) {
			Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
	}
}
