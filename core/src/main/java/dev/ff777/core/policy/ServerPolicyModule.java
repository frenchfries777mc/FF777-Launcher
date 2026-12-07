package dev.ff777.core.policy;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.ff777.core.FF777Core;
import dev.ff777.core.Lang;
import dev.ff777.core.module.Category;
import dev.ff777.core.module.InfoProvider;
import dev.ff777.core.module.Module;
import dev.ff777.core.module.setting.BoolSetting;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Server rule presets: turns off modules that a server might not want while playing there.
 * <p>Built-in rules ship in {@code /ff777core/policy/presets.json}; players can add their own under
 * {@code "rules"} in this module's section of the config file. Turning this module off disables all rules.
 */
public final class ServerPolicyModule extends Module implements InfoProvider {
	public static final String ID = "serverpolicy";

	private final BoolSetting builtIn = setting(new BoolSetting("builtin", true));
	private final List<ServerRule> presets;
	private final List<ServerRule> userRules = new ArrayList<ServerRule>();

	public ServerPolicyModule() {
		this(loadPresets());
	}

	public ServerPolicyModule(List<ServerRule> presets) {
		super(ID, Category.UTILITY, true);
		this.presets = Collections.unmodifiableList(new ArrayList<ServerRule>(presets));
	}

	public List<ServerRule> presets() {
		return presets;
	}

	public List<ServerRule> userRules() {
		return Collections.unmodifiableList(userRules);
	}

	/** Rules that apply on {@code host} (normalized), user rules first. Empty when the module is off. */
	public List<ServerRule> rulesFor(String host) {
		List<ServerRule> out = new ArrayList<ServerRule>();
		if (!isActive() || host == null) {
			return out;
		}
		for (ServerRule rule : userRules) {
			if (rule.matches(host)) {
				out.add(rule);
			}
		}
		if (builtIn.on()) {
			for (ServerRule rule : presets) {
				if (rule.matches(host)) {
					out.add(rule);
				}
			}
		}
		return out;
	}

	/** Ids of the modules to suspend on {@code host}. This module itself can never be suspended. */
	public Set<String> disabledOn(String host) {
		Set<String> out = new LinkedHashSet<String>();
		for (ServerRule rule : rulesFor(host)) {
			out.addAll(rule.disable);
		}
		out.remove(ID);
		return out;
	}

	@Override
	public List<String> infoLines(FF777Core core) {
		Lang lang = core.lang();
		List<String> out = new ArrayList<String>();
		String host = core.currentHost();
		out.add(host == null ? lang.t("policy.info.noServer") : lang.t("policy.info.server", host));
		if (host != null) {
			List<ServerRule> rules = rulesFor(host);
			if (rules.isEmpty()) {
				out.add(lang.t("policy.info.noRule"));
			} else {
				for (ServerRule rule : rules) {
					out.add(lang.t("policy.info.rule", rule.name, lang.t(rule.builtIn ? "policy.origin.builtin" : "policy.origin.user")));
				}
				StringBuilder names = new StringBuilder();
				for (String id : disabledOn(host)) {
					Module module = core.modules().byId(id);
					if (module != null) {
						names.append(names.length() > 0 ? ", " : "").append(lang.t(module.nameKey()));
					}
				}
				out.add(lang.t("policy.info.off", names.length() > 0 ? names.toString() : "-"));
			}
		}
		out.add(lang.t("policy.info.count", presets.size(), userRules.size()));
		out.add(lang.t("policy.info.disclaimer"));
		return out;
	}

	@Override
	public void save(JsonObject json) {
		super.save(json);
		JsonArray rules = new JsonArray();
		for (ServerRule rule : userRules) {
			rules.add(rule.toJson());
		}
		json.add("rules", rules);
	}

	@Override
	public void load(JsonObject json) {
		super.load(json);
		JsonElement rules = json.get("rules");
		if (rules != null && rules.isJsonArray()) {
			userRules.clear();
			for (JsonElement element : rules.getAsJsonArray()) {
				ServerRule rule = ServerRule.fromJson(element, false);
				if (rule != null) {
					userRules.add(rule);
				}
			}
		}
	}

	static List<ServerRule> parsePresets(Reader reader) {
		List<ServerRule> out = new ArrayList<ServerRule>();
		JsonElement root = new JsonParser().parse(reader);
		if (root.isJsonObject() && root.getAsJsonObject().get("rules") != null && root.getAsJsonObject().get("rules").isJsonArray()) {
			for (JsonElement element : root.getAsJsonObject().getAsJsonArray("rules")) {
				ServerRule rule = ServerRule.fromJson(element, true);
				if (rule != null) {
					out.add(rule);
				}
			}
		}
		return out;
	}

	private static List<ServerRule> loadPresets() {
		InputStream in = ServerPolicyModule.class.getResourceAsStream("/ff777core/policy/presets.json");
		if (in == null) {
			return Collections.emptyList();
		}
		try {
			Reader reader = new InputStreamReader(in, Charset.forName("UTF-8"));
			try {
				return parsePresets(reader);
			} finally {
				reader.close();
			}
		} catch (Exception e) {
			return Collections.emptyList();
		}
	}
}
