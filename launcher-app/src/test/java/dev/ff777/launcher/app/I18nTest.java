package dev.ff777.launcher.app;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Properties;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class I18nTest {
    static Properties load(String lang) throws Exception {
        Properties p = new Properties();
        try (InputStream in = I18nTest.class.getResourceAsStream("/dev/ff777/launcher/app/lang/" + lang + ".properties")) {
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return p;
    }

    @Test
    void koreanAndEnglishHaveTheSameKeys() throws Exception {
        assertEquals(new TreeSet<>(load("en").stringPropertyNames()), new TreeSet<>(load("ko").stringPropertyNames()));
    }

    @Test
    void everyStringWithArgumentsFormats() throws Exception {
        for (String lang : new String[]{"en", "ko"}) {
            Properties p = load(lang);
            for (String key : p.stringPropertyNames()) {
                String value = p.getProperty(key);
                if (!value.contains("{0}")) continue;
                String formatted = MessageFormat.format(value, "A", "B", "C");
                assertTrue(formatted.contains("A"), lang + ":" + key + " lost its argument: " + formatted);
            }
        }
    }

    @Test
    void translatesCoreStages() {
        I18n.setLanguage("ko");
        assertEquals("리소스 받는 중 (5149개)", StageText.translate("Downloading assets (5149 files)"));
        assertEquals("Java 25.0.5.1-1 설치 중", StageText.translate("Installing Java 25.0.5.1-1 (java-runtime-epsilon)"));
        assertEquals("fabric 0.20.1 설치 중", StageText.translate("Installing fabric 0.20.1"));
        assertEquals("something new", StageText.translate("something new"));
        I18n.setLanguage("en");
        assertEquals("Downloading 4 mods", StageText.translate("Downloading 4 mods"));
    }
}
