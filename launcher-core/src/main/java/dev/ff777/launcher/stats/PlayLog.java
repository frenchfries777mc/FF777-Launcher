package dev.ff777.launcher.stats;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.ff777.launcher.version.Json;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Play time per day and instance, for the statistics page. Stored in {@code <home>/play-log.json} as seconds per
 * local calendar day; a session that runs past midnight is split between the two days. Only the last
 * {@value #KEEP_DAYS} days are kept. Nothing here leaves the computer.
 */
public final class PlayLog {
    public static final int KEEP_DAYS = 400;
    /** A single session longer than this is treated as a clock problem and capped. */
    private static final long MAX_SESSION_SECONDS = 7 * 24 * 3600L;

    private final Path file;
    /** day → instance → seconds; days in order. */
    private final TreeMap<LocalDate, Map<String, Long>> days = new TreeMap<>();

    private PlayLog(Path file) {
        this.file = file;
    }

    public static PlayLog load(Path file) {
        PlayLog log = new PlayLog(file);
        if (!Files.isRegularFile(file)) return log;
        try {
            JsonObject root = Json.read(file);
            JsonObject d = Json.object(root, "days");
            if (d != null) {
                for (Map.Entry<String, JsonElement> day : d.entrySet()) {
                    if (!day.getValue().isJsonObject()) continue;
                    LocalDate date;
                    try {
                        date = LocalDate.parse(day.getKey());
                    } catch (DateTimeParseException e) {
                        continue;
                    }
                    Map<String, Long> perInstance = new LinkedHashMap<>();
                    for (Map.Entry<String, JsonElement> e : day.getValue().getAsJsonObject().entrySet()) {
                        try {
                            long s = e.getValue().getAsLong();
                            if (s > 0) perInstance.put(e.getKey(), Math.min(s, 86400));
                        } catch (RuntimeException ignored) {
                            // Skip a damaged number.
                        }
                    }
                    if (!perInstance.isEmpty()) log.days.put(date, perInstance);
                }
            }
        } catch (IOException | RuntimeException e) {
            // A damaged file only costs the history; keep it aside and start again.
            try {
                Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // Nothing more to do.
            }
        }
        return log;
    }

    /** Adds a session (epoch milliseconds), split at local midnight, then drops days older than {@link #KEEP_DAYS}. */
    public synchronized void record(String instance, long startMillis, long endMillis, ZoneId zone) {
        if (instance == null || endMillis <= startMillis) return;
        long start = Math.max(startMillis, endMillis - MAX_SESSION_SECONDS * 1000);
        ZonedDateTime cursor = Instant.ofEpochMilli(start).atZone(zone);
        ZonedDateTime end = Instant.ofEpochMilli(endMillis).atZone(zone);
        while (cursor.isBefore(end)) {
            LocalDate day = cursor.toLocalDate();
            ZonedDateTime nextMidnight = day.plusDays(1).atStartOfDay(zone);
            ZonedDateTime sliceEnd = nextMidnight.isBefore(end) ? nextMidnight : end;
            long seconds = (sliceEnd.toInstant().toEpochMilli() - cursor.toInstant().toEpochMilli()) / 1000;
            if (seconds > 0) {
                days.computeIfAbsent(day, d -> new LinkedHashMap<>()).merge(instance, seconds, (a, b) -> Math.min(86400, a + b));
            }
            cursor = sliceEnd;
        }
        prune(end.toLocalDate());
    }

    private void prune(LocalDate today) {
        LocalDate oldest = today.minusDays(KEEP_DAYS - 1L);
        days.headMap(oldest, false).clear();
    }

    /** Seconds per day (all instances together) from {@code from} to {@code to}, inclusive; days without play are 0. */
    public synchronized LinkedHashMap<LocalDate, Long> totalsPerDay(LocalDate from, LocalDate to) {
        LinkedHashMap<LocalDate, Long> out = new LinkedHashMap<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            Map<String, Long> m = days.get(d);
            out.put(d, m == null ? 0 : m.values().stream().mapToLong(Long::longValue).sum());
        }
        return out;
    }

    /** Seconds per instance from {@code from} to {@code to}, inclusive, largest first. */
    public synchronized LinkedHashMap<String, Long> totalsPerInstance(LocalDate from, LocalDate to) {
        Map<String, Long> sums = new TreeMap<>();
        for (Map.Entry<LocalDate, Map<String, Long>> e : days.subMap(from, true, to, true).entrySet()) {
            e.getValue().forEach((k, v) -> sums.merge(k, v, Long::sum));
        }
        LinkedHashMap<String, Long> out = new LinkedHashMap<>();
        sums.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .forEach(e -> out.put(e.getKey(), e.getValue()));
        return out;
    }

    /** Seconds per day for one instance, as {@link #totalsPerDay} does for all. */
    public synchronized LinkedHashMap<LocalDate, Long> perDay(String instance, LocalDate from, LocalDate to) {
        LinkedHashMap<LocalDate, Long> out = new LinkedHashMap<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            Map<String, Long> m = days.get(d);
            out.put(d, m == null ? 0 : m.getOrDefault(instance, 0L));
        }
        return out;
    }

    /** Number of days with any play in the range. */
    public synchronized int activeDays(LocalDate from, LocalDate to) {
        return days.subMap(from, true, to, true).size();
    }

    /** The first day with recorded play, or null. */
    public synchronized LocalDate firstDay() {
        return days.isEmpty() ? null : days.firstKey();
    }

    public synchronized List<String> instances() {
        List<String> out = new ArrayList<>();
        for (Map<String, Long> m : days.values()) for (String k : m.keySet()) if (!out.contains(k)) out.add(k);
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    public synchronized void save() throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("version", 1);
        JsonObject d = new JsonObject();
        for (Map.Entry<LocalDate, Map<String, Long>> day : days.entrySet()) {
            JsonObject m = new JsonObject();
            day.getValue().forEach(m::addProperty);
            d.add(day.getKey().toString(), m);
        }
        root.add("days", d);
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, Json.GSON.toJson(root), StandardCharsets.UTF_8);
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
