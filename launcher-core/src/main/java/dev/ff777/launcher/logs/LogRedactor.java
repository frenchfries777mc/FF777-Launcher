package dev.ff777.launcher.logs;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Removes personal and secret details from a game log before the player saves or shares it: access tokens and other
 * long secrets, JWTs, session ids, the {@code --username}/{@code --uuid}/{@code --accessToken} launch arguments, the
 * home folder in paths, e-mail addresses, UUIDs, IPv4 addresses (loopback stays, so "connecting to 127.0.0.1" still reads
 * well) and any extra names the caller passes (the player's profile names).
 *
 * <p>This is a safety net, not a guarantee: the player still sees the result before anything is uploaded.
 */
public final class LogRedactor {
    public static final String TOKEN = "<token>";
    public static final String NAME = "<name>";
    public static final String UUID_MARK = "<uuid>";
    public static final String EMAIL = "<email>";
    public static final String IP = "<ip>";
    public static final String HOME = "<home>";

    private static final Pattern JWT = Pattern.compile("\\beyJ[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]{5,}\\.[A-Za-z0-9_-]*");
    /** {@code --accessToken xyz}, {@code --uuid xyz}, {@code --username xyz}, {@code --xuid xyz}, {@code --clientId xyz}. */
    private static final Pattern ARGUMENT = Pattern.compile(
            "(--(?:accessToken|session|uuid|username|xuid|clientId|userProperties|profileProperties))(\\s+|=)(\\S+)",
            Pattern.CASE_INSENSITIVE);
    /** {@code token: xyz}, {@code accessToken=xyz}, {@code "access_token":"xyz"}, {@code Bearer xyz}. */
    private static final Pattern NAMED_SECRET = Pattern.compile(
            "(?i)((?:access_?token|refresh_?token|session_?id|sessionid|auth_?token|token|password|secret)[\"']?\\s*[:=]\\s*[\"']?)([^\\s\"',;}<>()]{6,})");
    private static final Pattern BEARER = Pattern.compile("(?i)(Bearer\\s+)([A-Za-z0-9._~+/=-]{8,})");
    /** Old-style session ids: {@code token:<hex>:<uuid>}. */
    private static final Pattern LEGACY_SESSION = Pattern.compile("token:[0-9a-fA-F]{16,}:[0-9a-fA-F-]{32,36}");
    private static final Pattern EMAIL_ADDRESS = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}");
    private static final Pattern UUID_TEXT = Pattern.compile(
            "\\b[0-9a-fA-F]{8}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{12}\\b");
    private static final Pattern IPV4 = Pattern.compile("(?<![\\d.])(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})(?![\\d.])");
    /** Windows and Unix home folders: {@code C:\Users\name}, {@code /home/name}, {@code /Users/name}. */
    private static final Pattern HOME_PATH = Pattern.compile(
            "(?i)([A-Z]:[\\\\/](?:Users|Documents and Settings)[\\\\/])([^\\\\/\\s\"']+)|(/(?:home|Users)/)([^/\\s\"']+)");

    private final List<Pattern> names = new ArrayList<>();
    private final String homeDir;

    /** {@code names}: player names and other words to hide (case-insensitive, whole words). */
    public LogRedactor(Collection<String> extraNames, String homeDir) {
        for (String n : extraNames) {
            if (n != null && n.strip().length() >= 3) {
                this.names.add(Pattern.compile("(?i)(?<![A-Za-z0-9_])" + Pattern.quote(n.strip()) + "(?![A-Za-z0-9_])"));
            }
        }
        this.homeDir = homeDir == null || homeDir.length() < 3 ? null : homeDir;
    }

    public static LogRedactor forCurrentUser(Collection<String> names) {
        return new LogRedactor(names, System.getProperty("user.home"));
    }

    public String redact(String text) {
        if (text == null || text.isEmpty()) return text;
        String s = text;
        s = ARGUMENT.matcher(s).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + m.group(2) + replacementFor(m.group(1))));
        s = JWT.matcher(s).replaceAll(TOKEN);
        s = LEGACY_SESSION.matcher(s).replaceAll("token:" + TOKEN);
        s = BEARER.matcher(s).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + TOKEN));
        s = NAMED_SECRET.matcher(s).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + TOKEN));
        if (homeDir != null) {
            s = s.replace(homeDir, HOME);
            s = s.replace(homeDir.replace('\\', '/'), HOME);
        }
        s = HOME_PATH.matcher(s).replaceAll(m -> Matcher.quoteReplacement(
                m.group(1) != null ? m.group(1) + NAME : m.group(3) + NAME));
        s = EMAIL_ADDRESS.matcher(s).replaceAll(EMAIL);
        s = UUID_TEXT.matcher(s).replaceAll(m -> zeroUuid(m.group()) ? m.group() : UUID_MARK);
        s = IPV4.matcher(s).replaceAll(m -> Matcher.quoteReplacement(keepIp(m) ? m.group() : IP));
        for (Pattern name : names) s = name.matcher(s).replaceAll(NAME);
        return s;
    }

    private static String replacementFor(String argument) {
        String a = argument.toLowerCase(Locale.ROOT);
        if (a.equals("--username")) return NAME;
        if (a.equals("--uuid")) return UUID_MARK;
        return TOKEN;
    }

    /** The all-zero UUID (offline defaults, null ids) says nothing about anyone. */
    private static boolean zeroUuid(String uuid) {
        return uuid.replace("-", "").chars().allMatch(c -> c == '0');
    }

    /**
     * Loopback, the unspecified address and things that are not addresses (version numbers like 1.20.4.1 are
     * excluded by the pattern; 0-255 is checked here) stay.
     */
    private static boolean keepIp(java.util.regex.MatchResult m) {
        int[] o = new int[4];
        for (int i = 0; i < 4; i++) {
            o[i] = Integer.parseInt(m.group(i + 1));
            if (o[i] > 255) return true;
        }
        if (o[0] == 127) return true;
        return o[0] == 0 && o[1] == 0 && o[2] == 0 && o[3] == 0;
    }
}
