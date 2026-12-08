package dev.ff777.launcher.app;

import java.util.Locale;

/** Numbers and sizes the way each language writes them. */
public final class Fmt {
    private Fmt() {
    }

    /** Download counts: "7,516만" or "1.2억" in Korean, "75.2M" in English. */
    public static String count(long n) {
        if (I18n.KOREAN.equals(I18n.language())) {
            if (n >= 100_000_000L) return trim(n / 100_000_000.0) + "억";
            if (n >= 10_000L) return String.format(Locale.ROOT, "%,d", n / 10_000) + "만";
            return String.format(Locale.ROOT, "%,d", n);
        }
        if (n >= 1_000_000_000L) return trim(n / 1_000_000_000.0) + "B";
        if (n >= 1_000_000L) return trim(n / 1_000_000.0) + "M";
        if (n >= 1_000L) return trim(n / 1_000.0) + "K";
        return String.valueOf(n);
    }

    private static String trim(double v) {
        String s = String.format(Locale.ROOT, v >= 100 ? "%.0f" : "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    /** File sizes in KB or MB. */
    public static String size(long bytes) {
        if (bytes < 0) return "";
        if (bytes >= 1024 * 1024) return String.format(Locale.ROOT, "%.1f MB", bytes / 1048576.0);
        return Math.max(1, bytes / 1024) + " KB";
    }

    /** Memory in GB with one decimal when needed: "16GB", "2.5GB". */
    public static String gigabytes(long mb) {
        return trim(mb / 1024.0) + "GB";
    }

    /** Play time: "3시간 12분" / "3h 12m"; under a minute "1분 미만" / "<1m". */
    public static String duration(long seconds) {
        long minutes = seconds / 60;
        long hours = minutes / 60;
        boolean ko = I18n.KOREAN.equals(I18n.language());
        if (minutes < 1) return ko ? "1분 미만" : "<1m";
        if (hours < 1) return minutes + (ko ? "분" : "m");
        long rest = minutes % 60;
        String h = hours + (ko ? "시간" : "h");
        return rest == 0 ? h : h + " " + rest + (ko ? "분" : "m");
    }

    /** When something last happened, by calendar day: today, yesterday, N days ago, or the date. */
    public static String day(long epochMillis, long now) {
        java.time.ZoneId zone = java.time.ZoneId.systemDefault();
        java.time.LocalDate then = java.time.Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate();
        java.time.LocalDate today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        long days = java.time.temporal.ChronoUnit.DAYS.between(then, today);
        if (days <= 0) return I18n.t("time.today");
        if (days == 1) return I18n.t("time.yesterday");
        if (days < 30) return I18n.t("time.daysAgo", days);
        return then.toString();
    }
}
