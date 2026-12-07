package dev.ff777.core.policy;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Modules to turn off while playing on certain servers.
 * <p>Built-in rules are FF777's own conservative defaults, written to keep players clear of trouble.
 * They are not statements by the servers; each server's own rules always take precedence.
 */
public final class ServerRule {
	public final String name;
	public final List<String> hosts;
	public final List<String> disable;
	public final boolean builtIn;

	public ServerRule(String name, List<String> hosts, List<String> disable, boolean builtIn) {
		this.name = name;
		this.hosts = Collections.unmodifiableList(new ArrayList<String>(hosts));
		this.disable = Collections.unmodifiableList(new ArrayList<String>(disable));
		this.builtIn = builtIn;
	}

	/** True when {@code host} (already normalized) is one of the rule's hosts or a subdomain of one. */
	public boolean matches(String host) {
		if (host == null) {
			return false;
		}
		for (String h : hosts) {
			String base = h.startsWith("*.") ? h.substring(2) : h;
			if (host.equals(base) || host.endsWith("." + base)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Normalizes a server address as typed by the player: lowercase, no port, no trailing dot.
	 * Returns null for an empty address.
	 */
	public static String normalizeHost(String address) {
		if (address == null) {
			return null;
		}
		String a = address.trim().toLowerCase(Locale.ROOT);
		if (a.startsWith("[")) {
			int end = a.indexOf(']');
			a = end > 0 ? a.substring(1, end) : a.substring(1);
		} else if (a.indexOf(':') == a.lastIndexOf(':') && a.indexOf(':') >= 0) {
			a = a.substring(0, a.indexOf(':'));
		}
		while (a.endsWith(".")) {
			a = a.substring(0, a.length() - 1);
		}
		return a.isEmpty() ? null : a;
	}

	/** Reads a rule; returns null when it has no usable host or module. */
	public static ServerRule fromJson(JsonElement element, boolean builtIn) {
		if (element == null || !element.isJsonObject()) {
			return null;
		}
		JsonObject json = element.getAsJsonObject();
		List<String> hosts = new ArrayList<String>();
		for (String host : strings(json.get("hosts"))) {
			String normalized = normalizeHost(host.startsWith("*.") ? host.substring(2) : host);
			if (normalized != null && normalized.indexOf('.') > 0) {
				hosts.add(normalized);
			}
		}
		List<String> disable = strings(json.get("disable"));
		if (hosts.isEmpty() || disable.isEmpty()) {
			return null;
		}
		String name = json.has("name") && json.get("name").isJsonPrimitive() ? json.get("name").getAsString() : hosts.get(0);
		return new ServerRule(name, hosts, disable, builtIn);
	}

	public JsonObject toJson() {
		JsonObject json = new JsonObject();
		json.addProperty("name", name);
		JsonArray h = new JsonArray();
		for (String host : hosts) {
			h.add(new com.google.gson.JsonPrimitive(host));
		}
		json.add("hosts", h);
		JsonArray d = new JsonArray();
		for (String id : disable) {
			d.add(new com.google.gson.JsonPrimitive(id));
		}
		json.add("disable", d);
		return json;
	}

	private static List<String> strings(JsonElement element) {
		List<String> out = new ArrayList<String>();
		if (element != null && element.isJsonArray()) {
			for (JsonElement e : element.getAsJsonArray()) {
				if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() && !e.getAsString().trim().isEmpty()) {
					out.add(e.getAsString().trim());
				}
			}
		}
		return out;
	}
}
