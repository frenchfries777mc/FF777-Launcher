package dev.ff777.launcher.launch;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Mojang's log4j configs make the game print XML events ({@code <log4j:Event ...>}) for the official launcher.
 * This turns them back into readable lines; other output passes through unchanged. Not thread-safe: use one per
 * output stream.
 */
public final class GameLogFormatter {
    private static final Pattern LEVEL = Pattern.compile("level=\"([^\"]*)\"");
    private static final Pattern THREAD = Pattern.compile("thread=\"([^\"]*)\"");
    private static final Pattern LOGGER = Pattern.compile("logger=\"([^\"]*)\"");
    private static final Pattern TIME = Pattern.compile("timestamp=\"(\\d+)\"");
    private static final Pattern MESSAGE = Pattern.compile("<log4j:Message><!\\[CDATA\\[(.*?)]]></log4j:Message>", Pattern.DOTALL);
    private static final Pattern THROWABLE = Pattern.compile("<log4j:Throwable><!\\[CDATA\\[(.*?)]]></log4j:Throwable>", Pattern.DOTALL);
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault());
    private static final int MAX_EVENT_CHARS = 1 << 20;

    private final StringBuilder event = new StringBuilder();
    private boolean inEvent;

    /** Feeds one line of output; returns zero or more finished lines to show. */
    public List<String> accept(String line) {
        if (!inEvent && line.contains("<log4j:Event")) {
            inEvent = true;
            event.setLength(0);
        }
        if (!inEvent) return Collections.singletonList(line);
        event.append(line).append('\n');
        if (line.contains("</log4j:Event>") || event.length() > MAX_EVENT_CHARS) {
            inEvent = false;
            return format(event.toString());
        }
        return Collections.emptyList();
    }

    static List<String> format(String xml) {
        List<String> out = new ArrayList<>();
        String time = "";
        Matcher t = TIME.matcher(xml);
        if (t.find()) {
            try {
                time = CLOCK.format(Instant.ofEpochMilli(Long.parseLong(t.group(1))));
            } catch (NumberFormatException e) {
                time = "";
            }
        }
        String level = group(LEVEL, xml);
        String thread = group(THREAD, xml);
        String logger = group(LOGGER, xml);
        String message = group(MESSAGE, xml);
        if (message.isEmpty() && !xml.contains("<log4j:Message>")) {
            out.add(xml.strip());
            return out;
        }
        String prefix = "[" + time + "] [" + thread + "/" + level + "]" + (logger.isEmpty() ? "" : " (" + shortLogger(logger) + ")") + " ";
        String[] lines = message.split("\n", -1);
        out.add(prefix + lines[0]);
        for (int i = 1; i < lines.length; i++) out.add(lines[i]);
        String throwable = group(THROWABLE, xml);
        if (!throwable.isEmpty()) {
            for (String l : throwable.split("\n")) out.add(l);
        }
        return out;
    }

    private static String shortLogger(String logger) {
        int dot = logger.lastIndexOf('.');
        return dot >= 0 ? logger.substring(dot + 1) : logger;
    }

    private static String group(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : "";
    }
}
