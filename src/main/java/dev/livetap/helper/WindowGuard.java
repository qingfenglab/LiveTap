package dev.livetap.helper;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.Region;
import android.os.Build;
import android.os.PowerManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.util.List;

/** Check the focused window, not the last accessibility event (it may be stale). */
final class WindowGuard {
    static final class Focus {
        final int id;
        final Rect area;
        Focus(int id, Rect area) {
            this.id = id;
            this.area = area;
        }
    }

    private final AccessibilityService service;
    private final PowerManager power;
    private final KeyguardManager keyguard;
    private final Ui ui;

    WindowGuard(AccessibilityService service) {
        this.service = service;
        this.power = service.getSystemService(PowerManager.class);
        this.keyguard = service.getSystemService(KeyguardManager.class);
        this.ui = new Ui(service);
    }

    @SuppressWarnings("deprecation")
    Focus inspect(Point target) {
        if (!power.isInteractive() || keyguard.isKeyguardLocked()) return null;
        List<AccessibilityWindowInfo> windows = service.getWindows();
        try {
            // Android supplies the interactive windows from top to bottom.
            for (AccessibilityWindowInfo w : windows) {
                int type = w.getType();
                if (type == AccessibilityWindowInfo.TYPE_INPUT_METHOD) return null;
                if (type == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue;
                if (!w.isFocused()) {
                    if (target != null && covers(w, target)) return null;
                    continue;
                }
                if (type != AccessibilityWindowInfo.TYPE_APPLICATION || !isTarget(w)) return null;
                Rect rect = new Rect();
                w.getBoundsInScreen(rect);
                // Keep the pause handle reachable even with a tall camera cutout.
                int safeTop = rect.top + ui.dp(32);
                for (AccessibilityWindowInfo upper : windows) {
                    if (upper == w) break;
                    if (upper.getType() != AccessibilityWindowInfo.TYPE_SYSTEM) continue;
                    Rect edge = new Rect();
                    upper.getBoundsInScreen(edge);
                    if (edge.top <= rect.top && edge.bottom < rect.centerY()
                            && edge.width() >= rect.width() / 2) {
                        safeTop = Math.max(safeTop, edge.bottom);
                    }
                }
                rect.inset(ui.dp(6), 0);
                rect.top = safeTop;
                rect.bottom -= ui.dp(48);
                if (rect.width() < ui.dp(232) || rect.height() < ui.dp(175)) return null;
                if (target != null && (!rect.contains(target.x, target.y) || !covers(w, target))) {
                    return null;
                }
                return new Focus(w.getId(), rect);
            }
            return null;
        } finally {
            for (AccessibilityWindowInfo w : windows) w.recycle();
        }
    }

    private boolean covers(AccessibilityWindowInfo window, Point p) {
        if (Build.VERSION.SDK_INT >= 30) {
            Region region = new Region();
            window.getRegionInScreen(region);
            return region.contains(p.x, p.y);
        }
        Rect rect = new Rect();
        window.getBoundsInScreen(rect);
        return rect.contains(p.x, p.y);
    }

    @SuppressWarnings("deprecation")
    private boolean isTarget(AccessibilityWindowInfo window) {
        AccessibilityNodeInfo root = Build.VERSION.SDK_INT >= 33 ? window.getRoot(0) : window.getRoot();
        if (root == null) return false;
        try {
            return TapOptions.TARGET.equals(String.valueOf(root.getPackageName()));
        } finally {
            root.recycle();
        }
    }
}
