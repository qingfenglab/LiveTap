package dev.livetap.helper;

/** One manual start. A callback from an older run must never advance a new one. */
final class TapRun {
    static final int PRESS_MS = 20;
    private static final int MIN_REST_MS = 10;
    final boolean once;
    final int interval;
    final long deadline;
    private long sentAt;
    private int completed;

    TapRun(boolean once, int intervalMs, long durationMs, long now) {
        this.once = once;
        this.interval = intervalMs;
        deadline = durationMs > 0 && !once ? now + durationMs : Long.MAX_VALUE;
    }

    boolean canSend(long now) {
        return now < deadline && (!once || completed == 0);
    }

    void sent(long now) { sentAt = now; }
    int finishTap() { return ++completed; }

    long nextDelay(long now) {
        // Intervals are start-to-start. Leave a gap even when the callback is late.
        return Math.max(MIN_REST_MS, sentAt + interval - now);
    }
}
