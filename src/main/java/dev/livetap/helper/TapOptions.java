package dev.livetap.helper;

import android.content.Context;
import android.content.SharedPreferences;

final class TapOptions {
    static final String TARGET = "com.xingin.xhs";
    private static final int[] INTERVALS = {50, 80, 100, 200};
    static final int DEFAULT_MS = 200;
    static final int[] MINUTES = {0, 1, 5, 15};
    // Version 1.0 stored a list index under "pace". Never interpret it as a faster preset.
    private static final String INTERVAL_MS = "interval_ms";
    private static final String LIMIT = "limit";
    private final SharedPreferences prefs;

    TapOptions(Context context) {
        prefs = context.getSharedPreferences("options", Context.MODE_PRIVATE);
    }

    static String[] paceLabels() {
        String[] labels = new String[INTERVALS.length];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = (INTERVALS[i] / 1000f) + " 秒";
        }
        return labels;
    }

    static int indexForInterval(int ms) {
        for (int i = 0; i < INTERVALS.length; i++) {
            if (INTERVALS[i] == ms) return i;
        }
        return INTERVALS.length - 1;
    }

    int paceIndex() { return indexForInterval(prefs.getInt(INTERVAL_MS, DEFAULT_MS)); }
    int limitIndex() { return prefs.getInt(LIMIT, 0); }
    void savePace(int index) { prefs.edit().putInt(INTERVAL_MS, INTERVALS[index]).apply(); }
    void saveLimit(int index) { prefs.edit().putInt(LIMIT, index).apply(); }
    int intervalMs() { return INTERVALS[paceIndex()]; }
    long durationMs() { return MINUTES[limitIndex()] * 60_000L; }
}
