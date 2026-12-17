package dev.livetap.helper;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Path;
import android.graphics.Point;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Toast;

public final class TapService extends AccessibilityService implements TapOverlay.Actions {
    private static TapService instance;
    static TapService connected() { return instance; }

    private final Handler monitor = new Handler(Looper.getMainLooper());
    private final Handler taps = new Handler(Looper.getMainLooper());
    private TapOptions options;
    private WindowGuard guard;
    private TapOverlay overlay;
    private WindowGuard.Focus shownOn;
    private TapRun run;
    private Point position;
    private boolean armed, listening;
    private long retryUntil;

    private final Runnable check = this::checkWindow;
    private final Runnable timeout = () -> stopWith("未收到触碰结果，已暂停");
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                hide();
            } else if (armed) {
                lookForTarget();
            }
        }
    };

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        options = new TapOptions(this);
        guard = new WindowGuard(this);
        if (!listening) {
            IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(screen, filter, RECEIVER_NOT_EXPORTED);
            else registerReceiver(screen, filter);
            listening = true;
        }
        instance = this;
    }

    void arm() {
        hide();
        armed = true;
        lookForTarget();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!armed || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        // The service XML filters events to the target app. A page change never restarts taps.
        if (run != null) pause();
        lookForTarget();
    }

    private void lookForTarget() {
        retryUntil = SystemClock.uptimeMillis() + 3500;
        monitor.removeCallbacks(check);
        monitor.postDelayed(check, 120);
    }

    private void checkWindow() {
        if (!armed) return;
        WindowGuard.Focus focus = guard.inspect(null);
        if (focus == null) {
            if (overlay != null) {
                hide();
                retryUntil = SystemClock.uptimeMillis() + 1800;
            }
            if (SystemClock.uptimeMillis() < retryUntil) monitor.postDelayed(check, 350);
            return;
        }

        if (shownOn != null && !shownOn.area.equals(focus.area)) hide();
        if (overlay == null) {
            overlay = new TapOverlay(this, focus.area, this);
            try {
                overlay.show();
            } catch (WindowManager.BadTokenException | SecurityException e) {
                dismiss();
                notifyUser("悬浮条无法显示，请重新开启无障碍服务");
                return;
            }
        } else if (shownOn.id != focus.id) {
            pause();
        }
        shownOn = focus;
        monitor.postDelayed(check, 450);
    }

    private boolean stillHere(WindowGuard.Focus focus) {
        return focus != null && shownOn != null && focus.id == shownOn.id
                && shownOn.area.equals(focus.area);
    }

    @Override public void start(boolean once) {
        if (overlay == null || run != null) return;
        Point point = overlay.target();
        if (point == null) {
            notifyUser("请将靶心和控制条拖开");
            return;
        }
        if (!stillHere(guard.inspect(point))) {
            notifyUser("请确认小红书在前台，靶心没有被遮住");
            lookForTarget();
            return;
        }
        position = point;
        overlay.setRunning(true);
        run = new TapRun(once, options.intervalMs(), options.durationMs(), SystemClock.uptimeMillis());
        if (run.deadline != Long.MAX_VALUE) {
            taps.postAtTime(() -> stopWith("时间到，已暂停"), run.deadline);
        }
        // Wait for WindowManager to make the marker pass touches to the app below it.
        taps.postDelayed(this::sendTap, 160);
    }

    private void sendTap() {
        final TapRun current = run;
        if (current == null) return;
        if (!stillHere(guard.inspect(position)) || !position.equals(overlay.target())) {
            pause();
            lookForTarget();
            return;
        }
        Path path = new Path();
        path.moveTo(position.x, position.y);
        GestureDescription tap = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, TapRun.PRESS_MS)).build();
        long now = SystemClock.uptimeMillis();
        if (!current.canSend(now)) {
            pause();
            return;
        }
        current.sent(now);
        boolean accepted = dispatchGesture(tap, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription gesture) {
                if (run != current) return;
                taps.removeCallbacks(timeout);
                overlay.count(current.finishTap());
                if (current.once) {
                    pause();
                } else {
                    taps.postDelayed(TapService.this::sendTap, current.nextDelay(SystemClock.uptimeMillis()));
                }
            }

            @Override public void onCancelled(GestureDescription gesture) {
                if (run == current) stopWith("轻触被中断，已暂停");
            }
        }, null);
        if (!accepted) stopWith("系统未执行轻触，请检查无障碍服务");
        else taps.postDelayed(timeout, 2500);
    }

    @Override public void pause() {
        run = null;
        taps.removeCallbacksAndMessages(null);
        if (overlay != null) overlay.setRunning(false);
    }

    private void notifyUser(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    private void stopWith(String text) {
        pause();
        notifyUser(text);
    }

    private void hide() {
        monitor.removeCallbacks(check);
        if (overlay != null) overlay.remove();
        overlay = null;
        shownOn = null;
        pause();
    }

    @Override public void dismiss() {
        armed = false;
        hide();
    }

    void turnOff() {
        dismiss();
        disableSelf();
    }

    @Override public void onConfigurationChanged(Configuration config) {
        super.onConfigurationChanged(config);
        hide();
        if (armed) lookForTarget();
    }

    @Override public void onInterrupt() { pause(); }

    private void disconnect() {
        dismiss();
        if (listening) {
            unregisterReceiver(screen);
            listening = false;
        }
        if (instance == this) instance = null;
    }

    @Override public boolean onUnbind(Intent intent) {
        disconnect();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        disconnect();
        super.onDestroy();
    }
}
