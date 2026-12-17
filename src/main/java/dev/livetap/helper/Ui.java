package dev.livetap.helper;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

final class Ui {
    static final int INK = 0xff23232d;
    static final int SOFT = 0xff61616e;
    static final int ACCENT = 0xffce1b48;
    static final int BLUSH = 0xffffebf0;
    static final int WHITE = 0xffffffff;
    static final int GREY = 0xfff3f3f6;
    private final Context context;

    Ui(Context context) {
        this.context = context;
    }

    int dp(float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    GradientDrawable round(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    void buttonColor(View view, int color, int radius) {
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22141427),
                round(color, radius), null));
    }

    TextView text(String label, float size, int color, boolean bold) {
        TextView t = new TextView(context);
        t.setText(label);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setIncludeFontPadding(false);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLineSpacing(dp(2), 1f);
        return t;
    }

    TextView button(String label, float size, int fg, int bg, int radius) {
        TextView t = new TextView(context) {
            @Override public CharSequence getAccessibilityClassName() {
                return "android.widget.Button";
            }
        };
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(fg);
        t.setTextSize(size);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setIncludeFontPadding(false);
        t.setFocusable(true);
        t.setClickable(true);
        buttonColor(t, bg, radius);
        return t;
    }

    LinearLayout box(int orientation) {
        LinearLayout l = new LinearLayout(context);
        l.setOrientation(orientation);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
}
