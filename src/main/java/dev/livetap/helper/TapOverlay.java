package dev.livetap.helper;

import static android.view.WindowManager.LayoutParams.*;
import static dev.livetap.helper.Ui.*;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Two small accessibility windows. The target becomes touch-through while running. */
final class TapOverlay {
    interface Actions {
        void start(boolean once);
        void pause();
        void dismiss();
    }

    private final Ui ui;
    private final WindowManager wm;
    private final Actions actions;
    private final Rect bounds;
    private final Marker marker;
    private final LinearLayout bar;
    private final TextView test, toggle;
    private final LayoutParams markerParams, barParams;
    private boolean running;

    TapOverlay(Context context, Rect area, Actions actions) {
        this.actions = actions;
        ui = new Ui(context);
        wm = context.getSystemService(WindowManager.class);
        bounds = new Rect(area);
        marker = new Marker(context);
        marker.setContentDescription("拖动靶心，选择点击位置");
        markerParams = params(52, 52, "轻点靶心");
        place(markerParams, area.centerX() - ui.dp(26),
                area.top + Math.max(ui.dp(66), (int) (area.height() * 0.44f) - ui.dp(26)));
        drag(marker, marker, markerParams);

        bar = ui.box(LinearLayout.HORIZONTAL);
        bar.setBackground(ui.round(0xf523232e, 28));
        barParams = params(232, 54, "轻点控制条");
        place(barParams, area.centerX() - barParams.width / 2,
                Math.min(area.top + ui.dp(60), markerParams.y - barParams.height - ui.dp(12)));

        View grip = new View(context) {
            private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                ink.setColor(0xffc5c4d0);
                for (int i = -1; i <= 1; i++) {
                    for (int j = -1; j <= 1; j += 2) {
                        c.drawCircle(getWidth()/2f + ui.dp(3)*j + ui.dp(1),
                                getHeight()/2f + ui.dp(6)*i, ui.dp(1.4f), ink);
                    }
                }
            }
        };
        grip.setContentDescription("拖动控制条，连点时按下可暂停");
        drag(grip, bar, barParams);
        bar.addView(grip, ui.dp(39), MATCH_PARENT);
        test = ui.button("试点", 14, WHITE, 0, 20);
        test.setContentDescription("试点一次");
        test.setOnClickListener(v -> actions.start(true));
        bar.addView(test, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));

        toggle = ui.button("开始", 15, WHITE, ACCENT, 21);
        toggle.setOnClickListener(v -> {
            if (running) actions.pause();
            else actions.start(false);
        });
        stopOnDown(toggle);
        bar.addView(toggle, ui.dp(80), ui.dp(42));
        TextView close = ui.button("×", 24, 0xffe9e8f0, 0, 22);
        close.setContentDescription("停止并收起悬浮条");
        close.setOnClickListener(v -> actions.dismiss());
        stopOnDown(close);
        bar.addView(close, ui.dp(46), MATCH_PARENT);
        if (Build.VERSION.SDK_INT >= 26) {
            for (TextView button : new TextView[]{test, toggle}) {
                button.setAutoSizeTextTypeUniformWithConfiguration(10, 15, 1,
                        android.util.TypedValue.COMPLEX_UNIT_DIP);
            }
        }
    }

    void show() {
        wm.addView(marker, markerParams);
        wm.addView(bar, barParams);
    }

    void remove() {
        if (bar.getParent() != null) wm.removeViewImmediate(bar);
        if (marker.getParent() != null) wm.removeViewImmediate(marker);
    }

    @SuppressLint("RtlHardcoded") // Gesture coordinates are measured from the physical left edge.
    private LayoutParams params(int width, int height, String title) {
        LayoutParams p = new LayoutParams(ui.dp(width), ui.dp(height), TYPE_ACCESSIBILITY_OVERLAY,
                FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL | FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        if (Build.VERSION.SDK_INT >= 30) p.setFitInsetsTypes(0);
        p.setTitle(title);
        return p;
    }

    private void place(LayoutParams p, int x, int y) {
        p.x = Math.max(bounds.left, Math.min(x, bounds.right - p.width));
        p.y = Math.max(bounds.top, Math.min(y, bounds.bottom - p.height));
    }

    // Stop on press so a subsequent injected gesture cannot cancel a press before release.
    @SuppressLint("ClickableViewAccessibility") // Calls performClick for both touch and keyboard users.
    private void stopOnDown(TextView button) {
        button.setOnTouchListener(new View.OnTouchListener() {
            boolean consumed;
            @Override public boolean onTouch(View v, MotionEvent event) {
                if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    consumed = running;
                    if (consumed) v.performClick();
                }
                return consumed;
            }
        });
    }

    @SuppressLint("ClickableViewAccessibility")
    private void drag(View handle, View window, LayoutParams p) {
        handle.setOnTouchListener(new View.OnTouchListener() {
            float offsetX, offsetY;
            @Override public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        if (running) actions.pause();
                        offsetX = event.getRawX() - p.x;
                        offsetY = event.getRawY() - p.y;
                        break;
                    case MotionEvent.ACTION_MOVE:
                    case MotionEvent.ACTION_UP:
                        place(p, Math.round(event.getRawX() - offsetX),
                                Math.round(event.getRawY() - offsetY));
                        wm.updateViewLayout(window, p);
                        break;
                }
                return true;
            }
        });
    }

    private Rect screenRect(View v) {
        int[] xy = new int[2];
        v.getLocationOnScreen(xy);
        return new Rect(xy[0], xy[1], xy[0] + v.getWidth(), xy[1] + v.getHeight());
    }

    Point target() {
        if (!marker.isShown() || !bar.isShown() || marker.getWidth() == 0) return null;
        Rect target = screenRect(marker);
        Point center = new Point(target.centerX(), target.centerY());
        if (!bounds.contains(center.x, center.y) || Rect.intersects(target, screenRect(bar))) return null;
        return center;
    }

    void setRunning(boolean active) {
        if (running == active) return;
        running = active;
        if (active) markerParams.flags |= FLAG_NOT_TOUCHABLE;
        else markerParams.flags &= ~FLAG_NOT_TOUCHABLE;
        wm.updateViewLayout(marker, markerParams);
        marker.invalidate();
        toggle.setText(active ? "暂停" : "开始");
        toggle.setTextColor(active ? INK : WHITE);
        ui.buttonColor(toggle, active ? WHITE : ACCENT, 21);
        test.setEnabled(!active);
        test.setText(active ? "0 次" : "试点");
        test.setContentDescription(active ? "已完成触碰次数" : "试点一次");
    }

    void count(int completed) {
        test.setText(test.getContext().getString(R.string.tap_count, completed));
    }

    private final class Marker extends View {
        private final Paint brush = new Paint(Paint.ANTI_ALIAS_FLAG);
        Marker(Context context) { super(context); }

        @Override protected void onDraw(Canvas c) {
            float x = getWidth()/2f, y = getHeight()/2f;
            float r = ui.dp(running ? 10 : 17);
            brush.setStyle(Paint.Style.STROKE);
            brush.setColor(0x5523202d);
            brush.setStrokeWidth(ui.dp(7));
            c.drawCircle(x, y, r, brush);
            brush.setColor(WHITE);
            brush.setStrokeWidth(ui.dp(5));
            c.drawCircle(x, y, r, brush);
            brush.setColor(0xfff3265d);
            brush.setStrokeWidth(ui.dp(2.5f));
            c.drawCircle(x, y, r, brush);
            if (!running) {
                brush.setStyle(Paint.Style.FILL);
                brush.setColor(WHITE);
                c.drawCircle(x, y, ui.dp(5), brush);
                brush.setColor(ACCENT);
                c.drawCircle(x, y, ui.dp(3), brush);
            }
        }
    }
}
