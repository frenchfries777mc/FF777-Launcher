package dev.ff777.launcher.app;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Translates the launcher core's English progress messages into the UI language. */
public final class StageText {
    private record Rule(Pattern pattern, String key) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule(Pattern.compile("Reading version list"), "stage.versions"),
            new Rule(Pattern.compile("Choosing mod loader"), "stage.loader"),
            new Rule(Pattern.compile("Installing Java (\\S+) \\((.+)\\)"), "stage.java"),
            new Rule(Pattern.compile("Installing (fabric|legacy-fabric) (\\S+)"), "stage.loaderInstall"),
            new Rule(Pattern.compile("Downloading game files and libraries"), "stage.files"),
            new Rule(Pattern.compile("Extracting native libraries"), "stage.natives"),
            new Rule(Pattern.compile("Downloading assets \\((\\d+) files\\)"), "stage.assets"),
            new Rule(Pattern.compile("Finding mods on Modrinth"), "stage.modrinth"),
            new Rule(Pattern.compile("Downloading (\\d+) mods"), "stage.mods"),
            new Rule(Pattern.compile("Done"), "stage.done"),
            new Rule(Pattern.compile("(\\S+): no (\\S+) version for Minecraft (\\S+), skipped"), "warn.modMissing"),
            new Rule(Pattern.compile("Minecraft (\\S+) needs the 'xrandr' tool on Linux.*"), "warn.xrandr"));

    private StageText() {
    }

    public static String translate(String message) {
        if (message == null) return "";
        for (Rule rule : RULES) {
            Matcher m = rule.pattern().matcher(message);
            if (m.matches()) {
                Object[] args = new Object[m.groupCount()];
                for (int i = 0; i < args.length; i++) args[i] = m.group(i + 1);
                return I18n.t(rule.key(), args);
            }
        }
        return message;
    }
}
