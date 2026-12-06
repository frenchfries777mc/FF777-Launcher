package dev.ff777.launcher.app;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Properties;

/** Korean and English UI strings. Falls back to English, then to the key itself. */
public final class I18n {
    public static final String KOREAN = "ko";
    public static final String ENGLISH = "en";

    private static Properties current = new Properties();
    private static Properties english = new Properties();
    private static String language = ENGLISH;

    private I18n() {
    }

    /** {@code null} or {@code auto} picks Korean on Korean systems and English elsewhere. */
    public static void setLanguage(String wanted) {
        String lang = wanted == null || wanted.equals("auto")
                ? (Locale.getDefault().getLanguage().equals(KOREAN) ? KOREAN : ENGLISH)
                : wanted;
        if (!lang.equals(KOREAN)) lang = ENGLISH;
        language = lang;
        english = load(ENGLISH);
        current = lang.equals(ENGLISH) ? english : load(lang);
    }

    public static String language() {
        return language;
    }

    public static String t(String key, Object... args) {
        String value = current.getProperty(key);
        if (value == null) value = english.getProperty(key, key);
        return args.length == 0 ? value : MessageFormat.format(value, args);
    }

    private static Properties load(String lang) {
        Properties p = new Properties();
        try (InputStream in = I18n.class.getResourceAsStream("/dev/ff777/launcher/app/lang/" + lang + ".properties")) {
            if (in != null) p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // Missing strings fall back to keys.
        }
        return p;
    }
}
