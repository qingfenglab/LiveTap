package dev.livetap.helper;

import org.junit.Test;
import static org.junit.Assert.*;

public class TapRunTest {
    @Test public void singleTapHasNoRepeat() {
        TapRun run = new TapRun(true, 50, 0, 123);
        assertTrue(run.canSend(283));
        run.sent(283);
        assertEquals(1, run.finishTap());
        assertFalse(run.canSend(783));
    }

    @Test public void manualModeDoesNotExpire() {
        TapRun run = new TapRun(false, 200, 0, 0);
        assertTrue(run.canSend(86_400_000));
    }

    @Test public void timerExcludesDeadline() {
        TapRun run = new TapRun(false, 50, 60_000, 900);
        assertTrue(run.canSend(60_899));
        assertFalse(run.canSend(60_900));
    }

    @Test public void labelsAndMillisAgreeForEveryPreset() {
        assertArrayEquals(new String[]{"0.05 秒", "0.08 秒", "0.1 秒", "0.2 秒"},
                TapOptions.paceLabels());
        int[] presets = {50, 80, 100, 200};
        for (int i = 0; i < presets.length; i++) {
            assertEquals(i, TapOptions.indexForInterval(presets[i]));
        }
    }

    @Test public void defaultsAndInvalidPacesUseTheSlowestSetting() {
        assertEquals(200, TapOptions.DEFAULT_MS);
        for (int old : new int[]{-1, 0, 1, 2, 3, 300, 500, 1000, 2000}) {
            assertEquals(TapOptions.indexForInterval(200), TapOptions.indexForInterval(old));
        }
    }

    @Test public void allIntervalsIncludeGestureAndNormalCallbackTime() {
        for (int ms : new int[]{50, 80, 100, 200}) {
            TapRun run = new TapRun(false, ms, 0, 0);
            long start = 160;
            for (int tap = 0; tap < 100; tap++) {
                run.sent(start);
                long completed = start + TapRun.PRESS_MS + (tap % 15);
                long delay = run.nextDelay(completed);
                assertTrue(delay > 0);
                assertEquals(ms, completed + delay - start);
                start = completed + delay;
            }
            assertEquals(160 + 100L * ms, start);
        }
    }

    @Test public void lateCallbackDoesNotProduceCatchUpBurst() {
        TapRun run = new TapRun(false, 50, 0, 0);
        run.sent(200);
        assertEquals(10, run.nextDelay(249));
        assertEquals(10, run.nextDelay(900));
        run.sent(910);
        assertEquals(960, 930 + run.nextDelay(930));
    }
}
