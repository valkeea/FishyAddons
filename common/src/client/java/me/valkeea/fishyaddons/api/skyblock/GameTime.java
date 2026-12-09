package me.valkeea.fishyaddons.api.skyblock;

public final class GameTime {
    private static final long SB_EPOCH = 1560275700000L;
    private static final long SB_YEAR_MS = 124L * 60 * 60 * 1000;
    private static final long SB_MONTH_MS = 620L * 60 * 1000;
    private static final long SB_DAY_MS = 20L * 60 * 1000;
    private static final long SB_HOUR_MS = SB_DAY_MS / 24;

    public static long yearInMs() {
        return SB_YEAR_MS;
    }

    public static long monthInMs() {
        return SB_MONTH_MS;
    }

    public static long dayInMs() {
        return SB_DAY_MS;
    }

    public static long hourInMs() {
        return SB_HOUR_MS;
    }    

    public static long timeSinceEpoch() {
        return System.currentTimeMillis() - SB_EPOCH;
    }

    public static long monthsSinceEpoch() {
        return timeSinceEpoch() / SB_MONTH_MS;
    }

    public static long monthStartMs() {
        return monthStartMs(System.currentTimeMillis());
    }

    public static long monthStartMs(long timeMs) {
        return SB_EPOCH + ((timeMs - SB_EPOCH) / SB_MONTH_MS) * SB_MONTH_MS;
    }

    public static String toTimestamp(long epochSeconds) {
        return java.time.Instant.ofEpochSecond(epochSeconds)
              .atZone(java.time.ZoneId.systemDefault()).toLocalTime().toString();
    }

    public static String toHrMinSecString(long seconds) {

        var d = java.time.Duration.ofSeconds(seconds);
        var sb = new StringBuilder();
        if (d.toHoursPart() > 0) {
            sb.append(d.toHoursPart()).append("h ");
        }
        
        sb.append(d.toMinutesPart()).append("min ");
        sb.append(d.toSecondsPart()).append("s");
        return sb.toString();
    }    

    private GameTime() {}
}
