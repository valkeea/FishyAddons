package me.valkeea.fishyaddons.tracker.monitoring;

/**
 * Tracks session uptime while excluding gaps of inactivity longer than a configurable
 * AFK threshold. Paused state is derived on demand from the time since the last
 * recorded activity.
 */
public final class UptimeTracker {

    private volatile long afkThresholdMs;
    private volatile long sessionStartMs;
    private volatile long lastActiveMs;
    private volatile long pausedMs;
    private volatile boolean started;
    private volatile long manualPauseStartMs;

    public UptimeTracker(int afkThresholdS) {
        this(afkThresholdS, false);
    }

    /**
     * @param afkThresholdS gap since the last activity after which the session counts as paused, in seconds
     * @param gateStart if true, the session stays unstarted (uptime 0) until the first
     * {@link #keepAliveOrStart()} call
     */
    public UptimeTracker(int afkThresholdS, boolean gateStart) {
        this.afkThresholdMs = afkThresholdS * 1000L;
        long now = System.currentTimeMillis();
        this.started = !gateStart;
        this.sessionStartMs = started ? now : 0;
        this.lastActiveMs = now;
    }

    /** Record a signal to assert uptime and start the session if not already started. */
    public void keepAliveOrStart() {
        long now = System.currentTimeMillis();
        if (!started) {
            started = true;
            sessionStartMs = now;
            lastActiveMs = now;
            manualPauseStartMs = 0;
            return;
        }

        if (manualPauseStartMs > 0) {
            // Activity unconditionally ends a manual pause, regardless of the AFK threshold.
            pausedMs += now - lastActiveMs;
            manualPauseStartMs = 0;
            lastActiveMs = now;
            return;
        }

        long sinceActive = now - lastActiveMs;
        if (sinceActive > afkThresholdMs) {
            pausedMs += sinceActive;
        }
        lastActiveMs = now;
    }

    /** Record a signal to assert uptime without starting a new session. */
    public void keepAlive() {
        if (started) keepAliveOrStart();
    }

    /**
     * Pause or resume the session, independent of the AFK threshold.
     */
    public void setPaused(boolean paused) {
        if (!started) return;

        if (paused) {
            if (manualPauseStartMs == 0) {
                manualPauseStartMs = System.currentTimeMillis();
            }
        } else if (manualPauseStartMs > 0) {
            long now = System.currentTimeMillis();
            pausedMs += now - lastActiveMs;
            lastActiveMs = now;
            manualPauseStartMs = 0;
        }
    }

    public boolean isManuallyPaused() {
        return manualPauseStartMs > 0;
    }

    public boolean isPaused() {
        return isManuallyPaused() || isAfkPaused();
    }

    private boolean isAfkPaused() {
        return started && System.currentTimeMillis() - lastActiveMs > afkThresholdMs;
    }

    public long getUptimeMinutes() {
        return getUptimeMs() / (60 * 1000L);
    }

    public long getUptimeMs() {
        if (!started) return 0;

        long now = System.currentTimeMillis();
        long elapsed = now - sessionStartMs;
        long totalPaused = pausedMs;

        if (isManuallyPaused() || isAfkPaused()) {
            totalPaused += now - lastActiveMs;
        }

        return Math.max(0, elapsed - totalPaused);
    }

    /**
     * Milliseconds since the last recorded activity if currently paused (manually or via the
     * AFK threshold); 0 otherwise. While manually paused, this measures from the moment
     * {@link #setPaused(boolean)} was called, not from the last recorded activity.
     */
    public long getCurrentDowntimeMs() {
        if (isManuallyPaused()) {
            return System.currentTimeMillis() - manualPauseStartMs;
        }
        if (!isAfkPaused()) return 0;
        return System.currentTimeMillis() - lastActiveMs;
    }

    public boolean isStarted() {
        return started;
    }

    public long getStart() {
        return sessionStartMs;
    }

    public long getLastActiveMs() {
        return lastActiveMs;
    }

    public long getDowntimeMs() {
        return pausedMs;
    }

    public void setThreshold(int s) {
        this.afkThresholdMs = s * 1000L;
    }

    public long getAfkThresholdMs() {
        return afkThresholdMs;
    }

    /** Restore a previously started session */
    public void setStartAt(long sessionStartMs) {
        this.sessionStartMs = sessionStartMs;
        this.started = true;
    }

    public void setLastActiveAt(long ms) {
        this.lastActiveMs = ms;
    }

    public void setDowntime(long pausedForMs) {
        this.pausedMs = pausedForMs;
    }

    /**
     * Reset to a fresh session.
     *
     * @param gateStart if true, the session stays unstarted until the next {@link #keepAliveOrStart()}
     */
    public void reset(boolean gateStart) {
        long now = System.currentTimeMillis();
        this.pausedMs = 0;
        this.manualPauseStartMs = 0;
        this.started = !gateStart;
        this.sessionStartMs = started ? now : 0;
        this.lastActiveMs = now;
    }
}
