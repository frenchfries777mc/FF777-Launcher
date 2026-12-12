package dev.ff777.launcher.stats;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PlayLogTest {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @TempDir
    Path dir;

    private static long at(int y, int m, int d, int h, int min) {
        return LocalDateTime.of(y, m, d, h, min).atZone(SEOUL).toInstant().toEpochMilli();
    }

    @Test
    void sessionsAreSplitAtMidnightAndSurviveARestart() throws IOException {
        Path file = dir.resolve("play-log.json");
        PlayLog log = PlayLog.load(file);
        log.record("PvP", at(2026, 12, 11, 23, 30), at(2026, 12, 12, 0, 45), SEOUL);
        log.record("Latest", at(2026, 12, 12, 10, 0), at(2026, 12, 12, 11, 0), SEOUL);
        log.record("PvP", at(2026, 12, 12, 20, 0), at(2026, 12, 12, 20, 10), SEOUL);
        log.save();

        PlayLog again = PlayLog.load(file);
        LocalDate d11 = LocalDate.of(2026, 12, 11);
        LocalDate d12 = LocalDate.of(2026, 12, 12);
        assertEquals(List.of(1800L, 45 * 60L + 3600 + 600), List.copyOf(again.totalsPerDay(d11, d12).values()));
        assertEquals(List.of("PvP", "Latest"), List.copyOf(again.totalsPerInstance(d11, d12).keySet()));
        assertEquals(1800L + 2700 + 600, again.totalsPerInstance(d11, d12).get("PvP"));
        assertEquals(List.of(0L, 3600L), List.copyOf(again.perDay("Latest", d11, d12).values()));
        assertEquals(2, again.activeDays(d11, d12));
        assertEquals(d11, again.firstDay());
        assertEquals(List.of("Latest", "PvP"), again.instances());
        assertEquals(3, again.totalsPerDay(d11, d12.plusDays(1)).size(), "days without play are listed as 0");
    }

    @Test
    void oldDaysArePrunedAndBadInputIsIgnored() {
        PlayLog log = PlayLog.load(dir.resolve("p.json"));
        log.record("A", at(2025, 1, 1, 12, 0), at(2025, 1, 1, 13, 0), SEOUL);
        log.record("A", at(2026, 12, 12, 12, 0), at(2026, 12, 12, 12, 30), SEOUL);
        assertEquals(LocalDate.of(2026, 12, 12), log.firstDay(), "a day over 400 days old is dropped");
        log.record("A", at(2026, 12, 12, 13, 0), at(2026, 12, 12, 12, 0), SEOUL); // ends before it starts
        log.record(null, at(2026, 12, 12, 13, 0), at(2026, 12, 12, 14, 0), SEOUL);
        assertEquals(1800L, log.totalsPerInstance(log.firstDay(), log.firstDay()).get("A"));
    }

    @Test
    void damagedFileIsSetAside() throws IOException {
        Path file = dir.resolve("play-log.json");
        Files.writeString(file, "{not json");
        PlayLog log = PlayLog.load(file);
        assertNull(log.firstDay());
        assertTrue(Files.exists(dir.resolve("play-log.json.broken")));
    }
}
